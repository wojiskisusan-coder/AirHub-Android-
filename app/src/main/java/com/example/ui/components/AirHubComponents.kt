package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BadgeTier
import com.example.data.VrtDotTone
import com.example.data.VrtPrefs
import com.example.data.VrtStatusItem
import com.example.ui.theme.AirHubAmber
import com.example.ui.theme.LocalAirHubColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Direct 1-to-1 rendering of `AirHubLogo.tsx` (rounded-square emerald-teal-cyan vector without nested double borders).
 */
@Composable
fun AirHubLogoMark(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val radius = size * 0.226f // 116 / 512 exact SVG corner proportion
    Image(
        painter = painterResource(id = R.drawable.ic_airhub_logo),
        contentDescription = "AirHub Logo",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .shadow(elevation = 4.dp, shape = RoundedCornerShape(radius), clip = false)
            .clip(RoundedCornerShape(radius))
    )
}

/**
 * Exact 4-color Google "G" mark drawn with vector geometry matching `AuthScreen.tsx`.
 */
@Composable
fun GoogleGIcon(
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        // Blue arm & right arc
        drawPath(
            path = Path().apply {
                moveTo(23.49f * s, 12.27f * s)
                lineTo(23.30f * s, 10.0f * s)
                lineTo(12f * s, 10.0f * s)
                lineTo(12f * s, 14.51f * s)
                lineTo(18.47f * s, 14.51f * s)
                cubicTo(18.18f * s, 15.99f * s, 17.33f * s, 17.24f * s, 16.07f * s, 18.09f * s)
                lineTo(16.07f * s, 21.09f * s)
                lineTo(19.93f * s, 21.09f * s)
                cubicTo(22.19f * s, 19.0f * s, 23.49f * s, 15.92f * s, 23.49f * s, 12.27f * s)
                close()
            },
            color = Color(0xFF4285F4)
        )
        // Green bottom arc
        drawPath(
            path = Path().apply {
                moveTo(12f * s, 24f * s)
                cubicTo(15.24f * s, 24f * s, 17.95f * s, 22.92f * s, 19.93f * s, 21.09f * s)
                lineTo(16.07f * s, 18.09f * s)
                cubicTo(14.99f * s, 18.81f * s, 13.62f * s, 19.25f * s, 12f * s, 19.25f * s)
                cubicTo(8.87f * s, 19.25f * s, 6.22f * s, 17.14f * s, 5.27f * s, 14.29f * s)
                lineTo(1.29f * s, 14.29f * s)
                lineTo(1.29f * s, 17.38f * s)
                cubicTo(3.26f * s, 21.3f * s, 7.31f * s, 24f * s, 12f * s, 24f * s)
                close()
            },
            color = Color(0xFF34A853)
        )
        // Yellow left arc
        drawPath(
            path = Path().apply {
                moveTo(5.27f * s, 14.29f * s)
                cubicTo(5.02f * s, 13.57f * s, 4.89f * s, 12.80f * s, 4.89f * s, 12f * s)
                cubicTo(4.89f * s, 11.20f * s, 5.03f * s, 10.43f * s, 5.27f * s, 9.71f * s)
                lineTo(5.27f * s, 6.62f * s)
                lineTo(1.29f * s, 6.62f * s)
                cubicTo(0.47f * s, 8.24f * s, 0f, 10.06f * s, 0f, 12f * s)
                cubicTo(0f, 13.94f * s, 0.47f * s, 15.76f * s, 1.29f * s, 17.38f * s)
                lineTo(5.27f * s, 14.29f * s)
                close()
            },
            color = Color(0xFFFBBC05)
        )
        // Red top arc
        drawPath(
            path = Path().apply {
                moveTo(12f * s, 4.75f * s)
                cubicTo(13.77f * s, 4.75f * s, 15.35f * s, 5.36f * s, 16.60f * s, 6.55f * s)
                lineTo(20.02f * s, 3.13f * s)
                cubicTo(17.95f * s, 1.19f * s, 15.24f * s, 0f, 12f * s, 0f)
                cubicTo(7.31f * s, 0f, 3.26f * s, 2.7f * s, 1.29f * s, 6.62f * s)
                lineTo(5.27f * s, 9.71f * s)
                cubicTo(6.22f * s, 6.86f * s, 8.87f * s, 4.75f * s, 12f * s, 4.75f * s)
                close()
            },
            color = Color(0xFFEA4335)
        )
    }
}

/**
 * Crisp white AirHub rounded card with 1dp hairline `--border` matching web Tailwind `.rounded-2xl.bg-card.border.border-border`.
 */
