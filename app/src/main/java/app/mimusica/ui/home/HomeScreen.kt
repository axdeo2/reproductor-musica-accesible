package app.mimusica.ui.home

import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.min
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

/** Tiempo que los controles del video grande quedan visibles mientras suena. */
private const val CONTROLS_VISIBLE_MS = 4_000L

/** Bajo este ancho (teléfono vertical) las tarjetas van de borde a borde, como en YouTube. */
private val AnchoTarjetasBordeABorde = 680.dp

private val FormaTarjeta = RoundedCornerShape(16.dp)

/** Mini reproductor flotante (abajo a la derecha): fracción del ancho de la pantalla y tope. */
private const val FraccionMini = 0.6f
private val AnchoMaximoMini = 320.dp
private val MargenMini = 12.dp
private val EsquinaMini = 12.dp

/**
 * Pantalla Inicio (modo niña), con el mismo recorrido que YouTube en el celular:
 *  1. Feed de tarjetas (miniatura 16:9, avatar, título, canal, insignia de origen).
 *  2. Tocar una tarjeta abre la **página del video**: el video grande arriba y, debajo, los
 *     datos de la canción y más música para seguir bajando y elegir otra.
 *  3. Arrastrar el video grande **hacia abajo** (o tocar ⌄, o Atrás) lo achica a un **mini
 *     reproductor** flotante abajo a la derecha, con reproducir/pausa y cerrar (X), y se
 *     vuelve a ver el feed. Tocar el mini reproductor (o arrastrarlo hacia arriba) lo
 *     agranda de nuevo.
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
    // (la niña vuelve al mismo punto del feed y de la página del video).
    val feedGridState = rememberLazyGridState()
    val searchGridState = rememberLazyGridState()
    val watchListState = rememberLazyListState()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    // Página del video abierta (true) o mini reproductor (false).
    var expanded by rememberSaveable { mutableStateOf(false) }
    // La niña cerró el mini reproductor con la X (vuelve al elegir otra canción).
    var miniClosed by rememberSaveable { mutableStateOf(false) }
    // 0 = página del video, 1 = mini reproductor. Se anima y se arrastra con el dedo.
    val sheet = remember { Animatable(if (expanded) 0f else 1f) }
    // Una búsqueda nueva empieza arriba del todo.
    LaunchedEffect(query) { searchGridState.scrollToItem(0) }
    // Si vuelve a sonar (por ejemplo, desde la notificación), el mini reproductor reaparece.
    LaunchedEffect(isPlaying) { if (isPlaying) miniClosed = false }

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
    fun moveSheet(toMini: Boolean) {
        expanded = !toMini
        scope.launch {
            sheet.animateTo(if (toMini) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow))
        }
    }
    fun closeSearch() {
        searchOpen = false
        onQueryChange("")
    }

    val playerShown = current != null && (expanded || !miniClosed)
    // En Inicio, Atrás no sale de la app: achica la página del video o cierra el buscador.
    BackHandler(enabled = true) {
        when {
            playerShown && expanded -> moveSheet(toMini = true)
            searchOpen -> closeSearch()
        }
    }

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
    // Más música debajo del video grande: el mismo feed, sin la canción que suena (como YouTube).
    val currentId = current?.id
    val moreMusic = remember(recommended, downloaded, currentId) {
        Feed(
            listOf(
                FeedSection("para-ti", FeedSource.PARA_TI, recommended.filterNot { it.id == currentId }),
                FeedSection("celular", FeedSource.CELULAR, downloaded.filterNot { it.id == currentId }),
            ),
            endless = true,
        )
    }
    val searching = searchOpen && query.isNotBlank()
    val feed = if (searching) searchFeed else homeFeed
    val gridState = if (searching) searchGridState else feedGridState

    /** Tocar una tarjeta: suena esa canción (si no sonaba ya) y se abre su página. */
    fun openVideo(entry: FeedEntry) {
        if (entry.item.id != current?.id) onPlay(entry.queue, entry.index)
        miniClosed = false
        scope.launch { watchListState.scrollToItem(0) }
        moveSheet(toMini = false)
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Colores.Feed)
            .safeDrawingPadding()
    ) {
        val layout = PlayerLayout(maxWidth, maxHeight)

        Column(Modifier.fillMaxSize()) {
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
                        // Que el mini reproductor no tape el último resultado de una búsqueda.
                        bottomExtra = if (playerShown) layout.miniHeight + MargenMini * 2 else 0.dp,
                        currentId = current?.id,
                        onSelect = ::openVideo,
                    )
                }
            }
        }

        if (playerShown && current != null) {
            PlayerLayer(
                layout = layout,
                progress = sheet.value,
                onDrag = { deltaFraction ->
                    scope.launch { sheet.snapTo((sheet.value + deltaFraction).coerceIn(0f, 1f)) }
                },
                onDragStopped = { velocity -> moveSheet(toMini = settlesToMini(sheet.value, velocity)) },
                onExpand = { moveSheet(toMini = false) },
                onMinimize = { moveSheet(toMini = true) },
                onClose = {
                    if (isPlaying) onTogglePlay()
                    miniClosed = true
                },
                item = current,
                isPlaying = isPlaying,
                loadState = loadState,
                hasVideo = hasVideo,
                player = player,
                onTogglePlay = onTogglePlay,
                onNext = onNext,
                onPrevious = onPrevious,
                onFullscreen = { onFullscreenChange(true) },
                repeatOne = repeatOne,
                onToggleRepeat = onToggleRepeat,
                moreMusic = moreMusic,
                watchListState = watchListState,
                onSelect = ::openVideo,
            )
        }
    }
}

