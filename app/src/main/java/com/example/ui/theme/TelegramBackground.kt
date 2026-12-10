package com.example.ui.theme

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallBackgroundId

val TelegramDoodleInkLight = Color(0xFF111B21)
val TelegramDoodleInkDark = Color(0xFFE9EDEF)

/**
 * Exact 1-to-1 Compose rendering of `.chat-doodle-bg` in `src/index.css`:
 * Base canvas (theme-aware) + dual ambient radial gradients (primary / primaryGlow)
 * + repeating 420dp Telegram pattern.svg doodle mask.
 */
@Composable
fun TelegramDoodleBackdrop(
    modifier: Modifier = Modifier,
    canvasColor: Color? = null,
    isDark: Boolean? = null,
    content: @Composable () -> Unit = {}
) {
    val airColors = LocalAirHubColors.current
    val effectiveDark = isDark ?: airColors.isDark
    val effectiveCanvas = canvasColor ?: airColors.chatCanvas

    val patternBitmap = ImageBitmap.imageResource(id = R.drawable.telegram_doodle_pattern)
    val density = LocalDensity.current
    val tileWidthPx = remember(density) { with(density) { 420.dp.toPx() } }

    val shaderBrush = remember(patternBitmap, tileWidthPx) {
        val androidBitmap = patternBitmap.asAndroidBitmap()
        val scale = tileWidthPx / androidBitmap.width.toFloat().coerceAtLeast(1f)
        val matrix = Matrix().apply { setScale(scale, scale) }
        val bitmapShader = BitmapShader(androidBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        bitmapShader.setLocalMatrix(matrix)
        ShaderBrush(bitmapShader)
    }

    val primaryGlow = airColors.primary.copy(alpha = if (effectiveDark) 0.16f else 0.12f)
    val secondaryGlow = if (effectiveDark) Color(0xFF0EA5E9).copy(alpha = 0.08f) else airColors.primaryGlow.copy(alpha = 0.10f)
    val doodleColor = if (effectiveDark) TelegramDoodleInkDark else TelegramDoodleInkLight
    val doodleAlpha = if (effectiveDark) 0.052f else 0.068f

    Box(
        modifier = modifier
            .background(effectiveCanvas)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                        radius = size.maxDimension * 0.62f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.84f),
                        radius = size.maxDimension * 0.56f
                    )
                )
                drawRect(
                    brush = shaderBrush,
                    alpha = doodleAlpha,
                    colorFilter = ColorFilter.tint(doodleColor)
                )
            }
    ) {
        content()
    }
}

/**
 * Exact 1-to-1 Compose rendering of `.airhub-call-stage[data-call-bg="..."]` from `src/index.css`.
 */
@Composable
fun CallStageBackdrop(
    bgId: CallBackgroundId,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val airColors = LocalAirHubColors.current
    val patternBitmap = ImageBitmap.imageResource(id = R.drawable.telegram_doodle_pattern)
    val density = LocalDensity.current
    val tileWidthPx = remember(density) { with(density) { 420.dp.toPx() } }
    val gridStepPx = remember(density) { with(density) { 36.dp.toPx() } }

    val shaderBrush = remember(patternBitmap, tileWidthPx) {
        val androidBitmap = patternBitmap.asAndroidBitmap()
        val scale = tileWidthPx / androidBitmap.width.toFloat().coerceAtLeast(1f)
        val matrix = Matrix().apply { setScale(scale, scale) }
        val bitmapShader = BitmapShader(androidBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        bitmapShader.setLocalMatrix(matrix)
        ShaderBrush(bitmapShader)
    }

    val baseBrush = remember(bgId) { AirHubThemes.callBackgroundBrush(bgId) }

    Box(
        modifier = modifier
            .background(Color(0xFF070B12))
            .background(baseBrush)
            .drawBehind {
                when (bgId) {
                    CallBackgroundId.TELEGRAM_PATTERN -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(airColors.primary.copy(alpha = 0.26f), Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.16f),
                                radius = size.maxDimension * 0.65f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.82f, size.height * 0.84f),
                                radius = size.maxDimension * 0.56f
                            )
                        )
                        drawRect(
                            brush = shaderBrush,
                            alpha = 0.055f,
                            colorFilter = ColorFilter.tint(Color.White)
                        )
                    }

                    CallBackgroundId.SPATIAL -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(airColors.primary.copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width * 0.50f, size.height * 0.18f),
                                radius = size.maxDimension * 0.62f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF06B6D4).copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.80f, size.height * 0.85f),
                                radius = size.maxDimension * 0.55f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF10B981).copy(alpha = 0.12f), Color.Transparent),
                                center = Offset(size.width * 0.15f, size.height * 0.80f),
                                radius = size.maxDimension * 0.45f
                            )
                        )
                    }

                    CallBackgroundId.AURORA_MESH -> {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF2563EB).copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(size.width * 0.20f, size.height * 0.20f),
                                radius = size.maxDimension * 0.60f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF14B8A6).copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(size.width * 0.82f, size.height * 0.24f),
                                radius = size.maxDimension * 0.55f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF8B5CF6).copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(size.width * 0.50f, size.height * 0.90f),
                                radius = size.maxDimension * 0.65f
                            )
                        )
                    }

                    CallBackgroundId.OBSIDIAN_GRID -> {
                        val gridColor = Color.White.copy(alpha = 0.04f)
                        var x = 0f
                        while (x < size.width) {
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                            x += gridStepPx
                        }
                        var y = 0f
                        while (y < size.height) {
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += gridStepPx
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(airColors.primary.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.50f, size.height * 0.18f),
                                radius = size.maxDimension * 0.60f
                            )
                        )
                    }
                }
            }
    ) {
        content()
    }
}

@Composable
fun TelegramCallStageBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) = CallStageBackdrop(bgId = CallBackgroundId.TELEGRAM_PATTERN, modifier = modifier, content = content)

/**
 * Cleanly proportioned zoomed-out AirHub emblem preserving optical breathing room.
 */
@Composable
fun AirHubZoomedBrandEmblem(
    containerSize: Dp = 80.dp,
    iconSize: Dp = 52.dp,
    cornerRadius: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = airColors.card.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = modifier
            .size(containerSize)
            .border(
                width = 1.dp,
                color = airColors.border,
                shape = RoundedCornerShape(cornerRadius)
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_airhub_logo),
                contentDescription = "AirHub Emblem",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape(iconSize * 0.226f))
            )
        }
    }
}
