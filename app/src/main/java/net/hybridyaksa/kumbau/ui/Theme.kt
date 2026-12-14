package net.hybridyaksa.kumbau.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** iOS-style "liquid glass" palette: deep midnight base, vivid system accents, bright translucent whites. */
object KumbauColor {
    val Void = Color(0xFF06070C)
    val Surface = Color(0xFF16181F)
    val GlassFill = Color(0x29FFFFFF)
    val GlassFillStrong = Color(0x3DFFFFFF)
    val GlassStroke = Color(0x59FFFFFF)
    val GlassStrokeSoft = Color(0x24FFFFFF)
    val Jade = Color(0xFF5EEAD4)
    val JadeDim = Color(0xFF2FA595)
    val Violet = Color(0xFF9B8CFF)
    val Off = Color(0xFF6B7080)
    val Danger = Color(0xFFFF6B6B)
    val Warn = Color(0xFFFFB84D)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB4B8C6)
    val TextTertiary = Color(0xFF7C8193)
}

private val KumbauScheme = darkColorScheme(
    background = KumbauColor.Void,
    surface = KumbauColor.Surface,
    primary = KumbauColor.Jade,
    secondary = KumbauColor.Violet,
    onBackground = KumbauColor.TextPrimary,
    onSurface = KumbauColor.TextPrimary,
)

private val KumbauTypography = Typography(
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = (-0.2).sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.2.sp),
)

@Composable
fun KumbauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KumbauScheme,
        typography = KumbauTypography,
        content = content
    )
}
