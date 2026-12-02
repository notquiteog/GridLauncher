package tgo1014.gridlauncher.domain

import tgo1014.gridlauncher.domain.models.App
import tgo1014.gridlauncher.live.BuiltInTiles
import tgo1014.gridlauncher.ui.models.GridItem

/**
 * The Start a new install opens on: a Windows Phone mosaic rather than a row of whatever apps came
 * first. Phone and messages lead as medium tiles, a block of four small tiles sits beside them, and
 * the live hubs take the wide slots, because those are the tiles with something to say.
 *
 * Apps are found by what their package is called, which is a guess and is treated as one: a slot
 * whose app is not on the device is given to the next app nobody else claimed, and a slot that
 * still has nothing is simply left out and the rest close up.
 */
object StartSeed {
    const val COLUMNS = 6

    private val phone = listOf("dialer", ".phone", "incallui")
    private val messages = listOf("messaging", ".mms", ".sms", "messages")
    private val camera = listOf("camera")
    private val settings = listOf(".settings")
    private val browser = listOf("chrome", "browser", "firefox", "fenix", "brave", "duckduckgo")
    private val store = listOf("vending", "fdroid", "store")
    private val mail = listOf("android.gm", "mail", "outlook")
    private val maps = listOf(".maps", "osmand", "organicmaps")

    private data class Slot(val keys: List<String>?, val hub: String?, val x: Int, val y: Int, val width: Int, val height: Int)

    private val mosaic = listOf(
        Slot(phone, null, 0, 0, 2, 2), Slot(messages, null, 2, 0, 2, 2),
        Slot(camera, null, 4, 0, 1, 1), Slot(settings, null, 5, 0, 1, 1), Slot(browser, null, 4, 1, 1, 1), Slot(store, null, 5, 1, 1, 1),
        Slot(null, BuiltInTiles.CLOCK, 0, 2, 4, 2), Slot(null, BuiltInTiles.PHOTOS, 4, 2, 2, 2),
        Slot(mail, null, 0, 4, 2, 2), Slot(null, BuiltInTiles.CALENDAR, 2, 4, 4, 2),
        Slot(null, BuiltInTiles.WEATHER, 0, 6, 4, 2), Slot(maps, null, 4, 6, 2, 2),
        Slot(null, BuiltInTiles.MUSIC, 0, 8, 4, 2), Slot(null, BuiltInTiles.PEOPLE, 4, 8, 2, 2),
    )

    fun layout(apps: List<App>, columns: Int = COLUMNS): List<GridItem> {
        if (columns < COLUMNS) return plain(apps, columns)
        val hubs = BuiltInTiles.apps.associateBy { it.packageName }
        val taken = mutableSetOf<String>()
        fun match(keys: List<String>) = apps.firstOrNull { app -> app.packageName !in taken && keys.any { app.packageName.contains(it, ignoreCase = true) } }
        // Named apps claim their slots first, so a leftover can never take an app a later slot wanted.
        val named = mosaic.associateWith { slot -> slot.keys?.let(::match)?.also { taken += it.packageName } }
        val tiles = mosaic.mapNotNull { slot ->
            val app = slot.hub?.let { hubs[it] } ?: named[slot]
                ?: apps.firstOrNull { it.packageName !in taken }?.also { taken += it.packageName }
            app?.let { GridItem(app = it, width = slot.width, height = slot.height, x = slot.x, y = slot.y) }
        }.mapIndexed { index, tile -> tile.copy(id = index) }
        return GridPlacement.reflow(tiles, columns)
    }

    /** The coarse grid has no small tiles to build a mosaic from, so it gets two hubs and a block of apps. */
    private fun plain(apps: List<App>, columns: Int): List<GridItem> {
        val hubs = BuiltInTiles.apps
        val tiles = listOf(GridItem(id = 0, app = hubs[0], width = 1), GridItem(id = 1, app = hubs[1], width = (columns - 1).coerceIn(1, 2), height = 1, x = 1)) +
            apps.take(8).mapIndexed { index, app -> GridItem(id = index + 2, app = app, width = 1, x = index % columns, y = 1 + index / columns) }
        return GridPlacement.reflow(tiles, columns)
    }
}
