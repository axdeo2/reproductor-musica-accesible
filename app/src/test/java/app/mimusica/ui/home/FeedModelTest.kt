package app.mimusica.ui.home

import app.mimusica.data.PlayableItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private fun item(id: String, artists: String = "") =
    PlayableItem(id = id, title = "t$id", artists = artists, durationText = null, thumbnail = null)

private fun section(prefix: String, vararg ids: String, source: FeedSource = FeedSource.PARA_TI) =
    FeedSection(prefix, source, ids.map { item(it) })

private fun Feed.keys(limit: Int = size): List<String> = (0 until minOf(limit, size)).map { this[it].key }

class FeedClavesTest {

    @Test
    fun `ids repetidos dentro de una sección se deduplican conservando el primero`() {
        val first = item("a", "primero")
        val dup = item("a", "segundo")
        val feed = Feed(listOf(FeedSection("p", FeedSource.PARA_TI, listOf(first, item("b"), dup))), endless = false)
        assertEquals(listOf("p-a", "p-b"), feed.keys())
        assertEquals("primero", feed[0].item.artists)
        assertEquals(listOf("a", "b"), feed[0].queue.map { it.id })
        assertEquals(1, feed[1].index)
    }

    @Test
    fun `el mismo id en dos secciones da claves distintas`() {
        val feed = Feed(listOf(section("a", "x"), section("b", "x")), endless = false)
        assertEquals(listOf("a-x", "b-x"), feed.keys())
        assertEquals(0, feed.firstIndexOfId("x"))
    }

    @Test
    fun `prefijos de sección iguales no duplican claves`() {
        val feed = Feed(listOf(section("p", "x", "y"), section("p", "x", "z")), endless = true)
        assertUniqueAndRoundTrip(feed)
        assertEquals(listOf("p-x", "p-y", "p-z"), feed.keys(3))
    }

    @Test
    fun `colision por guiones entre prefijo e id no duplica claves`() {
        // "a" + "b-c" y "a-b" + "c" producen la misma clave "a-b-c": se queda la primera.
        val feed = Feed(listOf(section("a", "b-c"), section("a-b", "c")), endless = false)
        assertEquals(listOf("a-b-c"), feed.keys())
        assertEquals(0, feed.indexOfKey("a-b-c"))
        // la canción descartada sigue sin existir en secciones
        assertEquals(-1, feed.firstIndexOfId("c"))
    }

    @Test
    fun `ids con guiones, vacios y que empiezan por repetir`() {
        val feed = Feed(
            listOf(
                section("p", "", "-", "--", "repetir-1", "repetir-", "a-b-c"),
                section("", "", "repetir-2", "x"),
                section("q", ""),
            ),
            endless = true,
        )
        assertUniqueAndRoundTrip(feed)
        assertTrue(feed.indexOfKey("p-") >= 0)
        assertTrue(feed.indexOfKey("p-repetir-1") >= 0)
        assertTrue(feed.indexOfKey("-") >= 0) // prefijo vacío + id vacío
    }

    @Test
    fun `un prefijo de sección repetir no puede imitar la cola infinita`() {
        val feed = Feed(listOf(section("repetir", "1", "2"), section("repetir-3", "9"), section("ok", "a")), endless = true)
        assertUniqueAndRoundTrip(feed)
        // las tarjetas que imitaban la cola se descartan: la clave "repetir-1" es de la cola
        val base = feed.size - ENDLESS_COUNT
        assertEquals(1, base)
        assertEquals("ok-a", feed[0].key)
        assertEquals(base + 1, feed.indexOfKey("repetir-1"))
    }

    @Test
    fun `solo secciones con prefijo repetir y endless sigue siendo consistente`() {
        val feed = Feed(listOf(section("repetir", "1", "2")), endless = true)
        assertEquals(ENDLESS_COUNT, feed.size)
        assertEquals("repetir-0", feed[0].key)
        assertEquals("1", feed[0].item.id)
        assertEquals(0, feed.indexOfKey("repetir-0"))
    }

