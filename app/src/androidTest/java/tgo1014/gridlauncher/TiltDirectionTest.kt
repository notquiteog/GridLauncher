package tgo1014.gridlauncher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import tgo1014.gridlauncher.ui.composables.TileTilt

/**
 * The tile tilt is only right if a pressed edge moves away from the finger, and which sign of
 * rotation does that is the platform's convention, not ours. This draws a square turned by exactly
 * what [TileTilt] returns for a press on one edge and measures it: the edge that was pressed has to
 * come out smaller than the one opposite, because it is further from the eye.
 */
@RunWith(AndroidJUnit4::class)
class TiltDirectionTest {
    private fun render(aboutX: Float, aboutY: Float): Bitmap {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val parent = FrameLayout(context)
        val square = View(context).apply { setBackgroundColor(Color.RED) }
        parent.addView(square, FrameLayout.LayoutParams(200, 200).apply { leftMargin = 100; topMargin = 100 })
        parent.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, 400, 400)
        // Thirty degrees rather than the nine a tile uses, so the difference is many pixels, in
        // the same direction.
        square.rotationX = aboutX * 30f / TileTilt.MAX_DEGREES
        square.rotationY = aboutY * 30f / TileTilt.MAX_DEGREES
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        parent.draw(Canvas(bitmap))
        return bitmap
    }

    private fun red(pixel: Int) = Color.red(pixel) > 200 && Color.green(pixel) < 60 && Color.alpha(pixel) > 200
    private fun columnHeight(bitmap: Bitmap, x: Int) = (0 until bitmap.height).count { red(bitmap.getPixel(x, it)) }
    private fun rowWidth(bitmap: Bitmap, y: Int) = (0 until bitmap.width).count { red(bitmap.getPixel(it, y)) }
    private fun columns(bitmap: Bitmap) = (0 until bitmap.width).filter { columnHeight(bitmap, it) > 0 }
    private fun rows(bitmap: Bitmap) = (0 until bitmap.height).filter { rowWidth(bitmap, it) > 0 }

    @Test fun tiltLeansAwayFromTheFinger() {
        val (rightX, rightY) = TileTilt.rotation(1f, .5f)
        val right = render(rightX, rightY)
        val across = columns(right)
        assertTrue("the square was not drawn", across.size > 20)
        val leftEdge = columnHeight(right, across.first() + 3)
        val rightEdge = columnHeight(right, across.last() - 3)
        assertTrue("pressed on the right, the right edge must recede: left $leftEdge, right $rightEdge", rightEdge < leftEdge)

        val (bottomX, bottomY) = TileTilt.rotation(.5f, 1f)
        val bottom = render(bottomX, bottomY)
        val down = rows(bottom)
        assertTrue("the square was not drawn", down.size > 20)
        val topEdge = rowWidth(bottom, down.first() + 3)
        val bottomEdge = rowWidth(bottom, down.last() - 3)
        assertTrue("pressed at the bottom, the bottom edge must recede: top $topEdge, bottom $bottomEdge", bottomEdge < topEdge)
    }
}
