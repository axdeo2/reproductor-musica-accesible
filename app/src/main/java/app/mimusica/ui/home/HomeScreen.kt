package app.mimusica.ui.home

import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import app.mimusica.R
import app.mimusica.data.PlayableItem
import app.mimusica.playback.LoadState
import app.mimusica.ui.components.AppLogo
import app.mimusica.ui.components.safeClickable
import app.mimusica.ui.theme.Colores
import app.mimusica.ui.theme.Dimens
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Tiempo que hay que mantener presionado el logo para abrir la zona del cuidador. */
private const val CAREGIVER_HOLD_MS = 5_000L

/** Tiempo que los controles del video en la tarjeta quedan visibles mientras suena. */
private const val INLINE_CONTROLS_VISIBLE_MS = 4_000L

/** Bajo este ancho (teléfono vertical) las tarjetas van de borde a borde, como en YouTube. */
private val AnchoTarjetasBordeABorde = 680.dp

/** Alto del mini reproductor (y espacio extra al final del feed cuando está visible). */
private val AltoMiniReproductor = 72.dp

private val FormaTarjeta = RoundedCornerShape(16.dp)

/**
 * Pantalla Inicio (modo niña), lo más parecida posible a la página principal de YouTube móvil:
 * un feed de tarjetas (miniatura 16:9, avatar, título, canal, insignia de origen) donde el
 * video se reproduce DENTRO de la miniatura de la tarjeta tocada. Si esa tarjeta sale de la
 * pantalla, un mini reproductor abajo mantiene el video y los controles a mano.
 *
 * Orígenes (insignia de cada tarjeta):
 *  - "Para ti": recomendaciones de la cuenta (en línea; desaparece si no hay internet).
 *  - "En el celular": canciones guardadas (funcionan siempre, sin internet).
 *
 * No conoce nada de la red: recibe listas de [PlayableItem] con miniaturas locales.
 */
