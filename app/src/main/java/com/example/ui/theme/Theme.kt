package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.BadgeTier

/**
 * Exact semantic CSS variable set from `src/index.css` so every AirHub composable
 * renders the identical surfaces, borders, pill fills, and access-tier overrides.
 */
@Immutable
data class AirHubSemanticColors(
    val isDark: Boolean,
    val background: Color,
    val foreground: Color,
    val card: Color,
    val popover: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryGlow: Color,
    val secondary: Color,
    val muted: Color,
    val mutedForeground: Color,
    val accent: Color,
    val accentForeground: Color,
    val destructive: Color,
    val border: Color,
    val input: Color,
    val railBg: Color,
    val chatCanvas: Color,
    val bubbleOut: Color,
    val bubbleOutForeground: Color,
    val bubbleIn: Color,
    val bubbleInForeground: Color,
    val readTick: Color
)

val LocalAirHubColors = staticCompositionLocalOf {
    buildAirHubSemanticColors(darkTheme = false, tier = BadgeTier.NONE)
}

val LocalAirHubThemePalette = staticCompositionLocalOf { AirHubThemes.palettes.first() }

fun buildAirHubSemanticColors(
    darkTheme: Boolean,
    tier: BadgeTier
): AirHubSemanticColors {
    val base = if (darkTheme) {
        AirHubSemanticColors(
            isDark = true,
            background = AirHubBgDark,
            foreground = AirHubForegroundDark,
            card = AirHubCardDark,
            popover = AirHubPopoverDark,
            primary = AirHubEmeraldDark,
            onPrimary = AirHubBgDark,
            primaryGlow = AirHubEmeraldGlow,
            secondary = AirHubSecondaryDark,
            muted = AirHubMutedDark,
            mutedForeground = AirHubMutedFgDark,
            accent = AirHubAccentDark,
            accentForeground = AirHubAccentFgDark,
            destructive = AirHubDestructiveDark,
            border = AirHubBorderDark,
            input = AirHubInputDark,
            railBg = AirHubRailBgDark,
            chatCanvas = AirHubChatCanvasDark,
            bubbleOut = AirHubBubbleOutDark,
            bubbleOutForeground = AirHubForegroundDark,
            bubbleIn = AirHubBubbleInDark,
            bubbleInForeground = AirHubForegroundDark,
            readTick = AirHubReadTick
        )
    } else {
        AirHubSemanticColors(
            isDark = false,
            background = AirHubBgLight,
            foreground = AirHubForegroundLight,
            card = AirHubCardLight,
            popover = AirHubPopoverLight,
            primary = AirHubEmeraldLight,
            onPrimary = Color.White,
            primaryGlow = AirHubEmeraldGlow,
            secondary = AirHubSecondaryLight,
            muted = AirHubMutedLight,
            mutedForeground = AirHubMutedFgLight,
            accent = AirHubAccentLight,
            accentForeground = AirHubAccentFgLight,
            destructive = AirHubDestructiveLight,
            border = AirHubBorderLight,
            input = AirHubInputLight,
            railBg = AirHubRailBgLight,
            chatCanvas = AirHubChatCanvasLight,
            bubbleOut = AirHubBubbleOutLight,
            bubbleOutForeground = AirHubForegroundLight,
            bubbleIn = AirHubBubbleInLight,
            bubbleInForeground = AirHubForegroundLight,
            readTick = AirHubReadTick
        )
    }

    // Apply [data-access-tier="blue|silver|gold"] exact overrides from src/index.css
    return when (tier) {
        BadgeTier.BLUE -> if (darkTheme) {
            base.copy(
                primary = Color(0xFF1D9BF0),
                onPrimary = Color.White,
                primaryGlow = Color(0xFF38BDF8),
                accent = Color(0xFF0C2D48),
                accentForeground = Color(0xFF38BDF8),
                bubbleOut = Color(0xFF0B4A6F),
                bubbleOutForeground = Color(0xFFE9EDEF)
            )
        } else {
            base.copy(
                primary = Color(0xFF1D9BF0),
                onPrimary = Color.White,
                primaryGlow = Color(0xFF38BDF8),
                accent = Color(0xFFE0F2FE),
                accentForeground = Color(0xFF0369A1),
                bubbleOut = Color(0xFFDBEAFE),
                bubbleOutForeground = Color(0xFF0F172A)
            )
        }

        BadgeTier.SILVER -> if (darkTheme) {
            base.copy(
                primary = Color(0xFF94A3B8),
                onPrimary = Color(0xFF0F172A),
                primaryGlow = Color(0xFFCBD5E1),
                accent = Color(0xFF1E293B),
                accentForeground = Color(0xFFE2E8F0),
                bubbleOut = Color(0xFF334155),
                bubbleOutForeground = Color(0xFFF8FAFC)
            )
        } else {
            base.copy(
                primary = Color(0xFF475569),
                onPrimary = Color.White,
                primaryGlow = Color(0xFF94A3B8),
                accent = Color(0xFFE2E8F0),
                accentForeground = Color(0xFF1E293B),
                bubbleOut = Color(0xFFE2E8F0),
                bubbleOutForeground = Color(0xFF0F172A)
            )
        }

        BadgeTier.GOLD -> if (darkTheme) {
            base.copy(
                primary = Color(0xFFEAB308),
                onPrimary = Color(0xFF1C1917),
                primaryGlow = Color(0xFFFACC15),
                accent = Color(0xFF3D2807),
                accentForeground = Color(0xFFFACC15),
                bubbleOut = Color(0xFF52360A),
                bubbleOutForeground = Color(0xFFFEFCE8)
            )
        } else {
            base.copy(
                primary = Color(0xFFCA8A04),
                onPrimary = Color.White,
                primaryGlow = Color(0xFFEAB308),
                accent = Color(0xFFFEF3C7),
                accentForeground = Color(0xFF854D0E),
                bubbleOut = Color(0xFFFEF3C7),
                bubbleOutForeground = Color(0xFF1C1917)
            )
        }

        BadgeTier.NONE -> base
    }
}

