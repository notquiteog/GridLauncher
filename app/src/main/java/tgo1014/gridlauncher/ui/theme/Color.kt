package tgo1014.gridlauncher.ui.theme

/**
 * The accent palette. The first six are the ones this launcher has always offered, in their
 * original order so nobody's chosen colour moves; the rest fill it out to the twenty Windows Phone 8
 * shipped with, by the names it gave them.
 */
val accentPalette: List<Pair<Long, String>> = listOf(
    0xFF0078D7 to "Blue", 0xFF008A00 to "Green", 0xFFB4009E to "Magenta", 0xFFD24726 to "Orange",
    0xFF643EBF to "Violet", 0xFF006D77 to "Teal",
    0xFFA4C400 to "Lime", 0xFF60A917 to "Grass", 0xFF00ABA9 to "Aqua", 0xFF1BA1E2 to "Cyan",
    0xFF0050EF to "Cobalt", 0xFF6A00FF to "Indigo", 0xFFF472D0 to "Pink", 0xFFA20025 to "Crimson",
    0xFFE51400 to "Red", 0xFFF0A30A to "Amber", 0xFFE3C800 to "Yellow", 0xFF825A2C to "Brown",
    0xFF6D8764 to "Olive", 0xFF647687 to "Steel", 0xFF76608A to "Mauve", 0xFF87794E to "Taupe",
)

/** Spoken names for the accent swatches, so a screen reader does not read raw hex. */
fun accentName(color: Long): String = when (color) {
    0xFF1C1C1C -> "Black"
    else -> accentPalette.firstOrNull { it.first == color }?.second ?: "Accent"
}
