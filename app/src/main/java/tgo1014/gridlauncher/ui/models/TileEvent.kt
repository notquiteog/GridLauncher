package tgo1014.gridlauncher.ui.models

import tgo1014.gridlauncher.domain.models.Direction

sealed class TileEvent {
    data class OnCellSize(val width: Int, val height: Int) : TileEvent()
    data object OnTogglePositionPin : TileEvent()
    data class OnTileMoved(val direction: Direction) : TileEvent()
    data class OnTileColorChanged(val color: Long?) : TileEvent()
    data object OnRemoveClicked : TileEvent()
    data object OnTileSettingsSheetDismissed : TileEvent()
    /** The unpin badge on a tile in edit mode: acts on that tile, with no sheet open. */
    data class OnQuickUnpin(val item: tgo1014.gridlauncher.ui.models.GridItem) : TileEvent()
    /** The resize badge on a tile in edit mode: steps that tile to its next size. */
    data class OnQuickResize(val item: tgo1014.gridlauncher.ui.models.GridItem) : TileEvent()
}