package net.hybridyaksa.kumbau.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object KumbauColor {
    val Void = Color(0xFF0A0B0E)
    val Surface = Color(0xFF121317)
    val GlassFill = Color(0x1AFFFFFF)
    val GlassFillStrong = Color(0x26FFFFFF)
    val GlassStroke = Color(0x33FFFFFF)
    val GlassStrokeSoft = Color(0x14FFFFFF)
    val Jade = Color(0xFF4ADEC0)
    val JadeDim = Color(0xFF2C8C7A)
    val Violet = Color(0xFF7C8CFF)
    val Off = Color(0xFF5A5F6B)
    val Danger = Color(0xFFE85C5C)
    val Warn = Color(0xFFE0A94D)
    val TextPrimary = Color(0xFFF2F3F5)
    val TextSecondary = Color(0xFF9BA0AC)
    val TextTertiary = Color(0xFF5F6472)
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
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = 0.1.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.4.sp),
)

@Composable
fun KumbauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KumbauScheme,
        typography = KumbauTypography,
        content = content
    )
}
