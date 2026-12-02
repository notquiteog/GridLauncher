package tgo1014.gridlauncher.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import tgo1014.gridlauncher.domain.AppIconManager
import tgo1014.gridlauncher.domain.models.DispatcherProvider
import tgo1014.gridlauncher.domain.models.Icon
import java.io.File
import javax.inject.Inject

/**
 * Caches each app's own, unmodified default icon and normalises it to a consistent optical size.
 *
 * Apps draw their icon at wildly different scales inside the same 256px canvas, so a raw copy
 * makes some look tiny and others oversized in a fixed-size tile. We keep the original artwork
 * untouched and only record the drawn bounds, so the tile can inset an under-filled icon without
 * recolouring or redrawing anything the app did not draw.
 */
class AppIconManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatcherProvider: DispatcherProvider,
    private val packageManager: PackageManager,
) : AppIconManager {
    override suspend fun getIcon(packageName: String): Icon = withContext(dispatcherProvider.io) {
        @Suppress("DEPRECATION")
        val updated = packageManager.getPackageInfo(packageName, 0).lastUpdateTime
        // "tile" replaced "default" when icons stopped being cached through the system mask: an
        // adaptive icon is now stored as the whole square it was designed on, so a tile can run
        // its colour to its own corners the way a Windows Phone tile did.
        val prefix = "${packageName}_tile_"
        val glyphPrefix = "${packageName}_glyph_"
        val file = File(context.cacheDir, "$prefix$updated.png")
        val glyph = File(context.cacheDir, "$glyphPrefix$updated.png")
        if (!file.exists()) {
            val drawable = packageManager.getApplicationIcon(packageName)
            val adaptive = drawable as? AdaptiveIconDrawable
            val bitmap = adaptive?.let { renderLayers(listOfNotNull(it.background, it.foreground)) } ?: drawable.toBitmap(SIZE, SIZE)
            // Written to a sibling and renamed, so a reader never decodes half a file.
            write(bitmap, file)
            // The glyph is an extra. Failing to draw one must never cost the app its icon.
            runCatching {
                val mark = adaptive?.let { it.monochrome ?: it.foreground }?.let { renderLayers(listOf(it)) }
                if (mark != null && isGlyph(mark)) write(mark, glyph) else glyph.delete()
            }
            context.cacheDir.listFiles()?.filter {
                it != file && it != glyph && !it.name.endsWith(".tmp") && (it.name.startsWith(prefix) || it.name.startsWith(glyphPrefix) ||
                    it.name.startsWith("${packageName}_default_") || it.name == "${packageName}_icon.png" || it.name == "${packageName}_bg.png")
            }?.forEach { it.delete() }
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        val edges = bitmap?.let { measured ->
            val pixels = IntArray(measured.width * measured.height)
            measured.getPixels(pixels, 0, measured.width, 0, 0, measured.width, measured.height)
            val edge = iconEdgeColor(pixels, measured.width, measured.height)
            measured.recycle()
            edge to opticalScale(pixels, measured.width, measured.height)
        }
        Icon(iconFilePath = file.absolutePath, edgeColor = edges?.first, fill = edges?.second ?: 1f,
            glyphFilePath = glyph.takeIf { it.exists() }?.absolutePath)
    }

    private fun write(bitmap: Bitmap, target: File) {
        // Two refreshes can cache the same icon at once - startup and a package broadcast do - so
        // each writes a staging file of its own. Whichever rename lands second replaces an identical
        // file, and a rename that loses outright still leaves a complete icon in place.
        val staging = File.createTempFile(target.name, ".tmp", target.parentFile)
        try {
            staging.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (!staging.renameTo(target) && !target.exists()) staging.copyTo(target, overwrite = true)
        } finally { staging.delete() }
    }

    /**
     * Draws adaptive-icon layers unmasked. A layer is a 108dp canvas of which the middle 72dp is
     * the part a launcher shows, so the layers are drawn half as large again and the outer sixth
     * on every side falls off the bitmap.
     */
    private fun renderLayers(layers: List<Drawable>): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val full = SIZE * 108 / 72
        val inset = (full - SIZE) / 2
        layers.forEach { layer ->
            val bounds = Rect(layer.bounds)
            layer.setBounds(-inset, -inset, full - inset, full - inset)
            layer.draw(canvas)
            layer.bounds = bounds
        }
        return bitmap
    }

    /** A layer only works as a glyph if it has a shape: a layer that fills its square has none. */
    private fun isGlyph(bitmap: Bitmap): Boolean {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return glyphCoverage(pixels) in 0.02f..0.80f
    }

    /**
     * How much of the canvas the app actually painted, as a 0..1 fraction. Below 1 means the icon is
     * inset inside its own frame; the tile scales that back up so every icon reads at one size.
     */
    private fun opticalScale(pixels: IntArray, width: Int, height: Int): Float {
        val alphaThreshold = 8
        var left = width; var right = -1; var top = height; var bottom = -1
        for (y in 0 until height) for (x in 0 until width) {
            if (android.graphics.Color.alpha(pixels[y * width + x]) > alphaThreshold) {
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                if (y > bottom) bottom = y
            }
        }
        if (right < left || bottom < top) return 1f
        val longest = maxOf(right - left + 1, bottom - top + 1).toFloat()
        return (longest / maxOf(width, height)).coerceIn(0.35f, 1f)
    }

    private companion object { const val SIZE = 256 }
}

/** The share of a layer that is painted at all, which is what tells a glyph from a filled plate. */
internal fun glyphCoverage(pixels: IntArray): Float =
    if (pixels.isEmpty()) 0f else pixels.count { (it ushr 24) > 40 }.toFloat() / pixels.size
