package tgo1014.gridlauncher.domain.models

import kotlinx.serialization.Serializable
import java.io.File

/**
 * A cached copy of the app's own, unmodified default icon plus the opaque colour of its outer
 * edge, which becomes the flat tile colour. `bgFilePath` is kept only so older stored layouts
 * still decode; no replacement background has been shipped since the first release.
 */
@Serializable
data class Icon(
    val iconFilePath: String? = null,
    val bgFilePath: String? = null,
    val edgeColor: Long? = null,
    /** How much of the icon's own canvas it actually paints, 0.35..1. Used to even out tile sizes. */
    val fill: Float = 1f,
    /**
     * The icon's glyph on its own, with nothing behind it: the app's monochrome layer where it
     * published one, its adaptive foreground otherwise. Null for an icon that is a single flat
     * bitmap, which has no glyph to separate. This is what a tinted or accent tile draws.
     */
    val glyphFilePath: String? = null,
) {
    /**
     * An icon drawn on white, or on nothing at all, has no colour to give a tile: a white tile is a
     * hole in a dark Start. Where such an icon also has a glyph, the tile takes the accent colour and
     * carries the glyph, which is what Windows Phone did with every app that brought no colour.
     */
    val pale: Boolean get() = glyphFilePath != null && paleEdge

    /**
     * Whether the icon's own edge is too light to be a tile colour, glyph or no glyph. An icon like
     * this with no glyph to separate still gets an accent tile, and sits on it as its own plate.
     */
    val paleEdge: Boolean get() = iconFilePath != null && (edgeColor == null || edgeColor.let { c ->
        val r = (c shr 16 and 0xFF) / 255f; val g = (c shr 8 and 0xFF) / 255f; val b = (c and 0xFF) / 255f
        0.2126f * r + 0.7152f * g + 0.0722f * b > 0.82f
    })
    val iconFile: File? get() = iconFilePath?.let { File(it) }
    val glyphFile: File? get() = glyphFilePath?.let { File(it) }
}