    @Test
    fun `claves unicas en todo el feed con datos aleatorios agresivos`() {
        val rnd = java.util.Random(42)
        val alphabet = listOf("a", "b", "-", "repetir-", "1", "", "x-y")
        repeat(200) {
            fun rid() = (0 until rnd.nextInt(3)).joinToString("") { alphabet[rnd.nextInt(alphabet.size)] }
            val sections = (0 until rnd.nextInt(4)).map {
                FeedSection(rid(), FeedSource.values()[rnd.nextInt(3)], (0 until rnd.nextInt(6)).map { item(rid()) })
            }
            val feed = Feed(sections, endless = rnd.nextBoolean())
            assertUniqueAndRoundTrip(feed, sample = true)
        }
    }

    @Test
    fun `get fuera de rango lanza IndexOutOfBounds`() {
        val feed = Feed(listOf(section("p", "a")), endless = false)
        for (pos in listOf(-1, 1, Int.MIN_VALUE, Int.MAX_VALUE)) {
            try {
                feed[pos]
                fail("debía lanzar para $pos")
            } catch (_: IndexOutOfBoundsException) {
            }
        }
    }
}

class FeedColaInfinitaTest {

    @Test
    fun `sin elementos no hay cola infinita`() {
        assertEquals(0, Feed(emptyList(), endless = true).size)
        assertEquals(0, Feed(listOf(section("p")), endless = true).size)
        assertEquals(0, Feed(listOf(section("p"), section("q")), endless = true).size)
    }

    @Test
    fun `sin endless solo hay las secciones`() {
        assertEquals(3, Feed(listOf(section("p", "a", "b"), section("q", "c")), endless = false).size)
    }

    @Test
    fun `la cola recorre el pool deduplicado en orden`() {
        val feed = Feed(listOf(section("p", "a", "b"), section("q", "b", "c")), endless = true)
        val base = 4
        assertEquals(base + ENDLESS_COUNT, feed.size)
        val expected = listOf("a", "b", "c")
        for (n in 0 until 10) {
            val e = feed[base + n]
            assertEquals("repetir-$n", e.key)
            assertEquals(expected[n % 3], e.item.id)
            assertEquals(expected, e.queue.map { it.id })
            assertEquals(n % 3, e.index)
        }
    }

    @Test
    fun `queue index apunta a su propio item en TODAS las entradas`() {
        val feed = Feed(
            listOf(section("p", "a", "b", "a"), section("q", "b", "c", "d"), section("r", "d", "e")),
            endless = true,
        )
        for (i in 0 until feed.size) {
            val e = feed[i]
            if (e.queue[e.index].id != e.item.id) fail("posición $i: queue[index] no es su item")
        }
    }

    @Test
    fun `la insignia de la cola es CELULAR si la cancion esta en el celular`() {
        val feed = Feed(
            listOf(
                section("p", "a", "b", source = FeedSource.PARA_TI),
                section("c", "b", "c", source = FeedSource.CELULAR),
                section("y", "a", "c", "d", source = FeedSource.YOUTUBE),
            ),
            endless = true,
        )
        val base = feed.size - ENDLESS_COUNT
        // pool: a (PARA_TI; el YouTube posterior no la cambia), b (CELULAR), c (CELULAR), d (YOUTUBE)
        assertEquals(
            listOf(FeedSource.PARA_TI, FeedSource.CELULAR, FeedSource.CELULAR, FeedSource.YOUTUBE),
            (0 until 4).map { feed[base + it].source },
        )
    }

    @Test
    fun `construir y acceder al final es rapido y no materializa la cola`() {
        val start = System.nanoTime()
        val feed = Feed(listOf(section("p", "a", "b", "c")), endless = true)
        val last = feed[feed.size - 1]
        val ms = (System.nanoTime() - start) / 1_000_000
        assertEquals("repetir-${ENDLESS_COUNT - 1}", last.key)
        assertEquals((ENDLESS_COUNT - 1) % 3, last.index)
        assertTrue("tardó $ms ms", ms < 1000)
    }

