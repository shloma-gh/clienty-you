package app.clienty.vpn.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.clienty.vpn.data.model.AccentChoice

@Immutable
data class ClientyPalette(
    val background: Color,
    val surface: Color,
    val surfaceRecessed: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairline: Color,
    val strongBorder: Color,
    val accent: Color,
    val onAccent: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val statusConnected: Color,
    val statusError: Color,
    val statusWarning: Color,
    val isDark: Boolean
)

fun buildFallbackColorScheme(
    isDark: Boolean,
    accentChoice: AccentChoice
): ColorScheme {
    return if (isDark) {
        val (primary, primaryContainer, onPrimaryContainer) = when (accentChoice) {
            AccentChoice.TERRACOTTA -> Triple(Color(0xFFFFB5A0), Color(0xFF8E2B14), Color(0xFFFFDBD1))
            AccentChoice.FOREST -> Triple(Color(0xFF8CD6A7), Color(0xFF00522D), Color(0xFFA8F2C2))
            AccentChoice.COBALT -> Triple(Color(0xFFB4C5FF), Color(0xFF1A3A8F), Color(0xFFDBE1FF))
        }
        darkColorScheme(
            primary = primary,
            onPrimary = Color(0xFF141413),
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = Color(0xFFD5C4BC),
            onSecondary = Color(0xFF282522),
            secondaryContainer = Color(0xFF2B2926),
            onSecondaryContainer = Color(0xFFEBE6DF),
            tertiary = Color(0xFFD1C6A1),
            background = Color(0xFF141413),
            onBackground = Color(0xFFF3F1EC),
            surface = Color(0xFF141413),
            onSurface = Color(0xFFF3F1EC),
            surfaceContainerLowest = Color(0xFF0F0F0E),
            surfaceContainerLow = Color(0xFF1B1A18),
            surfaceContainer = Color(0xFF21201D),
            surfaceContainerHigh = Color(0xFF2A2925),
            surfaceContainerHighest = Color(0xFF33322D),
            surfaceVariant = Color(0xFF2B2A26),
            onSurfaceVariant = Color(0xFFB5B0A6),
            outline = Color(0xFF706C64),
            outlineVariant = Color(0xFF34322D),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005)
        )
    } else {
        val (primary, primaryContainer, onPrimaryContainer) = when (accentChoice) {
            AccentChoice.TERRACOTTA -> Triple(Color(0xFFC2492B), Color(0xFFFFDAD0), Color(0xFF3F0C02))
            AccentChoice.FOREST -> Triple(Color(0xFF1F5E3B), Color(0xFFC3EED0), Color(0xFF042110))
            AccentChoice.COBALT -> Triple(Color(0xFF1E40AF), Color(0xFFDCE2FF), Color(0xFF05164D))
        }
        lightColorScheme(
            primary = primary,
            onPrimary = Color(0xFFF8F7F4),
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = Color(0xFF5D5750),
            onSecondary = Color(0xFFF8F7F4),
            secondaryContainer = Color(0xFFE6E1D8),
            onSecondaryContainer = Color(0xFF1D1B18),
            tertiary = Color(0xFF6B5E3F),
            background = Color(0xFFF8F7F4),
            onBackground = Color(0xFF141413),
            surface = Color(0xFFF8F7F4),
            onSurface = Color(0xFF141413),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF3F0EA),
            surfaceContainer = Color(0xFFEDE9E1),
            surfaceContainerHigh = Color(0xFFE6E2D8),
            surfaceContainerHighest = Color(0xFFDFDAD0),
            surfaceVariant = Color(0xFFE6E1D8),
            onSurfaceVariant = Color(0xFF54514B),
            outline = Color(0xFF7D7870),
            outlineVariant = Color(0xFFD6D1C6),
            error = Color(0xFFB3261E),
            onError = Color(0xFFFFFFFF)
        )
    }
}

fun paletteFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean
): ClientyPalette = ClientyPalette(
    background = scheme.background,
    surface = scheme.surfaceContainerLow,
    surfaceRecessed = scheme.surfaceContainerHigh,
    inkPrimary = scheme.onSurface,
    inkSecondary = scheme.onSurfaceVariant,
    inkMuted = scheme.onSurfaceVariant.copy(alpha = 0.78f),
    hairline = scheme.outlineVariant,
    strongBorder = scheme.outline,
    accent = scheme.primary,
    onAccent = scheme.onPrimary,
    primaryContainer = scheme.primaryContainer,
    onPrimaryContainer = scheme.onPrimaryContainer,
    secondaryContainer = scheme.secondaryContainer,
    onSecondaryContainer = scheme.onSecondaryContainer,
    statusConnected = if (isDark) Color(0xFF8CD6A7) else Color(0xFF1F5E3B),
    statusError = scheme.error,
    statusWarning = if (isDark) Color(0xFFE9B96E) else Color(0xFF9A5B13),
    isDark = isDark
)

val LocalClientyPalette = staticCompositionLocalOf {
    val scheme = buildFallbackColorScheme(isDark = false, accentChoice = AccentChoice.TERRACOTTA)
    paletteFromColorScheme(scheme, isDark = false)
}
