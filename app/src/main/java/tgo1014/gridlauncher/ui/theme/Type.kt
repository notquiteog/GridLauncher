package tgo1014.gridlauncher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import tgo1014.gridlauncher.R

/**
 * Selawik is Microsoft's own open-source stand-in for Segoe UI, drawn to the same metrics and
 * shipped under the SIL Open Font License. Segoe WP itself cannot be redistributed, so this is the
 * closest a launcher can legitimately get to the Windows Phone face. It covers Latin; anything else
 * falls through to the system font glyph by glyph, which is what Compose does for a missing glyph.
 *
 * Windows Phone leaned on Light and Semilight, so Light maps to the true Light cut and the
 * in-between weight Compose has no name for is registered at 350.
 */
val Selawik = FontFamily(
    Font(R.font.selawik_light, FontWeight.W200),
    Font(R.font.selawik_light, FontWeight.W300),
    Font(R.font.selawik_semilight, FontWeight(350)),
    Font(R.font.selawik_regular, FontWeight.W400),
    Font(R.font.selawik_semibold, FontWeight.W500),
    Font(R.font.selawik_semibold, FontWeight.W600),
    Font(R.font.selawik_bold, FontWeight.W700),
)

/** The Windows Phone "Semilight", the weight its app list and tile captions were set in. */
val SemiLight = FontWeight(350)

private fun typographyFor(family: FontFamily): Typography {
    val base = Typography()
    fun TextStyle.plain() = copy(fontFamily = family, letterSpacing = 0.sp)
    return Typography(
        displayLarge = base.displayLarge.plain(), displayMedium = base.displayMedium.plain(), displaySmall = base.displaySmall.plain(),
        headlineLarge = base.headlineLarge.plain().copy(fontWeight = FontWeight.Light),
        headlineMedium = base.headlineMedium.plain().copy(fontWeight = FontWeight.Light),
        headlineSmall = base.headlineSmall.plain().copy(fontWeight = FontWeight.Light),
        titleLarge = base.titleLarge.plain(), titleMedium = base.titleMedium.plain(), titleSmall = base.titleSmall.plain(),
        bodyLarge = base.bodyLarge.plain(), bodyMedium = base.bodyMedium.plain(), bodySmall = base.bodySmall.plain(),
        labelLarge = base.labelLarge.plain(), labelMedium = base.labelMedium.plain(), labelSmall = base.labelSmall.plain(),
    )
}

/** Metro has no rounded corners: every dialog, menu, sheet and field is a plain rectangle. */
val SquareShapes = androidx.compose.material3.Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(0), small = androidx.compose.foundation.shape.RoundedCornerShape(0),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(0), large = androidx.compose.foundation.shape.RoundedCornerShape(0),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(0),
)

/** Metro type: Selawik throughout, no tracking. */
val Typography = typographyFor(Selawik)

/** The same scale in the device's own typeface, for anyone who prefers it or needs its coverage. */
val SystemTypography = typographyFor(FontFamily.Default)

fun gridTypography(systemFont: Boolean) = if (systemFont) SystemTypography else Typography