    @Test
    fun `get en la cola devuelve el mismo contenido en llamadas repetidas`() {
        val feed = Feed(listOf(section("p", "a", "b")), endless = true)
        assertEquals(feed[500_000], feed[500_000])
    }
}

class FeedIndexOfKeyTest {
    private val feed = Feed(listOf(section("p", "a", "b"), section("q", "c")), endless = true)
    private val base = 3

    @Test
    fun `claves invalidas devuelven -1 sin lanzar`() {
        val bad = listOf(
            null, "", " ", "inexistente", "p-", "p-zzz", "P-a", "repetir", "repetir-", "repetir-abc",
            "repetir--1", "repetir-1000000", "repetir-1000001", "repetir-9999999", "repetir-99999999999",
            "repetir-99999999999999999999", "repetir-+5", "repetir- 5", "repetir-5 ", "repetir-5.0",
            "repetir-1e3", "repetir-0x10", "repetir-٥", "repetir-５", "Repetir-5", "repetir-00",
            "repetir-05", "repetir-0000001", "repetir-5\n", "repetir--", "\u0000",
        )
        for (k in bad) assertEquals("clave '$k'", -1, feed.indexOfKey(k))
    }

    @Test
    fun `decision documentada ceros a la izquierda no son una clave valida`() {
        // "repetir-05" nunca la genera el feed (usa formato canónico) y si se aceptara habría dos claves
        // para la misma posición. Lo más seguro para la UI: -1.
        assertEquals(-1, feed.indexOfKey("repetir-05"))
        assertEquals(base, feed.indexOfKey("repetir-0"))
    }

    @Test
    fun `limites de la cola`() {
        assertEquals(base, feed.indexOfKey("repetir-0"))
        assertEquals(feed.size - 1, feed.indexOfKey("repetir-999999"))
        assertEquals(-1, feed.indexOfKey("repetir-1000000"))
    }

    @Test
    fun `sin cola infinita las claves repetir no existen`() {
        val f = Feed(listOf(section("p", "a")), endless = false)
        assertEquals(-1, f.indexOfKey("repetir-0"))
        val empty = Feed(emptyList(), endless = true)
        assertEquals(-1, empty.indexOfKey("repetir-0"))
    }

    @Test
    fun `ida y vuelta de clave a posicion en muchas posiciones`() {
        assertUniqueAndRoundTrip(feed)
        val big = Feed(
            listOf(section("a", *Array(120) { "x$it" }), section("b", *Array(33) { "y$it" }), section("c", "x1", "z")),
            endless = true,
        )
        assertUniqueAndRoundTrip(big)
    }

    @Test
    fun `primera y ultima de cada seccion`() {
        val f = Feed(listOf(section("a", "1", "2", "3"), section("b", "4", "5")), endless = true)
        for (i in listOf(0, 2, 3, 4, 5, 6, f.size - 1)) assertEquals(i, f.indexOfKey(f[i].key))
    }

    @Test
    fun `firstIndexOfId solo busca en secciones`() {
        val f = Feed(listOf(section("a", "1", "2"), section("b", "2", "3")), endless = true)
        assertEquals(0, f.firstIndexOfId("1"))
        assertEquals(1, f.firstIndexOfId("2"))
        assertEquals(3, f.firstIndexOfId("3"))
        assertEquals(-1, f.firstIndexOfId("nope"))
        assertEquals(-1, f.firstIndexOfId(""))
        assertEquals(-1, f.firstIndexOfId("repetir-0"))
    }
}

class ResolvePlayingKeyTest {

    private fun feedOf(vararg sections: FeedSection, endless: Boolean = false) = Feed(sections.toList(), endless)

    @Test
    fun `currentId nulo da null`() {
        val f = feedOf(section("p", "a"))
        assertNull(resolvePlayingKey(f, null, "p-a", listOf(0)))
    }

