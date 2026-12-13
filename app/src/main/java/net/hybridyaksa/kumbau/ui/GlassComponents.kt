package net.hybridyaksa.kumbau.ui

import net.hybridyaksa.kumbau.R

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * When true, the host draws ONE backdrop for the whole window (see MainActivity), so the
 * per-screen VoidBackdrop() calls draw nothing. This keeps the tab bar area and the screens on
 * the same background instead of showing a flat black strip under the bar.
 */
val LocalSharedBackdrop = compositionLocalOf { false }

/**
 * Midnight canvas with iOS-wallpaper style color blooms behind the glass: jade, violet,
 * azure and a faint rose. Static (no per-frame animation) so it costs nothing at runtime.
 */
@Composable
fun VoidBackdrop(modifier: Modifier = Modifier, root: Boolean = false) {
    if (!root && LocalSharedBackdrop.current) return
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0B1020), KumbauColor.Void, Color(0xFF080612)))
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            fun bloom(color: Color, alpha: Float, cx: Float, cy: Float, r: Float) {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                        center = Offset(size.width * cx, size.height * cy),
                        radius = size.width * r,
                    )
                )
            }
            bloom(KumbauColor.Jade, 0.30f, 0.10f, 0.06f, 0.95f)
            bloom(KumbauColor.Violet, 0.26f, 0.95f, 0.42f, 0.85f)
            bloom(Color(0xFF3D8BFF), 0.22f, 0.05f, 0.78f, 0.85f)
            bloom(Color(0xFFFF6FB5), 0.10f, 0.85f, 0.04f, 0.55f)
        }
    }
}

/**
 * iOS-style liquid glass: frosted white body, a specular sheen across the top and a hairline rim
 * that catches light on the upper-left edge. No drop shadow: a shadow under a translucent surface
 * shows through as a dark box, which is what made the tab bar look dirty.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    corner: Int = 24,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape((corner * 1.15f).dp)
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (strong) 0.24f else 0.17f),
                        Color.White.copy(alpha = if (strong) 0.10f else 0.07f),
                    )
                ),
                shape
            )
            .background(
                Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.16f),
                    0.35f to Color.Transparent,
                ),
                shape
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.60f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.26f),
                    )
                ),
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
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.38f), tint.copy(alpha = 0.12f))), shape)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.06f))), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Tappable glass icon button with an iOS-like springy press. */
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
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "glassPress",
    )
    GlassIconTile(
        iconRes = iconRes,
        tint = if (enabled) tint else KumbauColor.Off,
        modifier = modifier
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        size = size,
        iconSize = size * 0.5f,
    )
}

/** Title row for full-screen sub pages: optional back button, large title, optional trailing actions. */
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
        Text(
            title,
            color = KumbauColor.TextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            letterSpacing = (-0.3).sp,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}
