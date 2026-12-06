package app.mimusica.ui.home

import app.mimusica.data.PlayableItem

/*
 * Lógica pura del feed de Inicio (sin Compose ni Android, para probarla en JVM).
 */

/** Origen de una tarjeta; decide la insignia de color que se muestra debajo del título. */
enum class FeedSource { PARA_TI, CELULAR, YOUTUBE }

/**
 * Una tarjeta del feed. [queue] e [index] son lo que se pasa a `onPlay` al tocarla.
 */
data class FeedEntry(
    val key: String,
    val item: PlayableItem,
    val queue: List<PlayableItem>,
    val index: Int,
    val source: FeedSource,
)

/** Un bloque del feed: sus canciones y la insignia que llevan. */
data class FeedSection(
    val keyPrefix: String,
    val source: FeedSource,
    val items: List<PlayableItem>,
)

/** Cantidad "infinita" de tarjetas repetidas (nadie llega al final deslizando). */
const val ENDLESS_COUNT = 1_000_000

private const val ENDLESS_PREFIX = "repetir-"

/**
 * Feed de tarjetas: las secciones en orden y, si [endless], una cola virtual de
 * [ENDLESS_COUNT] entradas que recorre en orden todas las canciones sin fin.
 * La cola infinita NO se materializa: [get] calcula cada entrada al vuelo.
 *
 * Las claves son únicas en todo el feed (LazyVerticalGrid se cae con claves repetidas).
 */
class Feed(sections: List<FeedSection>, endless: Boolean) {
    private val base: List<FeedEntry>
    private val keyToIndex = HashMap<String, Int>()
    private val idToIndex = HashMap<String, Int>()

    /** Canciones de todas las secciones, sin repetir por id (base de la cola infinita). */
    private val pool: List<PlayableItem>
    private val poolSources: List<FeedSource>
    private val endlessCount: Int

    init {
        val entries = ArrayList<FeedEntry>()
        val poolItems = ArrayList<PlayableItem>()
        val poolSourceById = LinkedHashMap<String, FeedSource>()
        for (section in sections) {
            val unique = section.items.distinctBy { it.id }
            unique.forEachIndexed { index, item ->
                val key = "${section.keyPrefix}-${item.id}"
                // Una clave repetida (mismo prefijo en dos secciones) o que imite a la cola
                // infinita se descarta: nunca puede haber dos tarjetas con la misma clave.
                if (key.startsWith(ENDLESS_PREFIX) || keyToIndex.containsKey(key)) return@forEachIndexed
                keyToIndex[key] = entries.size
                if (!idToIndex.containsKey(item.id)) idToIndex[item.id] = entries.size
                entries += FeedEntry(key, item, unique, index, section.source)
            }
            for (item in unique) {
                val previous = poolSourceById[item.id]
                if (previous == null) {
                    poolItems += item
                    poolSourceById[item.id] = section.source
                } else if (section.source == FeedSource.CELULAR) {
                    // Si la canción está en el celular, la insignia es la de "En el celular".
                    poolSourceById[item.id] = FeedSource.CELULAR
                }
            }
        }
        base = entries
        pool = poolItems
        poolSources = poolItems.map { poolSourceById.getValue(it.id) }
        endlessCount = if (endless && pool.isNotEmpty()) ENDLESS_COUNT else 0
    }

    val size: Int get() = base.size + endlessCount

    operator fun get(position: Int): FeedEntry {
        if (position < 0 || position >= size) throw IndexOutOfBoundsException("posición $position, tamaño $size")
        if (position < base.size) return base[position]
        val n = position - base.size
        val index = n % pool.size
        return FeedEntry("$ENDLESS_PREFIX$n", pool[index], pool, index, poolSources[index])
    }

    /** Posición de la tarjeta con esa clave, o -1 si no existe. */
    fun indexOfKey(key: String?): Int {
        if (key == null) return -1
        keyToIndex[key]?.let { return it }
        if (endlessCount == 0 || !key.startsWith(ENDLESS_PREFIX)) return -1
        val digits = key.substring(ENDLESS_PREFIX.length)
        if (digits.isEmpty() || digits.length > 7 || !digits.all { it in '0'..'9' }) return -1
        if (digits.length > 1 && digits[0] == '0') return -1 // formato canónico: sin ceros a la izquierda
        val n = digits.toInt()
        return if (n in 0 until endlessCount) base.size + n else -1
    }

