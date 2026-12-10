package com.example.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.data.AirHubThemeId
import com.example.data.BadgeTier
import com.example.data.CallBackgroundId

data class AirHubChatThemePalette(
    val id: AirHubThemeId,
    val label: String,
    val isLightSurface: Boolean,
    val swatchStart: Color,
    val swatchEnd: Color,
    val primaryAccent: Color,
    val chatCanvasLight: Color,
    val chatCanvasDark: Color,
    val outgoingBubbleLight: Color,
    val outgoingBubbleFgLight: Color,
    val outgoingBubbleDark: Color,
    val outgoingBubbleFgDark: Color,
    val incomingBubbleLight: Color,
    val incomingBubbleFgLight: Color,
    val incomingBubbleDark: Color,
    val incomingBubbleFgDark: Color,
    val radialTop: Color,
    val radialBottom: Color
) {
    fun canvasColor(dark: Boolean): Color = if (id == AirHubThemeId.MIDNIGHT) {
        chatCanvasDark
    } else if (dark) chatCanvasDark else chatCanvasLight

    fun outgoingBubble(dark: Boolean): Pair<Color, Color> = when {
        id == AirHubThemeId.MIDNIGHT -> outgoingBubbleDark to outgoingBubbleFgDark
        dark -> outgoingBubbleDark to outgoingBubbleFgDark
        else -> outgoingBubbleLight to outgoingBubbleFgLight
    }

    fun incomingBubble(dark: Boolean): Pair<Color, Color> = when {
        id == AirHubThemeId.MIDNIGHT -> incomingBubbleDark to incomingBubbleFgDark
        dark -> incomingBubbleDark to incomingBubbleFgDark
        else -> incomingBubbleLight to incomingBubbleFgLight
    }
}

/**
 * Exact 1-to-1 wallpaper & bubble palettes from src/index.css ([data-chat-theme=...]) & src/lib/chatThemes.ts.
 */