    @Test
    fun `conserva previousKey si su item es currentId`() {
        val f = feedOf(section("p", "a", "b"), section("q", "a"))
        assertEquals("q-a", resolvePlayingKey(f, "a", "q-a", listOf(0)))
        assertEquals("p-a", resolvePlayingKey(f, "a", "p-a", listOf(2)))
    }

    @Test
    fun `previousKey de otro feed o basura cae a visibles y luego a la primera`() {
        val f = feedOf(section("p", "a", "b"), section("q", "b"))
        assertEquals("q-b", resolvePlayingKey(f, "b", "buscar-youtube-b", listOf(2)))
        assertEquals("p-b", resolvePlayingKey(f, "b", "basura", listOf(0)))
        assertEquals("p-b", resolvePlayingKey(f, "b", "repetir-abc", emptyList()))
        assertEquals("p-b", resolvePlayingKey(f, "b", null, emptyList()))
        assertEquals("p-b", resolvePlayingKey(f, "b", "repetir-5", emptyList())) // sin cola infinita
    }

    @Test
    fun `la copia mas cercana prefiere hacia adelante`() {
        // 0:X 1:Q 2:P 3:S 4:X -> desde P (2) las dos copias estan a distancia 2: gana la de adelante
        val f = feedOf(section("s1", "X", "Q"), section("s2", "P"), section("s3", "S", "X"))
        assertEquals("s3-X", resolvePlayingKey(f, "X", "s2-P", emptyList()))
    }

    @Test
    fun `si la mas cercana esta atras la elige aunque haya otra mas lejos adelante`() {
        // 0:X 1:Q 2:P 3:S 4:T 5:X
        val f = feedOf(section("s1", "X", "Q", "P"), section("s2", "S", "T", "X"))
        // desde P(2): atras X(0) dist 2, adelante X(5) dist 3
        assertEquals("s1-X", resolvePlayingKey(f, "X", "s1-P", listOf(5)))
    }

    @Test
    fun `ventana de 50 posiciones inclusive`() {
        val mid = (0 until 49).map { "m$it" }.toTypedArray()
        // 0:P, 1..49:m, 50:X -> distancia 50: se encuentra por ventana aunque no sea visible
        val near = feedOf(section("a", "P", *mid), section("b", "X"), section("c", "X"))
        assertEquals("b-X", resolvePlayingKey(near, "X", "a-P", listOf(51)))
        // distancia 51: fuera de la ventana, manda la visible
        val far = feedOf(section("a", "P", *mid, "extra"), section("b", "X"), section("c", "X"))
        assertEquals("c-X", resolvePlayingKey(far, "X", "a-P", listOf(52)))
        // y sin visibles, la primera de las secciones
        assertEquals("b-X", resolvePlayingKey(far, "X", "a-P", emptyList()))
    }

    @Test
    fun `visibleIndices con negativos fuera de rango y desordenados no lanza`() {
        val f = feedOf(section("p", "a", "b", "c"))
        val visible = listOf(-5, Int.MIN_VALUE, Int.MAX_VALUE, 99, 2, 1, -1, 0)
        assertEquals("p-c", resolvePlayingKey(f, "c", null, visible))
        assertEquals("p-a", resolvePlayingKey(f, "a", null, visible))
        assertEquals("p-b", resolvePlayingKey(f, "b", null, listOf(7, -2, 1)))
    }

    @Test
    fun `visibles sirven para elegir entre copias sin previousKey`() {
        val f = feedOf(section("p", "a", "b"), section("q", "a"))
        assertEquals("q-a", resolvePlayingKey(f, "a", null, listOf(1, 2)))
        assertEquals("p-a", resolvePlayingKey(f, "a", null, listOf(0, 2)))
    }

    @Test
    fun `previousKey cerca del final de la cola infinita con la ventana saliendo del rango`() {
        val ids = Array(4) { "s$it" }
        val f = feedOf(section("p", *ids), endless = true)
        val last = ENDLESS_COUNT - 1 // 999999 % 4 == 3
        val prevKey = "repetir-$last"
        assertEquals(f.size - 1, f.indexOfKey(prevKey))
        // s2 esta a 1 hacia atras; hacia adelante no hay nada (se sale del rango)
        val r = resolvePlayingKey(f, "s2", prevKey, emptyList())
        assertEquals("repetir-${last - 1}", r)
        // la propia canción: conserva
        assertEquals(prevKey, resolvePlayingKey(f, "s3", prevKey, emptyList()))
    }