    /** Primera posición de esa canción en las secciones (no busca en la cola infinita). */
    fun firstIndexOfId(id: String): Int = idToIndex[id] ?: -1
}

/** Cuántas posiciones a cada lado se busca otra copia de la canción que suena. */
private const val SEARCH_WINDOW = 50

/**
 * Decide QUÉ tarjeta muestra el video (la misma canción puede aparecer varias veces).
 * Devuelve null si la canción no está en el feed (solo el mini reproductor la muestra).
 */
fun resolvePlayingKey(
    feed: Feed,
    currentId: String?,
    previousKey: String?,
    visibleIndices: List<Int>,
): String? {
    if (currentId == null) return null
    val previousIndex = feed.indexOfKey(previousKey)
    if (previousIndex >= 0) {
        if (feed[previousIndex].item.id == currentId) return previousKey
        // El auto-avance baja por el feed (siguiente) o sube (anterior): la copia más cercana,
        // prefiriendo hacia adelante.
        for (distance in 1..SEARCH_WINDOW) {
            val forward = previousIndex + distance
            if (forward < feed.size && feed[forward].item.id == currentId) return feed[forward].key
            val backward = previousIndex - distance
            if (backward >= 0 && feed[backward].item.id == currentId) return feed[backward].key
        }
    }
    for (index in visibleIndices) {
        if (index in 0 until feed.size && feed[index].item.id == currentId) return feed[index].key
    }
    val first = feed.firstIndexOfId(currentId)
    return if (first >= 0) feed[first].key else null
}

/** Letra del avatar: primera letra o dígito en mayúscula, o "♪" si no hay. */
fun avatarInitial(artists: String): String {
    var i = 0
    while (i < artists.length) {
        val cp = artists.codePointAt(i)
        if (Character.isLetterOrDigit(cp)) {
            val upper = String(Character.toChars(cp)).uppercase()
            // "ß" -> "SS": se queda con un solo carácter completo.
            return upper.substring(0, upper.offsetByCodePoints(0, 1))
        }
        i += Character.charCount(cp)
    }
    return "♪"
}

/** Colores de avatar (ARGB); todos permiten texto blanco legible. */
val AvatarColors: List<Long> = listOf(
    0xFF5D4037, // marrón (sin rojo: el rojo es solo de la acción principal)
    0xFFAD1457, // rosa
    0xFF6A1B9A, // morado
    0xFF4527A0, // violeta
    0xFF1565C0, // azul
    0xFF00695C, // verde azulado
    0xFF2E7D32, // verde
    0xFFE65100, // naranja oscuro
)

/** Índice estable del color del avatar, siempre en [0, paletteSize). */
fun avatarColorIndex(artists: String, paletteSize: Int): Int {
    if (paletteSize <= 0) return 0
    return Math.floorMod(artists.trim().lowercase().hashCode(), paletteSize)
}

/*
 * Espacio en blanco, incluidos los Unicode (NBSP, U+2003...). NO usar el indicador (?U):
 * Java en la PC lo acepta (las pruebas pasan), pero el motor ICU de Android no, y la app se
 * cierra al abrir (v0.7.0). [\s\p{Z}] funciona igual en los dos.
 */
private const val WS = "[\\s\\p{Z}]"
private val ArtistSeparator = Regex(",|&|$WS+y$WS|$WS+x$WS|$WS+feat|$WS+ft\\.|$WS+con$WS", RegexOption.IGNORE_CASE)
private val Spaces = Regex("$WS+")

/** "@canal" a partir del primer artista, sin espacios; "" si no hay artista. */
fun channelHandle(artists: String): String {
    val trimmed = artists.trim()
    if (trimmed.isEmpty()) return ""
    val first = ArtistSeparator.find(trimmed)?.let { trimmed.substring(0, it.range.first) } ?: trimmed
    val name = first.replace(Spaces, "")
    return if (name.isEmpty()) "" else "@$name"
}

/** Avance de la canción en [0, 1]; 0 si la duración es desconocida (≤ 0) o la posición negativa. */
fun progressFraction(positionMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L || positionMs <= 0L) return 0f
    return (positionMs.toDouble() / durationMs.toDouble()).coerceIn(0.0, 1.0).toFloat()
}
