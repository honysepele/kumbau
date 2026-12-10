package net.hybridyaksa.kumbau.ui

import net.hybridyaksa.kumbau.R

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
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

/** iOS-style frosted glass: vertical white sheen + gradient hairline that is brighter at the top edge. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    corner: Int = 24,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(corner.dp)
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (strong) 0.20f else 0.13f),
                        Color.White.copy(alpha = if (strong) 0.09f else 0.05f),
                    )
                ),
                shape
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.06f))),
                shape
            )
    ) {
        content()
    }
}

/** Rounded-square glass tile holding a tinted line icon (SF Symbols look). */
@Composable
fun GlassIconTile(
    iconRes: Int,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    iconSize: Dp = 18.dp,
) {
    val shape = RoundedCornerShape(size * 0.3f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.10f))), shape)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.05f))), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Tappable glass icon button. */
@Composable
fun GlassIconButton(
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = KumbauColor.Jade,
    enabled: Boolean = true,
    size: Dp = 36.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    GlassIconTile(
        iconRes = iconRes,
        tint = if (enabled) tint else KumbauColor.Off,
        modifier = modifier.clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        size = size,
        iconSize = size * 0.5f,
    )
}

/** Title row for full-screen sub pages: optional back button, title, optional trailing actions. */
@Composable
fun GlassTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            GlassIconButton(R.drawable.ic_back, onBack, tint = KumbauColor.TextPrimary)
            Spacer(Modifier.width(12.dp))
        }
        Text(title, color = KumbauColor.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, modifier = Modifier.weight(1f))
        trailing()
    }
}