    @Test
    fun `previousKey en la cola infinita avanza a la siguiente tarjeta`() {
        val f = feedOf(section("p", "a", "b", "c"), endless = true)
        // sonaba repetir-10 (10 % 3 = 1 -> b) y pasa a c: la tarjeta de abajo (repetir-11)
        assertEquals("repetir-11", resolvePlayingKey(f, "c", "repetir-10", emptyList()))
        // al anterior (a, 9 % 3 = 0): como hay copia adelante a distancia 2 y atras a 1 gana la mas cercana
        assertEquals("repetir-9", resolvePlayingKey(f, "a", "repetir-10", emptyList()))
    }

    @Test
    fun `currentId que solo existe en la cola infinita`() {
        // El prefijo "repetir" descarta las tarjetas de la sección, pero las canciones siguen en el pool.
        val f = feedOf(section("repetir", "a", "b"), endless = true)
        assertEquals("repetir-2", resolvePlayingKey(f, "a", "repetir-1", emptyList()))
        // sin previousKey ni visibles no hay tarjeta en secciones: null (solo suena en el mini reproductor)
        assertNull(resolvePlayingKey(f, "a", null, emptyList()))
        // con una visible de la cola se usa
        assertEquals("repetir-4", resolvePlayingKey(f, "a", null, listOf(4)))
    }

    @Test
    fun `cancion que no esta en el feed da null`() {
        val f = feedOf(section("p", "a"), endless = true)
        assertNull(resolvePlayingKey(f, "zzz", "p-a", listOf(0, 1, 2)))
        assertNull(resolvePlayingKey(f, "", null, listOf(0)))
    }

    @Test
    fun `feed vacio da null`() {
        val f = feedOf()
        assertNull(resolvePlayingKey(f, "a", "p-a", listOf(0, -1)))
        assertNull(resolvePlayingKey(Feed(emptyList(), true), "a", null, emptyList()))
    }

    @Test
    fun `el resultado siempre es una clave existente cuyo id es currentId`() {
        val rnd = java.util.Random(7)
        val idPool = (0 until 12).map { "i$it" }
        repeat(300) {
            val sections = (0 until 1 + rnd.nextInt(3)).map { s ->
                FeedSection("s$s", FeedSource.PARA_TI, (0 until rnd.nextInt(30)).map { item(idPool[rnd.nextInt(idPool.size)]) })
            }
            val feed = Feed(sections, endless = rnd.nextBoolean())
            if (feed.size == 0) return@repeat
            val prev = when (rnd.nextInt(4)) {
                0 -> null
                1 -> "basura"
                else -> feed[rnd.nextInt(feed.size)].key
            }
            val visible = (0 until rnd.nextInt(5)).map { rnd.nextInt(feed.size + 20) - 10 }
            val cur = idPool[rnd.nextInt(idPool.size)]
            val key = resolvePlayingKey(feed, cur, prev, visible)
            if (key != null) {
                val idx = feed.indexOfKey(key)
                assertTrue("clave inexistente $key", idx >= 0)
                assertEquals(cur, feed[idx].item.id)
            }
        }
    }
}

class AvatarTest {

    @Test
    fun `inicial en mayuscula con tildes y enes`() {
        assertEquals("Á", avatarInitial("álvaro"))
        assertEquals("Ñ", avatarInitial("ñandú"))
        assertEquals("B", avatarInitial("  bad bunny"))
        assertEquals("2", avatarInitial("2pac"))
        assertEquals("B", avatarInitial("\t\n bad"))
        assertEquals("É", avatarInitial("édith"))
    }