@Composable
fun AirHubCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val airColors = LocalAirHubColors.current
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor ?: airColors.card,
        border = BorderStroke(1.dp, airColors.border),
        shadowElevation = 0.dp,
        modifier = modifier.let {
            if (onClick != null) it.clip(RoundedCornerShape(cornerRadius)).clickable(onClick = onClick) else it
        }
    ) {
        Column(content = content)
    }
}

/**
 * Exact `.airhub-composer-pill` rounded-full search input used in `ChatList.tsx` & dialogs.
 */
@Composable
fun AirHubSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTagName: String? = null
) {
    val airColors = LocalAirHubColors.current
    Surface(
        shape = CircleShape,
        color = airColors.input,
        border = BorderStroke(1.dp, airColors.border.copy(alpha = 0.85f)),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, end = 6.dp)
        ) {
            Icon(
                imageVector = LucideIcons.Search,
                contentDescription = null,
                tint = airColors.mutedForeground,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.weight(1f)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = airColors.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(
                        color = airColors.foreground,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(airColors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (testTagName != null) it.testTag(testTagName) else it }
                )
            }
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.Close,
                        contentDescription = "Clear search",
                        tint = airColors.mutedForeground,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * Exact AirHub filter pill button (`bg-accent text-accent-foreground border-primary/25` when selected).
 */
@Composable
fun AirHubFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val airColors = LocalAirHubColors.current
    Surface(
        shape = CircleShape,
        color = if (selected) airColors.accent else airColors.secondary.copy(alpha = 0.72f),
        border = if (selected) BorderStroke(1.dp, airColors.primary.copy(alpha = 0.30f)) else null,
        modifier = modifier
            .height(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) airColors.accentForeground else airColors.mutedForeground,
                maxLines = 1
            )
        }
    }
}

/**
 * Exact 12-point scalloped starburst seal from `VerifiedBadge.tsx` (`gold` / `silver` / `blue`)
 * with interactive perks sheet/dialog on tap.
 */
@Composable
fun VerifiedBadge(
    tier: BadgeTier,
    size: Dp = 18.dp,
    customPerks: List<String> = emptyList(),
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (tier == BadgeTier.NONE) return
    val airColors = LocalAirHubColors.current
    var showPerks by remember { mutableStateOf(false) }

    val (topCol, midCol, botCol, strokeCol) = when (tier) {
        BadgeTier.GOLD -> listOf(Color(0xFFFCD34D), Color(0xFFEAB308), Color(0xFFB45309), Color(0xFF92400E))
        BadgeTier.SILVER -> listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFF334155))
        BadgeTier.BLUE -> listOf(Color(0xFF38BDF8), Color(0xFF1D9BF0), Color(0xFF0284C7), Color(0xFF0369A1))
        BadgeTier.NONE -> return
    }

    val pulseTransition = rememberInfiniteTransition(label = "badge_glow")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.36f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow_alpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .let { if (interactive) it.clickable { showPerks = true } else it }
            .testTag("verified_badge_${tier.wireValue}")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = this.size.minDimension / 24f
            val cx = 12f * s
            val cy = 12f * s
            val outerR = 11.1f * s
            val innerR = 8.8f * s
            val points = 12
            val path = Path()
            for (i in 0 until points * 2) {
                val angle = (i * PI / points) - (PI / 2.0)
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + (cos(angle) * r).toFloat()
                val y = cy + (sin(angle) * r).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawCircle(
                color = midCol.copy(alpha = glowAlpha),
                radius = outerR * 1.12f,
                center = Offset(cx, cy)
            )
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(topCol, midCol, botCol),
                    start = Offset(2f * s, 2f * s),
                    end = Offset(22f * s, 22f * s)
                )
            )
            drawPath(
                path = path,
                color = strokeCol.copy(alpha = 0.24f),
                style = Stroke(width = 0.6f * s, join = StrokeJoin.Round)
            )
            val checkPath = Path().apply {
                moveTo(7.85f * s, 12.25f * s)
                lineTo(10.65f * s, 15.05f * s)
                lineTo(16.55f * s, 9.15f * s)
            }
            translate(0f, 0.55f * s) {
                drawPath(
                    path = checkPath,
                    color = Color.Black.copy(alpha = 0.16f),
                    style = Stroke(width = 2.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            drawPath(
                path = checkPath,
                color = Color.White,
                style = Stroke(width = 2.35f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    if (showPerks) {
        val perks = customPerks.ifEmpty { tier.defaultPerks }
        AlertDialog(
            onDismissRequest = { showPerks = false },
            containerColor = airColors.popover,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VerifiedBadge(tier = tier, size = 24.dp, interactive = false)
                    Column {
                        Text(tier.label, style = MaterialTheme.typography.titleMedium, color = airColors.foreground)
                        Text(tier.tagline, style = MaterialTheme.typography.labelSmall, color = airColors.mutedForeground)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = airColors.border)
                    perks.forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = midCol,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(perk, style = MaterialTheme.typography.bodyMedium, color = airColors.foreground)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPerks = false }) {
                    Text("Close", color = airColors.primary)
                }
            }
        )
    }
}

@Composable
fun OfflineIndicator(
    isOffline: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isOffline) return
    Surface(
        color = Color(0xFFD97706),
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 4.dp,
        modifier = modifier.testTag("offline_indicator")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = "Offline",
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Offline · Cached",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
        }
    }
}

