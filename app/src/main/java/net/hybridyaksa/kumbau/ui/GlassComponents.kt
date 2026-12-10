package net.hybridyaksa.kumbau.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.dp

/** Deep-void canvas with two soft jade/violet glows, matched to the launcher icon palette. */
@Composable
fun VoidBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(KumbauColor.Void)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val glowA = object : ShaderBrush() {
                override fun createShader(size: androidx.compose.ui.geometry.Size): Shader =
                    RadialGradientShader(
                        center = Offset(size.width * 0.18f, size.height * 0.08f),
                        radius = size.width * 0.9f,
                        colors = listOf(KumbauColor.Jade.copy(alpha = 0.16f), Color.Transparent),
                        tileMode = TileMode.Clamp
                    )
            }
            val glowB = object : ShaderBrush() {
                override fun createShader(size: androidx.compose.ui.geometry.Size): Shader =
                    RadialGradientShader(
                        center = Offset(size.width * 0.9f, size.height * 0.75f),
                        radius = size.width * 0.8f,
                        colors = listOf(KumbauColor.Violet.copy(alpha = 0.10f), Color.Transparent),
                        tileMode = TileMode.Clamp
                    )
            }
            drawRect(brush = glowA)
            drawRect(brush = glowB)
        }
    }
}

/** A frosted glass panel: translucent fill + hairline stroke, no drop shadow (keeps it flat/precise). */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    corner: Int = 24,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .background(
                color = if (strong) KumbauColor.GlassFillStrong else KumbauColor.GlassFill,
                shape = RoundedCornerShape(corner.dp)
            )
            .border(
                width = 1.dp,
                color = KumbauColor.GlassStroke,
                shape = RoundedCornerShape(corner.dp)
            )
    ) {
        content()
    }
}