@Composable
fun HomeScreen(
    recommended: List<PlayableItem>,
    downloaded: List<PlayableItem>,
    /** Canción que suena (puede ser de "Para ti" aunque la sección esté oculta sin internet). */
    current: PlayableItem?,
    isPlaying: Boolean,
    loadState: LoadState,
    hasVideo: Boolean,
    /** Reproductor para la superficie de video. */
    player: Player,
    /** Reproduce [queue] empezando en [index] (la cola es la sección tocada). */
    onPlay: (queue: List<PlayableItem>, index: Int) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onOpenCaregiver: () -> Unit,
    /** Si hay internet (para mostrar el ícono de "sin conexión"). */
    hasInternet: Boolean,
    /** Pantalla completa (horizontal). */
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    /** Texto del buscador (arriba). Si no está vacío, se muestran resultados en vez del feed. */
    query: String,
    onQueryChange: (String) -> Unit,
    /** Resultados entre las canciones de la app (al instante). */
    searchLocal: List<PlayableItem>,
    /** Resultados de YouTube (solo con internet y "Para ti" encendido). */
    searchOnline: List<PlayableItem>,
    searchingOnline: Boolean,
    /** Repetir la canción actual en bucle. */
    repeatOne: Boolean,
    onToggleRepeat: () -> Unit,
) {
    // Estado elevado ANTES de la pantalla completa: así sobrevive a entrar y salir de ella
    // (la niña vuelve al mismo punto del feed, con la misma tarjeta reproduciendo).
    val feedGridState = rememberLazyGridState()
    val searchGridState = rememberLazyGridState()
    var playingKey by rememberSaveable { mutableStateOf<String?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    // Una búsqueda nueva empieza arriba del todo.
    LaunchedEffect(query) { searchGridState.scrollToItem(0) }

    if (fullscreen && current != null) {
        FullscreenPlayer(
            item = current,
            hasVideo = hasVideo,
            loadState = loadState,
            isPlaying = isPlaying,
            player = player,
            onTogglePlay = onTogglePlay,
            onNext = onNext,
            onPrevious = onPrevious,
            onExit = { onFullscreenChange(false) },
            repeatOne = repeatOne,
            onToggleRepeat = onToggleRepeat,
        )
        return
    }

    val scope = rememberCoroutineScope()
    fun closeSearch() {
        searchOpen = false
        onQueryChange("")
    }
    // En Inicio, Atrás no sale de la app: si hay una búsqueda abierta, la cierra y la borra.
    BackHandler(enabled = true) { if (searchOpen) closeSearch() }

    val homeFeed = remember(recommended, downloaded) {
        Feed(
            listOf(
                FeedSection("para-ti", FeedSource.PARA_TI, recommended),
                FeedSection("celular", FeedSource.CELULAR, downloaded),
            ),
            endless = true,
        )
    }
    val searchFeed = remember(searchLocal, searchOnline) {
        Feed(
            listOf(
                FeedSection("buscar-celular", FeedSource.CELULAR, searchLocal),
                FeedSection("buscar-youtube", FeedSource.YOUTUBE, searchOnline),
            ),
            endless = false,
        )
    }
    val searching = searchOpen && query.isNotBlank()
    val feed = if (searching) searchFeed else homeFeed
    val gridState = if (searching) searchGridState else feedGridState

    // ¿La tarjeta que reproduce está a la vista? Si no, el mini reproductor toma el video.
    val playingCardVisible by remember(gridState) {
        derivedStateOf {
            val key = playingKey
            key != null && gridState.layoutInfo.visibleItemsInfo.any { it.key == key }
        }
    }
    val miniVisible = current != null && !playingCardVisible

    // Seguir la canción: la misma canción puede estar en varias tarjetas, y con el auto-avance
    // (siguiente / anterior) el video pasa a otra tarjeta. Si la niña estaba mirando el video,
    // el feed se desplaza para que siga a la vista; si no, el mini reproductor lo muestra.
    LaunchedEffect(current?.id, feed) {
        val previousKey = playingKey
        val visible = gridState.layoutInfo.visibleItemsInfo
        val newKey = resolvePlayingKey(feed, current?.id, previousKey, visible.map { it.index })
        val wasWatching = previousKey != null && visible.any { it.key == previousKey }
        // Se asigna antes de desplazar: si llega otra canción a mitad de la animación, el
        // efecto se cancela y la clave ya quedó al día.
        playingKey = newKey
        if (wasWatching && newKey != null && newKey != previousKey) {
            val target = feed.indexOfKey(newKey)
            if (target >= 0) gridState.animateScrollToItem(target)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Colores.Feed)
            .safeDrawingPadding()
    ) {
        TopBar(
            onOpenCaregiver = onOpenCaregiver,
            hasInternet = hasInternet,
            searchOpen = searchOpen,
            onOpenSearch = { searchOpen = true },
            onCloseSearch = ::closeSearch,
            query = query,
            onQueryChange = onQueryChange,
        )

        Box(Modifier.weight(1f)) {
            val nothingToShow = !searching && recommended.isEmpty() && downloaded.isEmpty()
            val noResults = searching && feed.size == 0 && !searchingOnline
            when {
                noResults -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.SearchOff, contentDescription = "Sin resultados", tint = Colores.Gris, modifier = Modifier.size(96.dp))
                }
                nothingToShow -> EmptyState()
                else -> FeedGrid(
                    feed = feed,
                    gridState = gridState,
                    showLoading = searching && searchingOnline,
                    bottomExtra = if (miniVisible) AltoMiniReproductor + 24.dp else 0.dp,
                    current = current,
                    playingKey = playingKey,
                    videoActive = !miniVisible,
                    isPlaying = isPlaying,
                    loadState = loadState,
                    hasVideo = hasVideo,
                    player = player,
                    onSelect = { entry ->
                        playingKey = entry.key
                        onPlay(entry.queue, entry.index)
                    },
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onFullscreen = { onFullscreenChange(true) },
                    repeatOne = repeatOne,
                    onToggleRepeat = onToggleRepeat,
                )
            }

            MiniPlayerSlot(
                visible = miniVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                if (current != null) {
                    MiniPlayer(
                        item = current,
                        hasVideo = hasVideo,
                        isPlaying = isPlaying,
                        player = player,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        videoActive = miniVisible,
                        onOpen = {
                            scope.launch {
                                var target = feed.indexOfKey(playingKey)
                                if (target < 0) {
                                    val visible = gridState.layoutInfo.visibleItemsInfo.map { it.index }
                                    val key = resolvePlayingKey(feed, current.id, null, visible)
                                    if (key != null) {
                                        playingKey = key
                                        target = feed.indexOfKey(key)
                                    }
                                }
                                if (target >= 0) gridState.animateScrollToItem(target)
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Entrada y salida del mini reproductor (deslizar + desvanecer). */
@Composable
private fun MiniPlayerSlot(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) { content() }
}

/** Feed de tarjetas (una columna en teléfono vertical; varias en pantallas anchas). */
@Composable
private fun FeedGrid(
    feed: Feed,
    gridState: LazyGridState,
    showLoading: Boolean,
    bottomExtra: Dp,
    current: PlayableItem?,
    playingKey: String?,
    /** La tarjeta que reproduce está a la vista y tiene el video (no el mini reproductor). */
    videoActive: Boolean,
    isPlaying: Boolean,
    loadState: LoadState,
    hasVideo: Boolean,
    player: Player,
    onSelect: (FeedEntry) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onFullscreen: () -> Unit,
    repeatOne: Boolean,
    onToggleRepeat: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val horizontal = if (maxWidth < AnchoTarjetasBordeABorde) 0.dp else Dimens.Separacion
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 340.dp),
            contentPadding = PaddingValues(
                start = horizontal,
                end = horizontal,
                top = 12.dp,
                bottom = 12.dp + bottomExtra,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(count = feed.size, key = { feed[it].key }) { position ->
                val entry = feed[position]
                VideoCard(
                    entry = entry,
                    current = current,
                    inline = current != null && entry.key == playingKey && entry.item.id == current.id,
                    videoActive = videoActive,
                    isPlaying = isPlaying,
                    loadState = loadState,
                    hasVideo = hasVideo,
                    player = player,
                    onSelect = { onSelect(entry) },
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onFullscreen = onFullscreen,
                    repeatOne = repeatOne,
                    onToggleRepeat = onToggleRepeat,
                )
            }
            if (showLoading) {
                item(key = "buscando", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Colores.Rojo, modifier = Modifier.size(48.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    onOpenCaregiver: () -> Unit,
    hasInternet: Boolean,
    searchOpen: Boolean,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Dimens.TocableMinimo)
            .background(Colores.Fondo),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searchOpen) {
            // Modo búsqueda: flecha para volver + buscador con el teclado ya abierto.
            val focusRequester = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
            Spacer(Modifier.width(8.dp))
            RoundButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                description = "Volver",
                background = Colores.Superficie,
                size = Dimens.TocableMinimo,
                onClick = onCloseSearch,
                tint = Colores.Texto,
            )
            Spacer(Modifier.width(8.dp))
            SearchBar(query, onQueryChange, Modifier.weight(1f), focusRequester)
            Spacer(Modifier.width(Dimens.Separacion))
        } else {
            Spacer(Modifier.width(Dimens.Separacion))
            CaregiverLogo(onOpenCaregiver)
            Spacer(Modifier.width(8.dp))
            // Marca al estilo de YouTube: texto en negrita con letras algo juntas.
            Text(
                text = "Música",
                color = Colores.Texto,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                ),
            )
            Spacer(Modifier.weight(1f))
            if (!hasInternet) {
                // Sin internet: solo se muestran las canciones descargadas.
                Icon(
                    Icons.Filled.CloudOff,
                    contentDescription = "Sin internet",
                    tint = Colores.Gris,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(Dimens.Separacion))
            }
            RoundButton(
                icon = Icons.Filled.Search,
                description = "Buscar",
                background = Colores.Superficie,
                size = Dimens.TocableMinimo,
                onClick = onOpenSearch,
                tint = Colores.Texto,
            )
            Spacer(Modifier.width(8.dp))
        }
    }
}

/**
 * Logo de la app. Acceso oculto: mantener presionado 5 s sin soltar ni salirse del logo
 * abre la zona del cuidador. Un toque corto no hace nada visible; el anillo solo aparece
 * tras ~1 s de presión.
 */
@Composable
private fun CaregiverLogo(onOpenCaregiver: () -> Unit) {
    val descripcionLogo = stringResource(R.string.cd_app_logo)
    val open by rememberUpdatedState(onOpenCaregiver)
    var holding by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(CAREGIVER_HOLD_MS.toInt(), easing = LinearEasing))
        } else {
            progress.snapTo(0f)
        }
    }
    Box(
        Modifier
            .size(Dimens.TocableMinimo)
            .semantics { contentDescription = descripcionLogo }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    holding = true
                    // Solo se abre si se cumplen los 5 s. Soltar o salirse del logo
                    // (waitForUpOrCancellation termina antes) cancela.
                    var completed = true
                    try {
                        withTimeoutOrNull(CAREGIVER_HOLD_MS) {
                            waitForUpOrCancellation()
                            completed = false
                        }
                    } finally {
                        holding = false
                    }
                    if (completed) open()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (progress.value > 0.2f) {
            CircularProgressIndicator(
                progress = { progress.value },
                color = Colores.Rojo,
                strokeWidth = 4.dp,
                modifier = Modifier.fillMaxSize(),
            )
        }
        AppLogo(ancho = 40.dp)
    }
}

@Composable
private fun EmptyState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppLogo(ancho = 160.dp)
            Spacer(Modifier.height(Dimens.Separacion))
            Text(
                text = stringResource(R.string.empty_library),
                color = Colores.Gris,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(Dimens.Separacion * 2))
            // Pista para el cuidador; solo se ve mientras no hay canciones guardadas.
            Text(
                text = stringResource(R.string.empty_library_hint),
                color = Colores.Gris,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = Dimens.Separacion * 2),
            )
        }
    }
}

