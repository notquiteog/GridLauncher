package tgo1014.gridlauncher.domain

import tgo1014.gridlauncher.ui.models.GridItem

/**
 * Changing how fine the grid is without changing the layout. Doubling the columns doubles every
 * tile's cells, so each tile covers exactly the screen it covered before and a single cell becomes
 * the small tile that the coarser grid had no room for. Halving is the same thing backwards.
 *
 * A group header is the one thing that does not scale: it is always a single row, so the rows under
 * each header are pulled up by the row the header did not grow into.
 */
object GridScale {
    fun finer(grid: List<GridItem>, columns: Int): List<GridItem> {
        val headers = grid.filter { it.isGroup }.map { it.y }
        fun row(y: Int) = y * 2 - headers.count { it < y }
        return grid.map { tile ->
            if (tile.isGroup) tile.copy(x = 0, y = row(tile.y), width = columns, height = 1)
            else tile.copy(x = tile.x * 2, y = row(tile.y), width = (tile.width * 2).coerceAtMost(columns), height = (tile.height * 2).coerceAtMost(4))
        }
    }

    fun coarser(grid: List<GridItem>, columns: Int): List<GridItem> {
        val headers = grid.filter { it.isGroup }.map { it.y }
        fun row(y: Int) = (y + headers.count { it < y } + 1) / 2
        return grid.map { tile ->
            if (tile.isGroup) tile.copy(x = 0, y = row(tile.y), width = columns, height = 1)
            else tile.copy(x = tile.x / 2, y = row(tile.y), width = ((tile.width + 1) / 2).coerceIn(1, columns), height = (tile.height + 1) / 2)
        }
    }
}
