package tgo1014.gridlauncher.domain

/**
 * The sizes the resize badge steps a tile through, in whole cells: small, wide, large, and back to
 * small. Windows Phone cycled its three tile sizes from one arrow in exactly this way, so a size
 * is never more than two taps off.
 */
object TileSizes {
    private val steps = listOf(1 to 1, 2 to 1, 2 to 2)
    /** Windows Phone's own three: small, medium and wide, on a grid fine enough to hold them. */
    private val mosaic = listOf(1 to 1, 2 to 2, 4 to 2)
    /** From this many cells across, one cell is a small tile rather than a medium one. */
    const val MOSAIC_COLUMNS = 4

    /** The size after [width] by [height] on a grid [columns] wide. A size that is not one of the steps starts the cycle again. */
    fun next(width: Int, height: Int, columns: Int): Pair<Int, Int> {
        val fitting = (if (columns >= MOSAIC_COLUMNS) mosaic else steps).filter { it.first <= columns.coerceAtLeast(1) }
        val index = fitting.indexOf(width to height)
        return fitting[(index + 1).mod(fitting.size)]
    }
}