    @Test
    fun `sin letra ni digito devuelve nota`() {
        for (s in listOf("", " ", "   \t", "🔥", "🔥🔥 ", "***", "!?¿¡", "♪", "---", "\u0000", "\uD83D")) {
            assertEquals("'$s'", "♪", avatarInitial(s))
        }
    }

    @Test
    fun `salta emojis con pares sustitutos antes de la letra`() {
        assertEquals("K", avatarInitial("🔥Karol"))
        assertEquals("K", avatarInitial("🔥🔥 ❤ Karol G"))
        assertEquals("K", avatarInitial("\uD83D k")) // sustituto alto suelto
        assertEquals("K", avatarInitial("\uDE00k")) // sustituto bajo suelto
    }

    @Test
    fun `nunca devuelve medio par sustituto`() {
        // Letra fuera del plano BMP (𝓐 MATHEMATICAL SCRIPT CAPITAL A) y 𐐨 (Deseret, tiene mayuscula)
        for (s in listOf("𝓐bc", "𐐨x", "🔥𐐨x")) {
            val r = avatarInitial(s)
            assertTrue(r.codePointCount(0, r.length) == 1)
            assertFalse(Character.isSurrogate(r.last()) && !Character.isSurrogate(r.first()))
            assertEquals(r, String(Character.toChars(r.codePointAt(0))))
        }
        assertEquals("𐐀", avatarInitial("𐐨x")) // 𐐀
    }

    @Test
    fun `mayuscula de varios caracteres no lanza y da un caracter completo`() {
        assertEquals("S", avatarInitial("ß"))
        assertEquals("Ǆ", avatarInitial("ǆ"))
        assertEquals("S", avatarInitial("ßeta"))
        // "ŉ" mayuscula = "ʼN": un solo caracter, no lanza
        val r = avatarInitial("ŉ")
        assertEquals(1, r.codePointCount(0, r.length))
        // "ﬁ" ligadura -> "FI"
        assertEquals("F", avatarInitial("ﬁn"))
    }

    @Test
    fun `no usa locale del sistema para la i`() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale("tr"))
            assertEquals("I", avatarInitial("ibrahim"))
        } finally {
            java.util.Locale.setDefault(old)
        }
    }
}

class AvatarColorTest {

    @Test
    fun `siempre en rango y estable`() {
        val inputs = listOf("", " ", "Bad Bunny", "bad bunny", "  BAD BUNNY ", "ñandú", "🔥", "a", "polygenelubricants")
        for (size in listOf(1, 2, 3, 8, 13, 100)) {
            for (s in inputs) {
                val a = avatarColorIndex(s, size)
                assertTrue("$s/$size -> $a", a in 0 until size)
                assertEquals(a, avatarColorIndex(s, size))
            }
        }
    }

    @Test
    fun `ignora mayusculas y espacios de los extremos`() {
        assertEquals(avatarColorIndex("Bad Bunny", 8), avatarColorIndex("  bad bunny\t", 8))
    }

    @Test
    fun `tamano de paleta no positivo da cero`() {
        for (n in listOf(0, -1, -8, Int.MIN_VALUE)) assertEquals(0, avatarColorIndex("x", n))
    }

    @Test
    fun `hashCode Int MIN_VALUE no da negativo`() {
        assertEquals(Int.MIN_VALUE, "polygenelubricants".hashCode())
        for (n in listOf(1, 2, 3, 7, 8, Int.MAX_VALUE)) {
            assertTrue(avatarColorIndex("polygenelubricants", n) in 0 until n)
        }
    }

    @Test
    fun `paleta de 8 colores opacos`() {
        assertEquals(8, AvatarColors.size)
        for (c in AvatarColors) {
            assertEquals("color ${c.toString(16)} no opaco", 0xFFL, (c shr 24) and 0xFF)
            assertTrue(c in 0..0xFFFFFFFFL)
        }
        assertEquals(8, AvatarColors.toSet().size)
    }

    @Test
    fun `se reparte entre varios colores`() {
        val used = (0 until 200).map { avatarColorIndex("artista$it", AvatarColors.size) }.toSet()
        assertTrue(used.size >= 6)
    }
}

