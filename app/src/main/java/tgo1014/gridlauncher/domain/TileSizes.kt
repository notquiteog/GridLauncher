package tgo1014.gridlauncher.domain

/**
 * The sizes the resize badge steps a tile through, in whole cells: small, wide, large, and back to
 * small. Windows Phone cycled its three tile sizes from one arrow in exactly this way, so a size
 * is never more than two taps off.
 */
object TileSizes {
    private val steps = listOf(1 to 1, 2 to 1, 2 to 2)

    /** The size after [width] by [height] on a grid [columns] wide. A size that is not one of the steps starts the cycle again. */
    fun next(width: Int, height: Int, columns: Int): Pair<Int, Int> {
        val fitting = steps.filter { it.first <= columns.coerceAtLeast(1) }
        val index = fitting.indexOf(width to height)
        return fitting[(index + 1).mod(fitting.size)]
    }
}
