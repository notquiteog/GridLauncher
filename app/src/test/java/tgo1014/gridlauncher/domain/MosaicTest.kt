package tgo1014.gridlauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tgo1014.gridlauncher.domain.models.App
import tgo1014.gridlauncher.domain.models.Icon
import tgo1014.gridlauncher.live.BuiltInTiles
import tgo1014.gridlauncher.live.WeatherPlace
import tgo1014.gridlauncher.live.WeatherTiles
import tgo1014.gridlauncher.ui.models.GridItem

class MosaicTest {
    private fun app(name: String, pkg: String = "app.$name") = App(name, pkg)
    private fun overlapFree(grid: List<GridItem>) = grid.all { a -> grid.none { b -> a !== b && GridPlacement.overlaps(a, b) } }

    @Test fun doublingTheGridKeepsEveryTileWhereItWasAndTheSizeItWas() {
        val grid = listOf(
            GridItem(1, app("a"), 1, 1, x = 0, y = 0), GridItem(2, app("b"), 2, 1, x = 1, y = 0),
            GridItem(3, app("c"), 3, 2, x = 0, y = 1),
        )
        val fine = GridScale.finer(grid, 6)
        assertEquals(listOf(listOf(0, 0, 2, 2), listOf(2, 0, 4, 2), listOf(0, 2, 6, 4)), fine.map { listOf(it.x, it.y, it.width, it.height) })
        assertTrue(overlapFree(fine))
        // And back again lands on the layout it started from.
        assertEquals(grid.map { listOf(it.x, it.y, it.width, it.height) }, GridScale.coarser(fine, 3).map { listOf(it.x, it.y, it.width, it.height) })
    }

    @Test fun aGroupHeaderStaysOneRowAndTheRowsUnderItClosesUp() {
        val header = GridItem(1, App("Group", BuiltInTiles.GROUP), 3, 1, x = 0, y = 0, groupLabel = "Work")
        val second = GridItem(3, App("Group", BuiltInTiles.GROUP), 3, 1, x = 0, y = 2, groupLabel = "Play")
        val grid = listOf(header, GridItem(2, app("a"), 1, 1, x = 0, y = 1), second, GridItem(4, app("b"), 1, 1, x = 2, y = 3))
        val fine = GridScale.finer(grid, 6)
        assertEquals(listOf(0, 1, 3, 4), fine.map { it.y })
        assertEquals(listOf(6, 2, 6, 2), fine.map { it.width })
        assertEquals(listOf(1, 2, 1, 2), fine.map { it.height })
        assertTrue(overlapFree(fine))
        assertEquals(grid.map { it.y }, GridScale.coarser(fine, 3).map { it.y })
    }

    @Test fun settlingClosesGapsWithoutChangingColumnsOrMovingPinnedTiles() {
        val grid = listOf(
            GridItem(1, app("a"), 2, 2, x = 0, y = 0), GridItem(2, app("b"), 2, 2, x = 2, y = 3),
            GridItem(3, app("c"), 1, 1, x = 0, y = 6), GridItem(4, app("d"), 1, 1, x = 5, y = 4, positionPinned = true),
        )
        val settled = GridPlacement.settle(grid)
        assertTrue(overlapFree(settled))
        assertEquals(grid.associate { it.id to it.x }, settled.associate { it.id to it.x })
        assertEquals(mapOf(1 to 0, 2 to 0, 3 to 2, 4 to 4), settled.associate { it.id to it.y })
        assertEquals(settled, GridPlacement.settle(settled))
    }

    @Test fun resizeCyclesSmallMediumWideOnTheFineGrid() {
        assertEquals(2 to 2, TileSizes.next(1, 1, 6))
        assertEquals(4 to 2, TileSizes.next(2, 2, 6))
        assertEquals(1 to 1, TileSizes.next(4, 2, 6))
        // Four across has room for a wide tile too; three does not, and keeps its own steps.
        assertEquals(4 to 2, TileSizes.next(2, 2, 4))
        assertEquals(2 to 1, TileSizes.next(1, 1, 3))
    }

