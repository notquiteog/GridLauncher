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
    val iconFile: File? get() = iconFilePath?.let { File(it) }
    val glyphFile: File? get() = glyphFilePath?.let { File(it) }
}