/** Medidas del video grande (arriba, a todo el ancho) y del mini reproductor (abajo a la derecha). */
private class PlayerLayout(val width: Dp, val height: Dp) {
    val bigHeight: Dp = width * (9f / 16f)
    val miniWidth: Dp = min(width * FraccionMini, AnchoMaximoMini)
    val miniHeight: Dp = miniWidth * (9f / 16f)
    val miniX: Dp = width - miniWidth - MargenMini
    val miniY: Dp = height - miniHeight - MargenMini
}

/**
 * Reproductor que pasa de página del video ([progress] = 0) a mini reproductor ([progress] = 1).
 * Es UNA sola superficie de video que cambia de tamaño y de lugar: el video no se corta.
 */
@Composable
private fun PlayerLayer(
    layout: PlayerLayout,
    progress: Float,
    /** Arrastre vertical, en fracción del recorrido (positivo = hacia abajo). */
    onDrag: (Float) -> Unit,
    /** Se soltó el dedo, con la velocidad vertical en px/s. */
    onDragStopped: (Float) -> Unit,
    onExpand: () -> Unit,
    onMinimize: () -> Unit,
    onClose: () -> Unit,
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
    moreMusic: Feed,
    watchListState: LazyListState,
    onSelect: (FeedEntry) -> Unit,
) {
    val p = progress
    val isMini = p >= 1f
    val isBig = p <= 0f
    val travelPx = with(LocalDensity.current) { layout.miniY.toPx() }.coerceAtLeast(1f)
    val drag by rememberUpdatedState(onDrag)
    val dragState = rememberDraggableState { delta -> drag(delta / travelPx) }

    // Controles del video grande: el primer toque solo los muestra; se ocultan solos a los
    // 4 s mientras suena y, en pausa, quedan visibles (el play siempre está al alcance).
    var controlsVisible by remember { mutableStateOf(false) }
    var interactions by remember { mutableIntStateOf(0) }
    LaunchedEffect(controlsVisible, interactions, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(CONTROLS_VISIBLE_MS)
            controlsVisible = false
        }
    }
    fun act(block: () -> Unit): () -> Unit = {
        block()
        interactions += 1
    }
    val loading = loadState is LoadState.Searching || loadState is LoadState.Buffering

    // ---- Página del video: datos de la canción y más música (se desvanece al achicar) ----
    if (!isMini) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - p }
                .background(Colores.Fondo)
                // El feed de abajo no recibe toques mientras la página está encima.
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
        )
        LazyColumn(
            state = watchListState,
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = layout.bigHeight)
                .graphicsLayer {
                    alpha = 1f - p
                    translationY = p * travelPx
                },
        ) {
            item(key = "detalles") { WatchDetails(item) }
            items(count = moreMusic.size, key = { moreMusic[it].key }) { position ->
                val entry = moreMusic[position]
                VideoCard(entry = entry, sounding = entry.item.id == item.id, onSelect = { onSelect(entry) })
            }
        }
    }

    // ---- El video (grande o mini) ----
    val corner = EsquinaMini * p
    Box(
        Modifier
            .offset(x = lerp(0.dp, layout.miniX, p), y = lerp(0.dp, layout.miniY, p))
            .size(
                width = lerp(layout.width, layout.miniWidth, p),
                height = lerp(layout.bigHeight, layout.miniHeight, p),
            )
            .shadow(8.dp * p, RoundedCornerShape(corner))
            .clip(RoundedCornerShape(corner))
            .background(Color.Black)
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                onDragStarted = { controlsVisible = false },
                onDragStopped = { velocity -> onDragStopped(velocity) },
            )
            .safeClickable({
                if (isMini) onExpand()
                else {
                    controlsVisible = !controlsVisible
                    interactions++
                }
            })
            .semantics { contentDescription = if (isMini) "Abrir el video: ${item.title}" else item.title },
        contentAlignment = Alignment.Center,
    ) {
        PlayerSurface(item, hasVideo, player, Modifier.fillMaxSize())

        if (isBig) {
            LoadingOverlay(loadState)
            AnimatedVisibility(
                visible = controlsVisible || (!isPlaying && !loading),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                BigVideoControls(
                    isPlaying = isPlaying,
                    onMinimize = onMinimize,
                    onPrevious = act(onPrevious),
                    onTogglePlay = act(onTogglePlay),
                    onNext = act(onNext),
                    repeatOne = repeatOne,
                    onToggleRepeat = act(onToggleRepeat),
                    onFullscreen = act(onFullscreen),
                )
            }
        }

        if (isMini) {
            if (loading) {
                CircularProgressIndicator(
                    color = Colores.Rojo,
                    strokeWidth = 4.dp,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp).size(32.dp),
                )
            }
            // Como en YouTube: reproducir/pausa y cerrar, a la derecha. El resto del video
            // (o arrastrarlo hacia arriba) abre la página del video.
            Row(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundButton(
                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (isPlaying) "Pausa" else "Reproducir",
                    Colores.Rojo, Dimens.TocableMinimo, onTogglePlay,
                )
                RoundButton(Icons.Filled.Close, "Cerrar", Color.Black.copy(alpha = 0.55f), Dimens.TocableMinimo, onClose)
            }
        }

        ProgressLine(player, if (isMini) 2.dp else 3.dp, Modifier.align(Alignment.BottomStart))
    }
}

