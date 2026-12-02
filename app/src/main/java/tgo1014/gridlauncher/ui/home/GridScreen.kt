package tgo1014.gridlauncher.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.launch
import tgo1014.gridlauncher.domain.FolderEdit
import tgo1014.gridlauncher.domain.models.App
import tgo1014.gridlauncher.live.BuiltInTiles
import tgo1014.gridlauncher.live.QuietHours
import tgo1014.gridlauncher.ui.composables.Hotseat
import tgo1014.gridlauncher.ui.composables.StartHeader
import tgo1014.gridlauncher.ui.composables.TileLayout
import tgo1014.gridlauncher.ui.composables.sheets.TileSettingsBottomSheet
import tgo1014.gridlauncher.ui.models.GridItem
import tgo1014.gridlauncher.ui.models.SettingsEvent
import tgo1014.gridlauncher.ui.models.TileEvent
import tgo1014.gridlauncher.ui.theme.LocalGlass

@Composable
fun GridScreenScreen(
    state: HomeState, hazeState: HazeState = remember { HazeState() },
    onItemClicked: (GridItem) -> Unit = {}, onItemDropped: (GridItem, Int, Int) -> Unit = { _, _, _ -> },
    onItemLongClicked: (GridItem) -> Unit = {}, onFooterClicked: () -> Unit = {},
    onTileEvent: (TileEvent) -> Unit = {}, onEditLayout: (Boolean) -> Unit = {},
    onSettingsEvent: (SettingsEvent) -> Unit = {}, showAllAppsLink: Boolean = true,
    onOpenApp: (App) -> Unit = {}, onFolderChanged: (GridItem) -> Unit = {},
    onHandoffFocusHandled: () -> Unit = {}, isActivePane: Boolean = true,
) {
    val glass = LocalGlass.current
    var headerScroll by remember(state.profile) { mutableFloatStateOf(0f) }
    val collapseRange = with(androidx.compose.ui.platform.LocalDensity.current) { 260.dp.toPx() }
    val headerConnection = remember(collapseRange, state.profile) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                headerScroll = (headerScroll - consumed.y).coerceIn(0f, collapseRange)
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    BackHandler(enabled = isActivePane && state.isEditingLayout && state.itemBeingEdited == null) { onEditLayout(false) }
    var focusedId by remember(state.profile) { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.handoffFocus) { if (state.handoffFocus != null) { focusedId = state.handoffFocus; onHandoffFocusHandled() } }
    val focused = state.grid.firstOrNull { it.id == focusedId }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isActivePane) { if (isActivePane) runCatching { focusRequester.requestFocus() } }

    fun handleKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val key = when (event.key) {
            Key.DirectionUp -> GridKeyboard.Key.Up
            Key.DirectionDown -> GridKeyboard.Key.Down
            Key.DirectionLeft -> GridKeyboard.Key.Left
            Key.DirectionRight, Key.Tab -> GridKeyboard.Key.Right
            else -> null
        }
        val moved = key?.let { GridKeyboard.move(state.grid, focusedId, it) }
        return when {
            // Only consume the key if the cursor actually moved, so focus can leave the grid.
            moved != null && moved != focusedId -> { focusedId = moved; true }
            event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar -> {
                focused?.let { onItemClicked(it) }; true
            }
            else -> false
        }
    }
    // Start fades back in after an app closes, the way the stock launchers do. A plain state flag
    // rather than a suspending Animatable, so nothing has to block the main thread from a lifecycle
    // callback.
    var inForeground by remember { mutableStateOf(true) }
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> inForeground = false
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> inForeground = true
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    // The turnstile. One number drives every tile, read inside their draw layers, so running it
    // recomposes nothing.
    val turn = remember { androidx.compose.animation.core.Animatable(0f) }
    var tapped by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val turnstileOn = glass.motion && state.tileSettings.turnstile
    fun launches(item: GridItem) = !item.isGroup && (item.destination != null ||
        !item.app.packageName.startsWith("grid://") || BuiltInTiles.intent(item.app.packageName) != null)
    // A second tap while the tiles are already leaving must not open the app twice.
    var leaving by remember { mutableStateOf(false) }
    fun clicked(item: GridItem) {
        if (leaving) return
        if (!turnstileOn || state.isEditingLayout || !launches(item) || turn.value > 0f) { onItemClicked(item); return }
        leaving = true
        scope.launch {
            val linear = androidx.compose.animation.core.LinearEasing
            try {
                tapped = item.id
                turn.animateTo(1f, androidx.compose.animation.core.tween(tgo1014.gridlauncher.ui.composables.Turnstile.OUT_MILLIS, easing = linear))
            } finally {
                // The app opens whether or not the swing was allowed to finish.
                leaving = false
                onItemClicked(item)
            }
            // Nothing took the screen - the app is gone, or Android refused the launch - so the
            // tiles must not be left swung away with nothing in front of them.
            kotlinx.coroutines.delay(1_000)
            if (inForeground) turn.animateTo(0f, androidx.compose.animation.core.tween(tgo1014.gridlauncher.ui.composables.Turnstile.IN_MILLIS, easing = linear))
        }
    }
    LaunchedEffect(inForeground, turnstileOn) {
        if (!turnstileOn) { turn.snapTo(0f); return@LaunchedEffect }
        if (inForeground && turn.value > 0f) {
            tapped = null
            turn.animateTo(0f, androidx.compose.animation.core.tween(tgo1014.gridlauncher.ui.composables.Turnstile.IN_MILLIS, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    val returnAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (inForeground) 1f else 0f,
        animationSpec = if (glass.motion) androidx.compose.animation.core.tween(200) else androidx.compose.animation.core.snap(),
        label = "Return")
    // See-through tiles: the page is one solid sheet with a window cut out of it for every tile,
    // in its own offscreen layer so the cut reaches through to the wallpaper behind the launcher.
    val tileWindows = remember(state.profile) { androidx.compose.runtime.mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val pageOrigin = remember { FloatArray(2) }
    val page = if (state.tileSettings.darkTheme) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White
    val sheet = if (!glass.seeThrough) Modifier else Modifier
        .onPlaced { val at = it.positionInWindow(); pageOrigin[0] = at.x; pageOrigin[1] = at.y }
        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawBehind {
            drawRect(page)
            tileWindows.values.forEach { hole ->
                drawRect(androidx.compose.ui.graphics.Color.Black, topLeft = androidx.compose.ui.geometry.Offset(hole.left - pageOrigin[0], hole.top - pageOrigin[1]),
                    size = hole.size, blendMode = androidx.compose.ui.graphics.BlendMode.Clear)
            }
        }
    CompositionLocalProvider(tgo1014.gridlauncher.ui.theme.LocalTileWindows provides if (glass.seeThrough) tileWindows else null) {
    Column(Modifier.fillMaxSize().graphicsLayer { alpha = returnAlpha }.then(sheet).systemBarsPadding()
        .nestedScroll(headerConnection).focusRequester(focusRequester).focusable().onPreviewKeyEvent(::handleKey)) {
        Box(Modifier.fillMaxWidth().animateContentSize(if (glass.motion) spring(dampingRatio = .9f, stiffness = 350f) else snap())) {
            if (state.tileSettings.oneHanded) Spacer(Modifier.height(100.dp))
            // With no header the tiles start where Windows Phone started them: just under the bar.
            else if (!state.tileSettings.showStartHeader) Spacer(Modifier.height(4.dp))
            StartHeader(visible = state.tileSettings.showStartHeader && !state.tileSettings.oneHanded, scrollFraction = headerScroll / collapseRange)
        }
        // Recreate lazy tile draw layers when switching palette; retained layers can otherwise
        // keep stale content while their backgrounds have already adopted the new theme.
        key(state.tileSettings.darkTheme) {
        TileLayout(grid = state.grid, columns = state.tileSettings.gridColumns, tileSettings = state.tileSettings,
            hazeState = hazeState, itemBeingEdited = state.itemBeingEdited, editingLayout = state.isEditingLayout,
            onItemLongClicked = onItemLongClicked, onItemClicked = ::clicked, onItemDropped = onItemDropped,
            focusedId = focusedId, onFocusTile = { focusedId = it.id }, profile = state.profile,
            turnstile = { turn.value }, turnstileTapped = { tapped }, onQuickEdit = onTileEvent,
            contentPadding = if (state.itemBeingEdited == null) PaddingValues(0.dp) else PaddingValues(bottom = 200.dp),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 4.dp))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Hotseat(state.appList, state.tileSettings.hotseat, onOpenApp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                if (showAllAppsLink) TextButton(onClick = onFooterClicked) {
                    Text("All apps", color = glass.ink, fontSize = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = glass.ink, modifier = Modifier.size(22.dp))
                }
                // Quiet is a state of the launcher, not a label for the arrow, so it sits at the end
                // of the row and keeps the leading corner to the one control Windows Phone put there.
                if (QuietHours.active(state.tileSettings)) {
                    Text("Quiet", color = glass.accent, fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                }
            }
        }
    }
    }
    val folderApps = remember(state.appList) { FolderEdit.candidates(state.appList) }
    TileSettingsBottomSheet(isShowing = state.isEditingLayout && state.itemBeingEdited != null,
        item = state.itemBeingEdited, onTileEvent = onTileEvent,
        folderApps = folderApps, onFolderChanged = onFolderChanged)
}
