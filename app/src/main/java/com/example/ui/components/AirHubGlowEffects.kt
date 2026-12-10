package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAirHubColors

/**
 * Animated gradient outline glow effect for cards, panels, and input boxes.
 */
@Composable
fun Modifier.gradientGlowBorder(
    shape: Shape = RoundedCornerShape(22.dp),
    width: Dp = 1.5.dp,
    primaryColor: Color = LocalAirHubColors.current.primary,
    glowColor: Color = Color(0xFF38BDF8)
): Modifier {
    val transition = rememberInfiniteTransition(label = "glow_border")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    val rad = Math.toRadians(angle.toDouble())
    val x1 = (100f * kotlin.math.cos(rad)).toFloat()
    val y1 = (100f * kotlin.math.sin(rad)).toFloat()

    val brush = Brush.linearGradient(
        colors = listOf(primaryColor, glowColor, primaryColor.copy(alpha = 0.3f), glowColor),
        start = Offset(x1, y1),
        end = Offset(x1 + 400f, y1 + 400f)
    )

    return this.border(width, brush, shape)
}

/**
 * Official Telegram Android inspired Liquid Glass frosted container with specular highlight and translucent reflection.
 */
@Composable
fun TelegramLiquidGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    isDark: Boolean = true,
    content: @Composable () -> Unit
) {
    val airColors = LocalAirHubColors.current
    val surfaceColor = if (isDark) {
        Color(0xFF0F172A).copy(alpha = 0.72f)
    } else {
        Color(0xFFFFFFFF).copy(alpha = 0.82f)
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceColor)
            .gradientGlowBorder(shape = shape, width = 1.2.dp, primaryColor = airColors.primary, glowColor = Color(0xFF38BDF8))
    ) {
        // Specular radial highlight beam at top
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = if (isDark) 0.14f else 0.35f), Color.Transparent),
                        center = Offset(200f, 0f),
                        radius = 600f
                    )
                )
        )
        content()
    }
}