/** Controles sobre el video grande: ⌄ achicar, anterior / ▶ / siguiente, repetir y pantalla completa. */
@Composable
private fun BigVideoControls(
    isPlaying: Boolean,
    onMinimize: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    repeatOne: Boolean,
    onToggleRepeat: () -> Unit,
    onFullscreen: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        // Achicar a mini reproductor (lo mismo que arrastrar hacia abajo), como la ⌄ de YouTube.
        RoundButton(
            icon = Icons.Filled.KeyboardArrowDown,
            description = "Achicar el video",
            background = Color.Black.copy(alpha = 0.55f),
            size = Dimens.TocableMinimo,
            onClick = onMinimize,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
        )
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RoundButton(Icons.Filled.SkipPrevious, "Anterior", Color.Black.copy(alpha = 0.55f), Dimens.TocableMinimo, onPrevious)
            RoundButton(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (isPlaying) "Pausa" else "Reproducir",
                Colores.Rojo, Dimens.BotonPrincipal, onTogglePlay,
            )
            RoundButton(Icons.Filled.SkipNext, "Siguiente", Color.Black.copy(alpha = 0.55f), Dimens.TocableMinimo, onNext)
        }
        RepeatButton(
            on = repeatOne,
            onToggle = onToggleRepeat,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
        )
        RoundButton(
            icon = Icons.Filled.Fullscreen,
            description = "Pantalla completa",
            background = Color.Black.copy(alpha = 0.55f),
            size = Dimens.TocableMinimo,
            onClick = onFullscreen,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
        )
    }
}