@Composable
fun AirHubLiteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeId: String = "default",
    fontId: String = "default",
    verifiedBadge: BadgeTier = BadgeTier.NONE,
    content: @Composable () -> Unit
) {
    val palette = AirHubThemes.paletteFor(themeId)
    val semantic = buildAirHubSemanticColors(darkTheme = darkTheme, tier = verifiedBadge)
    val typography = getAirHubTypography(fontId)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = semantic.primary,
            onPrimary = semantic.onPrimary,
            primaryContainer = semantic.accent,
            onPrimaryContainer = semantic.accentForeground,
            secondary = semantic.secondary,
            onSecondary = semantic.foreground,
            secondaryContainer = semantic.secondary,
            onSecondaryContainer = semantic.foreground,
            tertiary = AirHubCyan,
            onTertiary = semantic.background,
            error = semantic.destructive,
            onError = Color.White,
            errorContainer = Color(0xFF4C111D),
            onErrorContainer = Color(0xFFFFD9DF),
            background = semantic.background,
            onBackground = semantic.foreground,
            surface = semantic.card,
            onSurface = semantic.foreground,
            surfaceVariant = semantic.secondary,
            onSurfaceVariant = semantic.mutedForeground,
            surfaceContainerLowest = semantic.background,
            surfaceContainerLow = semantic.card,
            surfaceContainer = semantic.secondary,
            surfaceContainerHigh = semantic.popover,
            surfaceContainerHighest = semantic.popover,
            outline = semantic.border,
            outlineVariant = semantic.border.copy(alpha = 0.65f)
        )
    } else {
        lightColorScheme(
            primary = semantic.primary,
            onPrimary = semantic.onPrimary,
            primaryContainer = semantic.accent,
            onPrimaryContainer = semantic.accentForeground,
            secondary = semantic.secondary,
            onSecondary = semantic.foreground,
            secondaryContainer = semantic.secondary,
            onSecondaryContainer = semantic.foreground,
            tertiary = AirHubTeal,
            onTertiary = Color.White,
            error = semantic.destructive,
            onError = Color.White,
            errorContainer = Color(0xFFFFE4E8),
            onErrorContainer = Color(0xFF881337),
            background = semantic.background,
            onBackground = semantic.foreground,
            surface = semantic.card,
            onSurface = semantic.foreground,
            surfaceVariant = semantic.secondary,
            onSurfaceVariant = semantic.mutedForeground,
            surfaceContainerLowest = semantic.background,
            surfaceContainerLow = semantic.card,
            surfaceContainer = semantic.muted,
            surfaceContainerHigh = semantic.secondary,
            surfaceContainerHighest = semantic.secondary,
            outline = semantic.border,
            outlineVariant = semantic.border.copy(alpha = 0.7f)
        )
    }

    CompositionLocalProvider(
        LocalAirHubColors provides semantic,
        LocalAirHubThemePalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
