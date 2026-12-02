package tgo1014.gridlauncher.ui.composables

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import tgo1014.gridlauncher.ui.theme.LocalGlass
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.HazeState
import eu.wewox.lazytable.*
import tgo1014.gridlauncher.domain.models.TileSettings
import tgo1014.gridlauncher.ui.models.GridItem
import tgo1014.gridlauncher.ui.theme.glassSurface

/** How tall a group header's row is drawn: one caption line and a little air above it. */
val GROUP_HEADER_HEIGHT = 40.dp

@Composable
fun TileLayout(
    grid: List<GridItem>, modifier: Modifier = Modifier, hazeState: HazeState = remember { HazeState() }, columns: Int = 3,
    tileSettings: TileSettings = TileSettings(), itemBeingEdited: GridItem? = null,
    editingLayout: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onItemClicked: (GridItem) -> Unit = {}, onItemDropped: (GridItem, Int, Int) -> Unit = { _, _, _ -> },
    onItemLongClicked: (GridItem) -> Unit = {}, focusedId: Int? = null, onFocusTile: (GridItem) -> Unit = {}, profile: String = "Personal",
    /** The turnstile's shared progress, 0 at rest and 1 with every tile gone, and the tile it was started from. */
    turnstile: () -> Float = { 0f }, turnstileTapped: () -> Int? = { null },
    onQuickEdit: (tgo1014.gridlauncher.ui.models.TileEvent) -> Unit = {},
) = BoxWithConstraints(modifier) {
    // LazyTable requires at least one item; an empty profile is intentionally blank.
    if (grid.isEmpty()) return@BoxWithConstraints
    val motion = LocalGlass.current.motion
    val unit = maxWidth / columns
    val pixels = with(LocalDensity.current) { unit.toPx() }
    // A drill-down path, so a folder can hold another folder.
    var openPath by remember(profile) { mutableStateOf<List<GridItem>>(emptyList()) }
    val folder = openPath.lastOrNull()?.takeIf { it.childCount > 0 }
    val contents = folder?.let { it.children.map { child -> filedTile(child) } + it.childFolders } ?: emptyList()
    // Choose a row boundary no tile crosses, preserving every saved grid coordinate.
    val boundary = remember(grid, folder?.id) {
        var edge = folder?.let { it.y + it.height } ?: Int.MAX_VALUE
        if (folder != null) repeat(grid.size) { edge = grid.filter { it.y < edge && it.y + it.height > edge }.maxOfOrNull { it.y + it.height } ?: edge }
        edge
    }
    val folderRows = if (folder == null) 0 else 1 + ((folder.childCount + columns - 1) / columns)
    fun shown(row: Int) = row + if (row >= boundary) folderRows else 0
    // A group header is a line of text, so its row is only as tall as a caption. Every other row
    // stays one whole cell, and the saved grid coordinates are untouched: only the drawing changes.
    val headerRows = remember(grid, boundary, folderRows) { grid.filter { it.isGroup }.map { shown(it.y) }.toSortedSet() }
    val headerHeight = GROUP_HEADER_HEIGHT.coerceAtMost(unit)
    val headerPixels = with(LocalDensity.current) { headerHeight.toPx() }
    fun top(row: Int) = row * pixels - headerRows.headSet(row).size * (pixels - headerPixels)
    val lastRow = remember(grid, folderRows) { (grid.maxOfOrNull { shown(it.y) + it.height } ?: 0) + 2 }
    val window = LocalView.current.rootView
    LazyTable(scrollDirection = LazyTableScrollDirection.VERTICAL, contentPadding = contentPadding,
        dimensions = lazyTableDimensions({ unit }, { row -> if (row in headerRows) headerHeight else unit })) {
        items(items = grid, key = { it.id }, layoutInfo = { tile -> LazyTableItem(column = tile.x, row = shown(tile.y), columnsCount = tile.width, rowsCount = tile.height) }) { tile ->
            val target = IntOffset((tile.x * pixels).roundToInt(), top(shown(tile.y)).roundToInt())
            val size = IntSize((tile.width * pixels).roundToInt(), (if (tile.isGroup) headerPixels else tile.height * pixels).roundToInt())
            // Where the tile sits in the window, for the turnstile. A plain holder rather than
            // state: it is only read while the turnstile is drawing, and must not recompose anything.
            val placed = remember { FloatArray(2) }
            val windows = tgo1014.gridlauncher.ui.theme.LocalTileWindows.current
            val window_ = windows != null && LocalGlass.current.seeThrough && tile.tileColor == null && !tile.isGroup && tile.widgetId < 0
            DisposableEffect(tile.id, window_) { onDispose { windows?.remove(tile.id) } }
            val position by animateIntOffsetAsState(target, if (motion) spring(dampingRatio = .86f, stiffness = 420f) else snap(), label = "Tile position")
            val dimensions by animateIntSizeAsState(size, if (motion) spring(dampingRatio = .9f, stiffness = 400f) else snap(), label = "Tile size")
            GridTile(tile, hazeState = hazeState, tileSettings = tileSettings, isEditMode = editingLayout,
                isKeyboardFocused = tile.id == focusedId, onQuickEdit = onQuickEdit,
                onFocus = { onFocusTile(tile) },
                onFolder = { openPath = openPath + it }, onItemClicked = onItemClicked,
                onItemLongClicked = onItemLongClicked, onItemDropped = { item, dx, dy ->
                    // Rows are not all one height any more, so the row a drop lands on is whichever
                    // row's top edge is nearest to where the tile's own top edge was let go.
                    val from = shown(item.y)
                    val landed = top(from) + dy
                    val to = (0..lastRow).minByOrNull { kotlin.math.abs(top(it) - landed) } ?: from
                    onItemDropped(item, kotlin.math.round(dx / pixels).toInt(), to - from)
                },
                modifier = Modifier.fillMaxSize().padding(2.dp)
                    .onPlaced {
                        val at = it.positionInWindow(); placed[0] = at.x; placed[1] = at.y
                        if (window_) windows?.set(tile.id, androidx.compose.ui.geometry.Rect(at, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())))
                    }
                    .graphicsLayer {
                        val progress = turnstile()
                        // Every property is set on every pass, at rest included, so a layer can
                        // never be left holding the last frame of a swing.
                        if (progress <= 0f || window.width <= 0 || window.height <= 0) {
                            rotationY = 0f; alpha = 1f; transformOrigin = TransformOrigin.Center
                            return@graphicsLayer
                        }
                        val order = Turnstile.order(placed[0] / window.width, placed[1] / window.height, tile.id == turnstileTapped())
                        val swing = Turnstile.ease(Turnstile.local(progress, order))
                        // The hinge is the left edge of the screen, not of the tile, so every tile
                        // turns about the same line and the page leaves as one door.
                        transformOrigin = TransformOrigin(-placed[0] / size.width.coerceAtLeast(1), .5f)
                        rotationY = Turnstile.DEGREES * swing
                        cameraDistance = 40f * density
                        alpha = 1f - swing
                    }
                    .graphicsLayer {
                    translationX = (position.x - target.x).toFloat(); translationY = (position.y - target.y).toFloat()
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = dimensions.width.toFloat() / size.width.coerceAtLeast(1); scaleY = dimensions.height.toFloat() / size.height.coerceAtLeast(1)
                })
        }
        if (folder != null) {
            items(count = 1, layoutInfo = { LazyTableItem(column = 0, row = boundary, columnsCount = columns, rowsCount = folderRows) }) {
                Column(Modifier.fillMaxSize().glassSurface(hazeState)) {
                    Row(Modifier.fillMaxWidth().height(unit), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(folder.app.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(10.dp))
                        TextButton(onClick = { openPath = if (openPath.size > 1) openPath.dropLast(1) else emptyList() }) {
                            Text(if (openPath.size > 1) "Up" else "Close")
                        }
                    }
                    contents.chunked(columns).forEach { row -> Row(Modifier.height(unit)) {
                        row.forEach { child -> GridTile(child, hazeState = hazeState, tileSettings = tileSettings,
                            onItemClicked = onItemClicked,
                            onFolder = { nested -> openPath = openPath + (contents.firstOrNull { it.id == nested.id } ?: nested) },
                            modifier = Modifier.weight(1f).fillMaxHeight()) }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    } }
                }
            }
        }
    }
}