/** Debajo del video grande: título, avatar y @canal de la canción que suena. */
@Composable
private fun WatchDetails(item: PlayableItem) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Colores.Fondo)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = item.title,
            color = Colores.Texto,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(item.artists)
            Column(Modifier.weight(1f)) {
                val handle = channelHandle(item.artists)
                if (handle.isNotEmpty()) {
                    Text(
                        text = handle,
                        color = Colores.Texto,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MetaLine(Icons.Filled.GraphicEq, "Sonando", Colores.Rojo, Colores.Texto)
            }
        }
    }
}

/** Feed de tarjetas (una columna en teléfono vertical; varias en pantallas anchas). */
@Composable
private fun FeedGrid(
    feed: Feed,
    gridState: LazyGridState,
    showLoading: Boolean,
    bottomExtra: Dp,
    currentId: String?,
    onSelect: (FeedEntry) -> Unit,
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
                VideoCard(entry = entry, sounding = entry.item.id == currentId, onSelect = { onSelect(entry) })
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
            // Marca: texto en negrita con letras algo juntas.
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
 * Tarjeta del feed: miniatura 16:9 y, debajo, avatar, título, @canal e insignia. Tocarla
 * abre la página del video (si ya sonaba, no reinicia la canción).
 */
@Composable
private fun VideoCard(entry: FeedEntry, sounding: Boolean, onSelect: () -> Unit) {
    val item = entry.item
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "escalaTarjeta")

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(FormaTarjeta)
            .background(Colores.Tarjeta)
            .safeClickable(onSelect, onPressedChange = { pressed = it })
            .semantics { contentDescription = item.title }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Colores.Superficie),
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
        CardInfo(entry = entry, sounding = sounding)
    }
}

/** Círculo con la inicial del artista (color estable por artista). */
@Composable
private fun Avatar(artists: String) {
    Box(
        Modifier
            .size(40.dp)
            .background(Color(AvatarColors[avatarColorIndex(artists, AvatarColors.size)]), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = avatarInitial(artists),
            color = Colores.Blanco,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Avatar del canal + título + "@canal" + insignia de origen, como bajo cada video de YouTube. */
@Composable
private fun CardInfo(entry: FeedEntry, sounding: Boolean) {
    val item = entry.item
    val handle = channelHandle(item.artists)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(item.artists)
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

/** Video (si la canción lo tiene) o la miniatura grande (solo audio). */
@Composable
internal fun PlayerSurface(
    item: PlayableItem,
    hasVideo: Boolean,
    player: Player,
    modifier: Modifier,
) {
    if (hasVideo) {
        AndroidView(
            factory = { ctx ->
                // TextureView (ver el layout): se recorta con esquinas redondeadas y cambia de
                // tamaño suavemente al pasar de video grande a mini reproductor.
                LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView
            },
            update = { if (it.player !== player) it.player = player },
            // Media3 solo limpia la superficie si es la actual: pasar el video a pantalla
            // completa (otra superficie) es seguro.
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
    size: Dp,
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