class ChannelHandleTest {

    @Test
    fun `primer artista sin espacios`() {
        assertEquals("@BadBunny", channelHandle("Bad Bunny"))
        assertEquals("@BadBunny", channelHandle("  Bad   Bunny  "))
        assertEquals("@BadBunny", channelHandle("Bad\tBunny"))
        assertEquals("@Karol", channelHandle("Karol, Feid"))
    }

    @Test
    fun `corta en cada separador sin distinguir mayusculas`() {
        assertEquals("@Shakira", channelHandle("Shakira, Maluma"))
        assertEquals("@Simon", channelHandle("Simon & Garfunkel"))
        assertEquals("@Simon", channelHandle("Simon&Garfunkel"))
        assertEquals("@DaddyYankee", channelHandle("Daddy Yankee y Don Omar"))
        assertEquals("@DaddyYankee", channelHandle("Daddy Yankee Y Don Omar"))
        assertEquals("@Anuel", channelHandle("Anuel x Karol G"))
        assertEquals("@Anuel", channelHandle("Anuel X Karol G"))
        assertEquals("@Anuel", channelHandle("Anuel FEAT. Karol G"))
        assertEquals("@Anuel", channelHandle("Anuel feat Karol G"))
        assertEquals("@Anuel", channelHandle("Anuel Ft. Karol G"))
        assertEquals("@Anuel", channelHandle("Anuel CON Karol G"))
        assertEquals("@Anuel", channelHandle("Anuel\ty\tKarol G"))
    }

    @Test
    fun `nombres con x y con dentro de palabras no se cortan`() {
        assertEquals("@Xavi", channelHandle("Xavi"))
        assertEquals("@Yandel", channelHandle("Yandel"))
        assertEquals("@Conan", channelHandle("Conan"))
        assertEquals("@WisinYYandel", channelHandle("WisinYYandel"))
        assertEquals("@Wisin", channelHandle("Wisin y Yandel"))
        assertEquals("@Maxi", channelHandle("Maxi"))
        assertEquals("@Rex", channelHandle("Rex"))
        assertEquals("@Cony", channelHandle("Cony"))
        assertEquals("@ElConde", channelHandle("El Conde"))
        assertEquals("@Fox", channelHandle("Fox x Y"))
        assertEquals("@Mix", channelHandle("Mix y Max"))
    }

    @Test
    fun `vacio o espacios da vacio`() {
        for (s in listOf("", " ", "   ", "\t\n", " ", "  ")) assertEquals("'$s'", "", channelHandle(s))
    }

    @Test
    fun `separador al principio o solo separadores da vacio y nunca arroba suelta`() {
        // Decisión documentada: si el primer artista queda vacío no se inventa un canal: "".
        assertEquals("", channelHandle(", Bad Bunny"))
        assertEquals("", channelHandle("&"))
        assertEquals("", channelHandle("&&&"))
        assertEquals("", channelHandle(",,,"))
        assertEquals("", channelHandle(" , & , "))
        assertEquals("", channelHandle("& Bad Bunny"))
        for (s in listOf(",", " ,", "&x", ", ,", "&,&")) assertNotEquals("@", channelHandle(s))
    }

    @Test
    fun `nunca devuelve arroba sola ni espacios`() {
        val rnd = java.util.Random(3)
        val parts = listOf(" ", "a", "Bad", ",", "&", " y ", " x ", " feat", " ft.", " con ", " ", " ", "\t", "ñ", "🔥")
        repeat(2000) {
            val s = (0 until rnd.nextInt(8)).joinToString("") { parts[rnd.nextInt(parts.size)] }
            val h = channelHandle(s)
            assertTrue("'$s' -> '$h'", h.isEmpty() || (h.startsWith("@") && h.length > 1))
            assertFalse("'$s' -> '$h' contiene espacios", h.any { it.isWhitespace() || Character.isSpaceChar(it) })
        }
    }