private val VrtEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Exact Compose implementation of `VerticalReelTransition.tsx`:
 * - Clipped viewport (18.dp default height)
 * - Moves unified [dot + label + badge] row as ONE unit (never letter-by-letter)
 * - 550ms default (clamped 450..650ms) with CubicBezier(0.22, 1, 0.36, 1) easing
 */
@Composable
fun VerticalReelTransition(
    items: List<VrtStatusItem>,
    prefs: VrtPrefs = VrtPrefs(),
    itemHeight: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val signature = remember(items) { items.joinToString("|") { it.id } }
    val duration = prefs.clampedDurationMs
    val interval = prefs.clampedIntervalMs.coerceAtLeast(duration + 400)

    var trackIndex by remember(signature) { mutableIntStateOf(0) }
    var animateTrack by remember(signature) { mutableStateOf(true) }

    LaunchedEffect(signature, prefs.enabled, duration, interval) {
        if (!prefs.enabled || items.size <= 1) {
            trackIndex = 0
            animateTrack = false
            return@LaunchedEffect
        }
        trackIndex = 0
        animateTrack = true
        while (true) {
            delay(interval.toLong())
            animateTrack = true
            val next = trackIndex + 1
            trackIndex = next
            if (next >= items.size) {
                delay((duration + 25).toLong())
                animateTrack = false
                trackIndex = 0
            }
        }
    }

    if (!prefs.enabled || items.size == 1) {
        val active = items.first()
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = modifier
                .fillMaxWidth()
                .height(itemHeight)
                .clipToBounds()
        ) {
            VrtRowContent(item = active, height = itemHeight)
        }
        return
    }

    val trackItems = remember(items) { items + items.first().copy(id = "${items.first().id}__clone") }
    val targetOffset = -(itemHeight * trackIndex)
    val animatedOffset by animateDpAsState(
        targetValue = targetOffset,
        animationSpec = if (animateTrack) tween(durationMillis = duration, easing = VrtEasing) else tween(0),
        label = "vrt_offset"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(itemHeight)
            .clipToBounds()
    ) {
        Column(
            modifier = Modifier.offset(y = animatedOffset)
        ) {
            trackItems.forEachIndexed { idx, item ->
                val isCurrent = idx == trackIndex
                val rowAlpha by animateFloatAsState(
                    targetValue = if (!prefs.opacityFade || isCurrent) 1f else 0.65f,
                    animationSpec = if (animateTrack) tween(durationMillis = duration, easing = VrtEasing) else tween(0),
                    label = "vrt_alpha"
                )
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .alpha(rowAlpha)
                ) {
                    VrtRowContent(item = item, height = itemHeight)
                }
            }
        }
    }
}

@Composable
private fun VrtRowContent(item: VrtStatusItem, height: Dp) {
    val airColors = LocalAirHubColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (item.dotTone != null) {
            val dotColor = when (item.dotTone) {
                VrtDotTone.GREEN -> Color(0xFF10B981)
                VrtDotTone.RED -> Color(0xFFF43F5E)
                VrtDotTone.AMBER -> AirHubAmber
                VrtDotTone.SLATE -> airColors.mutedForeground.copy(alpha = 0.65f)
                VrtDotTone.PRIMARY -> airColors.primary
            }
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        val textColor = when (item.dotTone) {
            VrtDotTone.GREEN -> Color(0xFF10B981)
            VrtDotTone.AMBER -> AirHubAmber
            else -> airColors.mutedForeground
        }
        Text(
            text = item.text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontWeight = if (item.dotTone == VrtDotTone.GREEN) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (item.showShieldBadge) {
            Icon(
                imageVector = LucideIcons.Lock,
                contentDescription = "End-to-end encrypted",
                tint = airColors.primary,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}