/**
 * Tarjeta del feed. Con [inline] el video se reproduce dentro de la miniatura. Tocar una
 * tarjeta que no reproduce la empieza; tocar la que ya reproduce solo muestra sus controles
 * (no reinicia la canción). Los botones del video consumen su toque, así que no activan
 * también el de la tarjeta.
 */
@Composable
private fun VideoCard(
    entry: FeedEntry,
    current: PlayableItem?,
    inline: Boolean,
    videoActive: Boolean,
    isPlaying: Boolean,
    loadState: LoadState,
    hasVideo: Boolean,
    player: Player,
    onSelect: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onFullscreen: () -> Unit,
    repeatOne: Boolean,
    onToggleRepeat: () -> Unit,
) {
    val item = entry.item
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "escalaTarjeta")
    // Cada toque sobre la información de la tarjeta que reproduce vuelve a mostrar sus controles.
    var controlsRequests by remember { mutableIntStateOf(0) }
    val onCardClick: () -> Unit = { if (inline) controlsRequests++ else onSelect() }
    val sounding = current != null && item.id == current.id

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(FormaTarjeta)
            .background(Colores.Tarjeta)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(if (inline) Color.Black else Colores.Superficie),
            contentAlignment = Alignment.Center,
        ) {
            if (inline && current != null) {
                InlinePlayer(
                    item = current,
                    isPlaying = isPlaying,
                    loadState = loadState,
                    hasVideo = hasVideo,
                    player = player,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onFullscreen = onFullscreen,
                    repeatOne = repeatOne,
                    onToggleRepeat = onToggleRepeat,
                    controlsRequests = controlsRequests,
                    videoActive = videoActive,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .safeClickable(onCardClick, onPressedChange = { pressed = it })
                        .semantics { contentDescription = item.title },
                    contentAlignment = Alignment.Center,
                ) {
                    val thumbnail = item.thumbnailModel
                    if (thumbnail != null) {
                        AsyncImage(
                            model = thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Filled.MusicNote, null, tint = Colores.Gris, modifier = Modifier.size(64.dp))
                    }
                    if (sounding) {
                        // Otra copia de la canción que suena: el video está en otra tarjeta.
                        Icon(
                            Icons.Filled.GraphicEq, null, tint = Colores.Foco,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(Dimens.IconoMinimo)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                .padding(4.dp),
                        )
                    }
                    item.durationText?.let {
                        Text(
                            text = it,
                            color = Colores.Blanco,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        CardInfo(
            entry = entry,
            sounding = sounding,
            modifier = Modifier
                .fillMaxWidth()
                .safeClickable(onCardClick, onPressedChange = { pressed = it }),
        )
    }
}

/** Avatar del canal + título + "@canal" + insignia de origen, como bajo cada video de YouTube. */
@Composable
private fun CardInfo(entry: FeedEntry, sounding: Boolean, modifier: Modifier = Modifier) {
    val item = entry.item
    val handle = channelHandle(item.artists)
    Row(
        modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(Color(AvatarColors[avatarColorIndex(item.artists, AvatarColors.size)]), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = avatarInitial(item.artists),
                color = Colores.Blanco,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = Colores.Texto,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (handle.isNotEmpty()) {
                Text(
                    text = handle,
                    color = Colores.Gris,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                // Ícono rojo y texto normal: el rojo sobre blanco (4:1) no llega a AA en letra pequeña.
                sounding -> MetaLine(Icons.Filled.GraphicEq, "Sonando", Colores.Rojo, Colores.Texto)
                entry.source == FeedSource.CELULAR -> MetaLine(Icons.Filled.OfflinePin, "En el celular", Colores.Verde)
                entry.source == FeedSource.PARA_TI -> MetaLine(Icons.Filled.AutoAwesome, "Para ti", Colores.Gris)
                else -> MetaLine(Icons.Filled.Search, "En YouTube", Colores.Gris)
            }
        }
    }
}

@Composable
private fun MetaLine(icon: ImageVector, text: String, color: Color, textColor: Color = color) {
    Row(
        Modifier.padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Video dentro de la miniatura de la tarjeta. Mismas reglas que [FullscreenPlayer]: el primer
 * toque solo muestra los controles, se ocultan solos a los 4 s mientras suena y, en pausa,
 * permanecen visibles (el play siempre está al alcance). La barra roja de abajo siempre se ve.
 */
@Composable
private fun InlinePlayer(
    item: PlayableItem,
    isPlaying: Boolean,
    loadState: LoadState,
    hasVideo: Boolean,
    player: Player,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onFullscreen: () -> Unit,
    repeatOne: Boolean,
    onToggleRepeat: () -> Unit,
    /** Sube cada vez que se toca la información de la tarjeta: vuelve a mostrar los controles. */
    controlsRequests: Int,
    /** La tarjeta está a la vista (si no, el video lo tiene el mini reproductor). */
    videoActive: Boolean,
    modifier: Modifier = Modifier,
) {
    var controlsVisible by remember { mutableStateOf(false) }
    // Cada interacción reinicia la cuenta para ocultar los controles.
    var interactions by remember { mutableIntStateOf(0) }
    val initialRequests = remember { controlsRequests }
    LaunchedEffect(controlsRequests) {
        if (controlsRequests != initialRequests) {
            controlsVisible = true
            interactions++
        }
    }
    LaunchedEffect(controlsVisible, interactions, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(INLINE_CONTROLS_VISIBLE_MS)
            controlsVisible = false
        }
    }
    fun act(block: () -> Unit): () -> Unit = {
        block()
        interactions += 1
    }
    // En pausa los controles no se ocultan. Mientras carga se deja ver el progreso de carga.
    val loading = loadState is LoadState.Searching || loadState is LoadState.Buffering
    val shown = controlsVisible || (!isPlaying && !loading)

    Box(
        modifier
            .background(Color.Black)
            .safeClickable({
                controlsVisible = !controlsVisible
                interactions++
            }),
        contentAlignment = Alignment.Center,
    ) {
        PlayerSurface(item, hasVideo, player, Modifier.fillMaxSize(), active = videoActive)
        LoadingOverlay(loadState)

        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                // La fila central sube un poco para no tocar el botón de pantalla completa
                // en una miniatura de 360 x 202 dp.
                Row(
                    Modifier
                        .align(Alignment.Center)
                        .offset(y = (-24).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Separacion),
                ) {
                    RoundButton(Icons.Filled.SkipPrevious, "Anterior", Color.Black.copy(alpha = 0.55f), Dimens.TocableMinimo, act(onPrevious))
                    RoundButton(
                        if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (isPlaying) "Pausa" else "Reproducir",
                        Colores.Rojo, Dimens.BotonPrincipal, act(onTogglePlay),
                    )
                    RoundButton(Icons.Filled.SkipNext, "Siguiente", Color.Black.copy(alpha = 0.55f), Dimens.TocableMinimo, act(onNext))
                }
                RepeatButton(
                    on = repeatOne,
                    onToggle = act(onToggleRepeat),
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                )
                RoundButton(
                    icon = Icons.Filled.Fullscreen,
                    description = "Pantalla completa",
                    background = Color.Black.copy(alpha = 0.55f),
                    size = Dimens.TocableMinimo,
                    onClick = act(onFullscreen),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                )
            }
        }

        ProgressLine(player, 3.dp, Modifier.align(Alignment.BottomStart))
    }
}

/**
 * Línea roja de avance (pista gris translúcida). Lee la posición del reproductor cada ~500 ms
 * y la dibuja sin recomponer.
 */
@Composable
private fun ProgressLine(player: Player, height: Dp, modifier: Modifier = Modifier) {
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(player) {
        while (true) {
            fraction = progressFraction(player.currentPosition, player.duration)
            delay(500)
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(Color.Gray.copy(alpha = 0.45f))
            .drawBehind {
                drawRect(Colores.Rojo, size = Size(size.width * fraction, size.height))
            },
    )
}

/**
 * Mini reproductor (como el de YouTube): aparece abajo cuando la tarjeta que reproduce no se
 * ve. El video sigue aquí. Tocar el video o el texto lleva de vuelta a la tarjeta.
 */
@Composable
private fun MiniPlayer(
    item: PlayableItem,
    hasVideo: Boolean,
    isPlaying: Boolean,
    player: Player,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    /** Falso durante la animación de salida: la tarjeta ya recuperó el video. */
    videoActive: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(8.dp)
            .background(Colores.Tarjeta)
    ) {
        ProgressLine(player, 2.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .height(AltoMiniReproductor),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .safeClickable(onOpen)
                    .semantics { contentDescription = item.title },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black),
                ) {
                    PlayerSurface(item, hasVideo, player, Modifier.fillMaxSize(), active = videoActive)
                }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(
                        text = item.title,
                        color = Colores.Texto,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.artists.isNotBlank()) {
                        Text(
                            text = item.artists,
                            color = Colores.Gris,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            RoundButton(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (isPlaying) "Pausa" else "Reproducir",
                Colores.Rojo, Dimens.TocableMinimo, onTogglePlay,
            )
            Spacer(Modifier.width(Dimens.Separacion))
            RoundButton(Icons.Filled.SkipNext, "Siguiente", Colores.Superficie, Dimens.TocableMinimo, onNext, tint = Colores.Texto)
            Spacer(Modifier.width(8.dp))
        }
    }
}

/** Video (si la canción lo tiene) o la miniatura grande (solo audio). */
@Composable
internal fun PlayerSurface(
    item: PlayableItem,
    hasVideo: Boolean,
    player: Player,
    modifier: Modifier,
    /**
     * Si esta superficie debe mostrar el video. El reproductor tiene UNA sola salida de video:
     * la tarjeta y el mini reproductor nunca están activos a la vez, y la inactiva suelta el
     * reproductor. Así, aunque la tarjeta siga compuesta fuera de la pantalla, no se queda con
     * una superficie vieja (se vería negro con el audio sonando).
     */
    active: Boolean = true,
) {
    if (hasVideo) {
        AndroidView(
            factory = { ctx ->
                // TextureView (ver el layout): se recorta y se desplaza bien dentro de la lista.
                LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView
            },
            update = {
                val wanted = if (active) player else null
                if (it.player !== wanted) it.player = wanted
            },
            // Media3 solo limpia la superficie si es la actual: pasar el video de la tarjeta
            // al mini reproductor (o a pantalla completa) es seguro.
            onRelease = { it.player = null },
            modifier = modifier,
        )
    } else {
        AsyncImage(
            model = item.thumbnailModel,
            contentDescription = item.title,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    }
}

/** Botón pequeño para repetir la canción actual. Rojo con "1" cuando está activo. */
@Composable
internal fun RepeatButton(on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    RoundButton(
        icon = if (on) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
        description = if (on) "Repetir esta canción: activado" else "Repetir esta canción",
        background = Color.Black.copy(alpha = 0.55f),
        size = 48.dp,
        onClick = onToggle,
        modifier = modifier,
        tint = if (on) Colores.Rojo else Colores.Blanco.copy(alpha = 0.85f),
    )
}

@Composable
internal fun RoundButton(
    icon: ImageVector,
    description: String,
    background: Color,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Colores.Blanco,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .safeClickable(onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

/**
 * Progreso de carga sobre el área del video:
 *  - "Buscando la canción…" (pidiendo los enlaces a YouTube): anillo girando + segundos.
 *  - "Cargando NN %" (porcentaje real de lo necesario para empezar a sonar).
 */
@Composable
internal fun LoadingOverlay(state: LoadState) {
    if (state !is LoadState.Searching && state !is LoadState.Buffering) return
    var seconds by remember(state is LoadState.Searching) { mutableIntStateOf(0) }
    if (state is LoadState.Searching) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(1_000)
                seconds++
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                when (state) {
                    is LoadState.Buffering -> {
                        CircularProgressIndicator(
                            progress = { state.percent / 100f },
                            color = Colores.Rojo,
                            trackColor = Colores.Superficie,
                            strokeWidth = 8.dp,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Text("${state.percent}%", color = Colores.Blanco, style = MaterialTheme.typography.titleLarge)
                    }
                    else -> CircularProgressIndicator(
                        color = Colores.Rojo,
                        trackColor = Colores.Superficie,
                        strokeWidth = 8.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = when (state) {
                    is LoadState.Buffering -> "Cargando la canción"
                    else -> if (seconds >= 6) "Buscando la canción… ($seconds s)" else "Buscando la canción…"
                },
                color = Colores.Blanco,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
