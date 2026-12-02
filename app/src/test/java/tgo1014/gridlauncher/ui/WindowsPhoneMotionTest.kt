package tgo1014.gridlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tgo1014.gridlauncher.data.glyphCoverage
import tgo1014.gridlauncher.domain.TileSizes
import tgo1014.gridlauncher.domain.models.TileSettings
import tgo1014.gridlauncher.ui.composables.TileTilt
import tgo1014.gridlauncher.ui.composables.Turnstile
import tgo1014.gridlauncher.ui.theme.accentName
import tgo1014.gridlauncher.ui.theme.accentPalette

class WindowsPhoneMotionTest {
    @Test fun aPressInTheMiddleOnlySinks() {
        assertEquals(0f to 0f, TileTilt.rotation(.5f, .5f))
    }

    @Test fun aTileLeansTowardsThePressedEdge() {
        val (aboutX, aboutY) = TileTilt.rotation(1f, 1f)
        // Positive about the vertical axis carries the right edge away; it takes a negative turn
        // about the horizontal axis to carry the bottom edge away. See tiltLeansAwayFromTheFinger.
        assertEquals(TileTilt.MAX_DEGREES, aboutY, 0.001f)
        assertEquals(-TileTilt.MAX_DEGREES, aboutX, 0.001f)
        val (topX, leftY) = TileTilt.rotation(0f, 0f)
        assertEquals(-TileTilt.MAX_DEGREES, leftY, 0.001f)
        assertEquals(TileTilt.MAX_DEGREES, topX, 0.001f)
    }

    @Test fun aWiderTileLeansLessAndAPressOffTheTileIsClamped() {
        val (_, small) = TileTilt.rotation(1f, .5f, width = 1)
        val (_, wide) = TileTilt.rotation(1f, .5f, width = 3)
        assertTrue(wide < small && wide > 0f)
        assertEquals(TileTilt.rotation(1f, 1f), TileTilt.rotation(7f, 7f))
        assertEquals(TileTilt.rotation(1f, 1f), TileTilt.rotation(1f, 1f, width = 0, height = 0))
    }

    @Test fun turnstileStartsAtRestAndEndsWithEveryTileGone() {
        for (order in listOf(0f, .3f, .9f, 1f)) {
            assertEquals(0f, Turnstile.local(0f, order), 0.0001f)
            assertEquals(1f, Turnstile.local(1f, order), 0.0001f)
        }
    }

    @Test fun turnstileFeathersFromTheBottomUpAndHoldsTheTappedTileToTheEnd() {
        val bottom = Turnstile.order(x = .5f, y = .9f, tapped = false)
        val top = Turnstile.order(x = .5f, y = .1f, tapped = false)
        val tapped = Turnstile.order(x = .5f, y = .9f, tapped = true)
        assertTrue(bottom < top && top < tapped)
        // Half way through, the bottom row has moved further than the top, and the tapped tile is still in place.
        assertTrue(Turnstile.local(.4f, bottom) > Turnstile.local(.4f, top))
        assertEquals(0f, Turnstile.local(.4f, tapped), 0.0001f)
        // Every tile's swing only ever moves forward.
        var last = 0f
        for (step in 0..20) { val now = Turnstile.local(step / 20f, top); assertTrue(now >= last); last = now }
    }

    @Test fun resizeBadgeCyclesSmallWideLargeAndBack() {
        assertEquals(2 to 1, TileSizes.next(1, 1, 3))
        assertEquals(2 to 2, TileSizes.next(2, 1, 3))
        assertEquals(1 to 1, TileSizes.next(2, 2, 3))
        // A size from the sheet that is not one of the steps starts the cycle again.
        assertEquals(1 to 1, TileSizes.next(3, 2, 3))
        // Nothing wider than the grid is ever offered.
        assertEquals(1 to 1, TileSizes.next(1, 1, 1))
    }

    @Test fun aFilledLayerIsNotAGlyphAndAnEmptyOneIsNotEither() {
        assertEquals(0f, glyphCoverage(IntArray(0)), 0f)
        assertEquals(1f, glyphCoverage(IntArray(16) { 0xFF336699.toInt() }), 0f)
        assertEquals(.25f, glyphCoverage(IntArray(16) { if (it < 4) 0xFFFFFFFF.toInt() else 0 }), 0f)
    }

    @Test fun accentPaletteKeepsTheOriginalSixFirstAndNamesEveryColour() {
        assertEquals(listOf(0xFF0078D7, 0xFF008A00, 0xFFB4009E, 0xFFD24726, 0xFF643EBF, 0xFF006D77), accentPalette.take(6).map { it.first })
        assertEquals(accentPalette.size, accentPalette.map { it.first }.toSet().size)
        assertEquals(accentPalette.size, accentPalette.map { it.second }.toSet().size)
        assertEquals("Cobalt", accentName(0xFF0050EF))
        assertEquals("Accent", accentName(0xFF123456))
        assertTrue(TileSettings().accentColor in accentPalette.map { it.first })
    }

    @Test fun windowsPhoneDefaults() {
        val settings = TileSettings()
        assertTrue(settings.turnstile)
        assertTrue(!settings.showStartHeader && !settings.systemFont && !settings.accentTiles)
    }
}