    @Test
    fun `espacios unicode como no separable tampoco quedan en el handle`() {
        assertEquals("@BadBunny", channelHandle("Bad Bunny"))
        assertEquals("@BadBunny", channelHandle("Bad Bunny"))
        assertEquals("@Anuel", channelHandle("Anuel x Karol G"))
    }

    private fun assertNotEquals(a: String, b: String) = assertFalse("era '$b'", a == b)
}

class ProgressFractionTest {

    @Test
    fun `casos normales`() {
        assertEquals(0f, progressFraction(0, 1000), 0f)
        assertEquals(0.5f, progressFraction(500, 1000), 0f)
        assertEquals(1f, progressFraction(1000, 1000), 0f)
    }

    @Test
    fun `siempre en 0 a 1 y nunca NaN`() {
        val values = listOf(
            Long.MIN_VALUE, Long.MIN_VALUE + 1, -1_000_000L, -1L, 0L, 1L, 999L, 1000L, 1001L,
            Int.MAX_VALUE.toLong(), Long.MAX_VALUE - 1, Long.MAX_VALUE,
        )
        for (p in values) for (d in values) {
            val f = progressFraction(p, d)
            assertFalse("NaN para $p/$d", f.isNaN())
            assertTrue("$p/$d -> $f", f in 0f..1f)
        }
    }

    @Test
    fun `duracion desconocida o invalida da cero`() {
        assertEquals(0f, progressFraction(500, 0), 0f)
        assertEquals(0f, progressFraction(500, -1), 0f)
        assertEquals(0f, progressFraction(500, Long.MIN_VALUE + 1), 0f) // C.TIME_UNSET
        assertEquals(0f, progressFraction(500, Long.MIN_VALUE), 0f)
    }

    @Test
    fun `duracion enorme da casi cero`() {
        assertEquals(0f, progressFraction(1000, Long.MAX_VALUE), 1e-9f)
        assertEquals(1f, progressFraction(Long.MAX_VALUE, Long.MAX_VALUE), 0f)
    }

    @Test
    fun `posicion mayor que duracion se limita a uno y negativa a cero`() {
        assertEquals(1f, progressFraction(5000, 1000), 0f)
        assertEquals(1f, progressFraction(Long.MAX_VALUE, 1), 0f)
        assertEquals(0f, progressFraction(-1, 1000), 0f)
        assertEquals(0f, progressFraction(Long.MIN_VALUE, 1000), 0f)
    }
}

/** Claves únicas en todo el feed y `indexOfKey(feed[i].key) == i`, más `queue[index] == item`. */
private fun assertUniqueAndRoundTrip(feed: Feed, sample: Boolean = false) {
    val size = feed.size
    val seen = HashSet<String>()
    val base = if (size >= ENDLESS_COUNT && feed.keys(size).isNotEmpty()) size - ENDLESS_COUNT else size
    // Toda la base + un tramo de la cola (inicio y final); en la cola las claves son "repetir-n" por construcción.
    val positions = ArrayList<Int>()
    for (i in 0 until minOf(size, base + 2000)) positions += i
    for (i in maxOf(0, size - 2000) until size) positions += i
    val step = if (sample) 997 else 1
    var i = base
    while (i < size) { positions += i; i += if (size - base > 100_000) 9973 else step }
    for (p in positions.distinct()) {
        val e = feed[p]
        if (p < base || p >= size - 2000 || p < base + 2000) {
            // únicas dentro de lo muestreado de forma exhaustiva
        }
        assertNotNull(e.key)
        assertEquals("indexOfKey(${e.key})", p, feed.indexOfKey(e.key))
        assertEquals("queue[index] != item en $p", e.item.id, e.queue[e.index].id)
        assertTrue("queue[index] no es el mismo objeto en $p", e.queue[e.index] === e.item || e.queue[e.index] == e.item)
    }
    for (p in 0 until minOf(size, base + 2000)) {
        assertTrue("clave duplicada ${feed[p].key}", seen.add(feed[p].key))
    }
}