    @Test fun firstRunIsAMosaicOfTheAppsThatAreActuallyThere() {
        val apps = listOf(
            app("Phone", "com.google.android.dialer"), app("Messages", "com.google.android.apps.messaging"),
            app("Camera", "com.android.camera2"), app("Settings", "com.android.settings"), app("Chrome", "com.android.chrome"),
            app("Gmail", "com.google.android.gm"), app("Maps", "com.google.android.apps.maps"), app("Drive", "com.google.android.apps.docs"),
        )
        val start = StartSeed.layout(apps)
        assertTrue(overlapFree(start))
        assertTrue(start.all { it.x + it.width <= StartSeed.COLUMNS })
        assertEquals(start.size, start.map { it.id }.toSet().size)
        fun tile(pkg: String) = start.single { it.app.packageName == pkg }
        assertEquals(listOf(0, 0, 2, 2), tile("com.google.android.dialer").let { listOf(it.x, it.y, it.width, it.height) })
        assertEquals(listOf(4, 2), tile(BuiltInTiles.WEATHER).let { listOf(it.width, it.height) })
        assertEquals(1, tile("com.android.settings").width)
        // No store on this device, so that small slot goes to an app nobody else wanted.
        assertEquals(1, tile("com.google.android.apps.docs").width)
        assertEquals(start.size, start.map { it.app.packageName }.toSet().size)
    }

    @Test fun firstRunSurvivesADeviceWithAlmostNothingOnIt() {
        val start = StartSeed.layout(listOf(app("Only", "com.example.only")))
        assertTrue(overlapFree(start))
        assertEquals(1, start.count { !it.app.packageName.startsWith("grid://") })
        assertTrue(StartSeed.layout(emptyList()).all { it.app.packageName.startsWith("grid://") })
        assertTrue(overlapFree(StartSeed.layout(listOf(app("a"), app("b")), columns = 3)))
    }

    @Test fun anIconOnWhiteWithAGlyphIsPaleAndOneWithColourIsNot() {
        assertTrue(Icon(iconFilePath = "i", edgeColor = 0xFFFFFFFF, glyphFilePath = "g").pale)
        assertTrue(Icon(iconFilePath = "i", edgeColor = null, glyphFilePath = "g").pale)
        assertFalse(Icon(edgeColor = 0xFF4285F4, glyphFilePath = "g").pale)
        // With no glyph to fall back on, the icon is all there is, so it is drawn as it is.
        assertFalse(Icon(edgeColor = 0xFFFFFFFF).pale)
        // It still cannot colour a tile, so the tile takes the accent and the icon sits on it.
        assertTrue(Icon(iconFilePath = "i", edgeColor = 0xFFFFFFFF).paleEdge)
        assertFalse(Icon(iconFilePath = "i", edgeColor = 0xFF4285F4).paleEdge)
        assertFalse(Icon().paleEdge)
    }

    @Test fun weatherForecastParsesAndRounds() {
        val body = """{"current":{"time":"2026-12-02T10:00","temperature_2m":12.6,"weather_code":3},
            "daily":{"time":["2026-12-02","2026-12-03"],"weather_code":[61,51],"temperature_2m_max":[13.3,10.9],"temperature_2m_min":[8.9,9.4]}}"""
        val place = WeatherPlace("London", "England, United Kingdom", 51.5, -0.12)
        val weather = WeatherTiles.parse(body, place, "celsius", 42L)
        assertEquals(13, weather.temperature)
        assertEquals("Cloudy", weather.condition)
        assertEquals(listOf(13 to 9, 11 to 9), weather.days.map { it.high to it.low })
        assertEquals("Light rain", WeatherTiles.describe(weather.days.first().code))
        assertEquals(42L, weather.fetched)
    }

    @Test fun aBrokenForecastIsRejectedRatherThanHalfShown() {
        assertNull(runCatching { WeatherTiles.parse("""{"daily":{}}""", WeatherPlace("x", "", 0.0, 0.0), "celsius", 0) }.getOrNull())
        assertNull(runCatching { WeatherTiles.parse("not json", WeatherPlace("x", "", 0.0, 0.0), "celsius", 0) }.getOrNull())
    }

    @Test fun placesParseAndImpossibleCoordinatesAreDropped() {
        val body = """{"results":[{"name":"Seattle","latitude":47.6,"longitude":-122.3,"admin1":"Washington","country":"United States"},
            {"name":"Nowhere","latitude":947.6,"longitude":-122.3},{"latitude":1.0,"longitude":1.0}]}"""
        val places = WeatherTiles.parsePlaces(body)
        assertEquals(listOf("Seattle, Washington, United States"), places.map { it.label })
        assertTrue(WeatherTiles.parsePlaces("""{"generationtime_ms":0.5}""").isEmpty())
    }

    @Test fun fahrenheitOnlyWhereTheCountryUsesIt() {
        assertEquals("fahrenheit", WeatherTiles.unit("US"))
        assertEquals("celsius", WeatherTiles.unit("GB"))
        assertEquals("celsius", WeatherTiles.unit(""))
    }
}