object AirHubThemes {
    val palettes: List<AirHubChatThemePalette> = listOf(
        AirHubChatThemePalette(
            id = AirHubThemeId.DEFAULT,
            label = "Default",
            isLightSurface = true,
            swatchStart = Color(0xFFDFE8E3),
            swatchEnd = Color(0xFFCBD9D2),
            primaryAccent = Color(0xFF1DAB61),
            chatCanvasLight = Color(0xFFEFEAE2),
            chatCanvasDark = Color(0xFF0B141A),
            outgoingBubbleLight = Color(0xFFD9FDD3),
            outgoingBubbleFgLight = Color(0xFF111B21),
            outgoingBubbleDark = Color(0xFF005C4B),
            outgoingBubbleFgDark = Color(0xFFE9EDEF),
            incomingBubbleLight = Color(0xFFFFFFFF),
            incomingBubbleFgLight = Color(0xFF111B21),
            incomingBubbleDark = Color(0xFF202C33),
            incomingBubbleFgDark = Color(0xFFE9EDEF),
            radialTop = Color(0xFF1DAB61),
            radialBottom = Color(0xFF25D366)
        ),
        AirHubChatThemePalette(
            id = AirHubThemeId.EMERALD,
            label = "Emerald",
            isLightSurface = true,
            swatchStart = Color(0xFFD8F5E6),
            swatchEnd = Color(0xFFA6DFC5),
            primaryAccent = Color(0xFF1DAB61),
            chatCanvasLight = Color(0xFFE5F5EB),
            chatCanvasDark = Color(0xFF081C17),
            outgoingBubbleLight = Color(0xFFD9FDD3),
            outgoingBubbleFgLight = Color(0xFF111B21),
            outgoingBubbleDark = Color(0xFF005C4B),
            outgoingBubbleFgDark = Color(0xFFE9EDEF),
            incomingBubbleLight = Color(0xFFFFFFFF),
            incomingBubbleFgLight = Color(0xFF111B21),
            incomingBubbleDark = Color(0xFF202C33),
            incomingBubbleFgDark = Color(0xFFE9EDEF),
            radialTop = Color(0xFF10B981),
            radialBottom = Color(0xFF0D9488)
        ),
        AirHubChatThemePalette(
            id = AirHubThemeId.OCEAN,
            label = "Ocean",
            isLightSurface = true,
            swatchStart = Color(0xFFD6E7FB),
            swatchEnd = Color(0xFF9FC2EF),
            primaryAccent = Color(0xFF0284C7),
            chatCanvasLight = Color(0xFFE8F1FB),
            chatCanvasDark = Color(0xFF091522),
            outgoingBubbleLight = Color(0xFFDBEAFE),
            outgoingBubbleFgLight = Color(0xFF0F172A),
            outgoingBubbleDark = Color(0xFF0B4A6F),
            outgoingBubbleFgDark = Color(0xFFE9EDEF),
            incomingBubbleLight = Color(0xFFFFFFFF),
            incomingBubbleFgLight = Color(0xFF0F172A),
            incomingBubbleDark = Color(0xFF1E293B),
            incomingBubbleFgDark = Color(0xFFE9EDEF),
            radialTop = Color(0xFF0284C7),
            radialBottom = Color(0xFF38BDF8)
        ),
        AirHubChatThemePalette(
            id = AirHubThemeId.SUNSET,
            label = "Sunset",
            isLightSurface = true,
            swatchStart = Color(0xFFFDE4CC),
            swatchEnd = Color(0xFFF3B99F),
            primaryAccent = Color(0xFFD97706),
            chatCanvasLight = Color(0xFFF9EFE5),
            chatCanvasDark = Color(0xFF17110E),
            outgoingBubbleLight = Color(0xFFFFEDD5),
            outgoingBubbleFgLight = Color(0xFF1C1917),
            outgoingBubbleDark = Color(0xFF7C2D12),
            outgoingBubbleFgDark = Color(0xFFFFF7ED),
            incomingBubbleLight = Color(0xFFFFFFFF),
            incomingBubbleFgLight = Color(0xFF1C1917),
            incomingBubbleDark = Color(0xFF292524),
            incomingBubbleFgDark = Color(0xFFF5F5F4),
            radialTop = Color(0xFFF59E0B),
            radialBottom = Color(0xFFF97316)
        ),
        AirHubChatThemePalette(
            id = AirHubThemeId.MIDNIGHT,
            label = "Midnight",
            isLightSurface = false,
            swatchStart = Color(0xFF181F38),
            swatchEnd = Color(0xFF312659),
            primaryAccent = Color(0xFF6366F1),
            chatCanvasLight = Color(0xFF0F172A),
            chatCanvasDark = Color(0xFF0F172A),
            outgoingBubbleLight = Color(0xFF312E81),
            outgoingBubbleFgLight = Color(0xFFF8FAFC),
            outgoingBubbleDark = Color(0xFF312E81),
            outgoingBubbleFgDark = Color(0xFFF8FAFC),
            incomingBubbleLight = Color(0xFF1E293B),
            incomingBubbleFgLight = Color(0xFFF8FAFC),
            incomingBubbleDark = Color(0xFF1E293B),
            incomingBubbleFgDark = Color(0xFFF8FAFC),
            radialTop = Color(0xFF6366F1),
            radialBottom = Color(0xFFA855F7)
        ),
        AirHubChatThemePalette(
            id = AirHubThemeId.ROSE,
            label = "Rose",
            isLightSurface = true,
            swatchStart = Color(0xFFFDE0E6),
            swatchEnd = Color(0xFFEFBAC8),
            primaryAccent = Color(0xFFE11D48),
            chatCanvasLight = Color(0xFFFBF0F2),
            chatCanvasDark = Color(0xFF160C11),
            outgoingBubbleLight = Color(0xFFFFE4E6),
            outgoingBubbleFgLight = Color(0xFF1F2937),
            outgoingBubbleDark = Color(0xFF881337),
            outgoingBubbleFgDark = Color(0xFFFFF1F2),
            incomingBubbleLight = Color(0xFFFFFFFF),
            incomingBubbleFgLight = Color(0xFF1F2937),
            incomingBubbleDark = Color(0xFF271A22),
            incomingBubbleFgDark = Color(0xFFF9FAFB),
            radialTop = Color(0xFFE11D48),
            radialBottom = Color(0xFFEC4899)
        )
    )

    fun paletteFor(idOrWire: String?): AirHubChatThemePalette {
        val target = AirHubThemeId.fromAny(idOrWire)
        return palettes.firstOrNull { it.id == target } ?: palettes.first()
    }

    fun badgePrimaryOverride(tier: BadgeTier, fallback: Color): Color = when (tier) {
        BadgeTier.GOLD -> Color(0xFFEAB308)
        BadgeTier.SILVER -> Color(0xFF64748B)
        BadgeTier.BLUE -> Color(0xFF1D9BF0)
        BadgeTier.NONE -> fallback
    }

    fun callBackgroundBrush(bgId: CallBackgroundId): Brush = when (bgId) {
        CallBackgroundId.SPATIAL -> Brush.radialGradient(
            colors = listOf(Color(0xFF0F766E), Color(0xFF070B12))
        )
        CallBackgroundId.TELEGRAM_PATTERN -> Brush.linearGradient(
            colors = listOf(Color(0xFF061318), Color(0xFF091322), Color(0xFF0D111D)),
            start = Offset.Zero,
            end = Offset(1000f, 1800f)
        )
        CallBackgroundId.AURORA_MESH -> Brush.linearGradient(
            colors = listOf(Color(0xFF050814), Color(0xFF0D3B66), Color(0xFF091326)),
            start = Offset.Zero,
            end = Offset(1000f, 1800f)
        )
        CallBackgroundId.OBSIDIAN_GRID -> Brush.linearGradient(
            colors = listOf(Color(0xFF080B12), Color(0xFF0F172A)),
            start = Offset.Zero,
            end = Offset(1000f, 1800f)
        )
    }
}

fun parseHexColorOrDefault(hex: String?, default: Color = AirHubLogoEmerald): Color {
    if (hex.isNullOrBlank()) return default
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> default
        }
    }.getOrDefault(default)
}
