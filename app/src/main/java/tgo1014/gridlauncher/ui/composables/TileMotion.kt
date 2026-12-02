package tgo1014.gridlauncher.ui.composables

/**
 * The Windows Phone tilt: a pressed tile leans away under the finger, as if it were a physical
 * plate pushed at that point, rather than shrinking evenly. Kept free of Compose so the geometry
 * can be checked on its own.
 */
object TileTilt {
    /** The lean of a one-cell tile pressed on its very edge, in degrees. */
    const val MAX_DEGREES = 9f
    /** How far the whole tile sinks at full press. */
    const val SINK = 0.03f

    /**
     * Rotation about the horizontal and the vertical axis for a press at ([x], [y]), each a 0..1
     * fraction of the tile. A press in the middle leans nowhere and only sinks. A wider tile leans
     * less, so its far edge travels about as far as a small tile's does.
     *
     * In Android's convention a positive turn about the vertical axis carries the right-hand edge
     * away from the viewer, but a positive turn about the horizontal axis brings the bottom edge
     * towards them, so the vertical lean is negated. That asymmetry was measured, not assumed: a
     * device test draws the turned tile and checks which edge recedes.
     */
    fun rotation(x: Float, y: Float, width: Int = 1, height: Int = 1): Pair<Float, Float> {
        val horizontal = (x.coerceIn(0f, 1f) - .5f) * 2f
        val vertical = (y.coerceIn(0f, 1f) - .5f) * 2f
        // The added zero turns a negative zero into a plain one, so a centre press compares equal to no lean.
        return -vertical * MAX_DEGREES / height.coerceAtLeast(1) + 0f to horizontal * MAX_DEGREES / width.coerceAtLeast(1)
    }
}

/**
 * The turnstile: when an app opens, the tiles swing away on a hinge down the left edge of the
 * screen, feathered so they leave one after another and the tile that was tapped leaves last.
 * Coming back, they swing in the same way in reverse.
 */
object Turnstile {
    const val OUT_MILLIS = 300
    const val IN_MILLIS = 380
    /** How much of the timeline is spent staggering the tiles rather than turning any one of them. */
    const val FEATHER = 0.45f
    const val DEGREES = 78f

    /**
     * Where one tile is in its own swing, 0 at rest and 1 gone, given the shared [progress].
     * [order] is the tile's place in the feather, 0 for the first to leave and 1 for the last.
     */
    fun local(progress: Float, order: Float): Float {
        val start = order.coerceIn(0f, 1f) * FEATHER
        return ((progress - start) / (1f - FEATHER)).coerceIn(0f, 1f)
    }

    /**
     * A tile's place in the feather, from where it sits on screen: [x] and [y] are its top-left
     * corner as 0..1 fractions of the window. Tiles leave from the bottom of the screen upwards
     * and, within a row, from the right, which is the order a hinge on the left would release them
     * in; the tapped tile is held to the very end.
     */
    fun order(x: Float, y: Float, tapped: Boolean): Float {
        if (tapped) return 1f
        val fromBottom = 1f - y.coerceIn(0f, 1f)
        val fromRight = 1f - x.coerceIn(0f, 1f)
        return (fromBottom * .8f + fromRight * .2f).coerceIn(0f, .9f)
    }

    /** Ease in: a door starts slowly and is moving fastest as it leaves. */
    fun ease(value: Float): Float = value * value
}
