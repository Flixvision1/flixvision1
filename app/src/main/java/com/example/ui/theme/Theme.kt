package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.model.AppLanguage
import com.example.model.AppThemeOption

fun colorSchemeForTheme(option: AppThemeOption): ColorScheme = when (option) {
    AppThemeOption.DEFAULT -> darkColorScheme(
        primary = TealAccent,
        onPrimary = OnWhiteButton,
        primaryContainer = TealAccentDark,
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = OnWhiteButton,
        secondaryContainer = SurfaceVariantDark,
        onSecondaryContainer = SoftWhite,
        tertiary = TmdbLogoBlue,
        onTertiary = OnWhiteButton,
        background = ObsidianBackground,
        onBackground = PureWhite,
        surface = ObsidianBackground,
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF141519),
        onSurfaceVariant = TextSecondary,
        surfaceContainer = BottomBarSurface,
        surfaceContainerHigh = SearchBarSurface,
        surfaceContainerHighest = DialogSurface,
        outline = TextMuted,
        outlineVariant = SubtleDivider,
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.NERO_AMOLED -> darkColorScheme(
        primary = PureWhite,
        onPrimary = Color.Black,
        primaryContainer = Color(0xFF1E1E1E),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color.Black,
        secondaryContainer = Color(0xFF141414),
        onSecondaryContainer = SoftWhite,
        tertiary = TealAccent,
        onTertiary = Color.Black,
        background = Color(0xFF000000),
        onBackground = PureWhite,
        surface = Color(0xFF000000),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF08080A),
        onSurfaceVariant = Color(0xFFA0A2A8),
        surfaceContainer = Color(0xFF000000),
        surfaceContainerHigh = Color(0xFF1C1C1E),
        surfaceContainerHighest = Color(0xFF0E0E10),
        outline = Color(0xFF5C5E64),
        outlineVariant = Color(0xFF2B2C30),
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.SUNSET_CINEMA -> darkColorScheme(
        primary = Color(0xFFFF8A50),
        onPrimary = Color(0xFF1A0D07),
        primaryContainer = Color(0xFF6B2D12),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF16100E),
        secondaryContainer = Color(0xFF281C18),
        onSecondaryContainer = Color(0xFFF7ECE7),
        tertiary = Color(0xFFFFCA6A),
        onTertiary = Color(0xFF1A0D07),
        background = Color(0xFF150F0D),
        onBackground = PureWhite,
        surface = Color(0xFF150F0D),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF1D1512),
        onSurfaceVariant = Color(0xFFCBB8B0),
        surfaceContainer = Color(0xFF1E1512),
        surfaceContainerHigh = Color(0xFF362621),
        surfaceContainerHighest = Color(0xFF2C1F1B),
        outline = Color(0xFF8C756C),
        outlineVariant = Color(0xFF3E2D27),
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.STEEL_BLUE -> darkColorScheme(
        primary = Color(0xFF64B5F6),
        onPrimary = Color(0xFF081420),
        primaryContainer = Color(0xFF1B456B),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF0D131A),
        secondaryContainer = Color(0xFF1B2633),
        onSecondaryContainer = Color(0xFFE8F0F8),
        tertiary = Color(0xFF80D8FF),
        onTertiary = Color(0xFF081420),
        background = Color(0xFF0C1219),
        onBackground = PureWhite,
        surface = Color(0xFF0C1219),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF121B25),
        onSurfaceVariant = Color(0xFFA8BACB),
        surfaceContainer = Color(0xFF111A24),
        surfaceContainerHigh = Color(0xFF233142),
        surfaceContainerHighest = Color(0xFF1A2533),
        outline = Color(0xFF677C91),
        outlineVariant = Color(0xFF28384A),
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.FOREST_NIGHT -> darkColorScheme(
        primary = Color(0xFF6FCF8A),
        onPrimary = Color(0xFF081A0E),
        primaryContainer = Color(0xFF1E522E),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF0B140E),
        secondaryContainer = Color(0xFF1A291F),
        onSecondaryContainer = Color(0xFFE7F3EB),
        tertiary = Color(0xFFA5D6A7),
        onTertiary = Color(0xFF081A0E),
        background = Color(0xFF0B130E),
        onBackground = PureWhite,
        surface = Color(0xFF0B130E),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF111C15),
        onSurfaceVariant = Color(0xFFA4BCA9),
        surfaceContainer = Color(0xFF101B14),
        surfaceContainerHigh = Color(0xFF213427),
        surfaceContainerHighest = Color(0xFF19281E),
        outline = Color(0xFF66806D),
        outlineVariant = Color(0xFF273C2E),
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.CRIMSON_NOIR -> darkColorScheme(
        primary = Color(0xFFEF5350),
        onPrimary = PureWhite,
        primaryContainer = Color(0xFF6D191B),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF140B0E),
        secondaryContainer = Color(0xFF29171C),
        onSecondaryContainer = Color(0xFFF6E8EB),
        tertiary = Color(0xFFFF8A80),
        onTertiary = Color(0xFF1B090B),
        background = Color(0xFF130B0D),
        onBackground = PureWhite,
        surface = Color(0xFF130B0D),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF1C1014),
        onSurfaceVariant = Color(0xFFC4A7AE),
        surfaceContainer = Color(0xFF1B1013),
        surfaceContainerHigh = Color(0xFF352026),
        surfaceContainerHighest = Color(0xFF29181D),
        outline = Color(0xFF83636C),
        outlineVariant = Color(0xFF3E242B),
        error = Color(0xFFFF6E6E),
        onError = PureWhite
    )

    AppThemeOption.MIDNIGHT_VIOLET -> darkColorScheme(
        primary = Color(0xFFB388FF),
        onPrimary = Color(0xFF160B26),
        primaryContainer = Color(0xFF371E55),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF110C1A),
        secondaryContainer = Color(0xFF231A33),
        onSecondaryContainer = Color(0xFFEFEAF8),
        tertiary = Color(0xFFD1B3FF),
        onTertiary = Color(0xFF160B26),
        background = Color(0xFF100B18),
        onBackground = PureWhite,
        surface = Color(0xFF100B18),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF171122),
        onSurfaceVariant = Color(0xFFB7ABC9),
        surfaceContainer = Color(0xFF171022),
        surfaceContainerHigh = Color(0xFF2E2242),
        surfaceContainerHighest = Color(0xFF231934),
        outline = Color(0xFF786A91),
        outlineVariant = Color(0xFF34274A),
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.NORD_FROST -> darkColorScheme(
        primary = Color(0xFF88C0D0),
        onPrimary = Color(0xFF0E171D),
        primaryContainer = Color(0xFF2E4B5B),
        onPrimaryContainer = PureWhite,
        secondary = Color(0xFFECEFF4),
        onSecondary = Color(0xFF181E26),
        secondaryContainer = Color(0xFF27303D),
        onSecondaryContainer = Color(0xFFECEFF4),
        tertiary = Color(0xFF81A1C1),
        onTertiary = Color(0xFF0E171D),
        background = Color(0xFF151A22),
        onBackground = Color(0xFFECEFF4),
        surface = Color(0xFF151A22),
        onSurface = Color(0xFFECEFF4),
        surfaceVariant = Color(0xFF1C232D),
        onSurfaceVariant = Color(0xFFB0BCCB),
        surfaceContainer = Color(0xFF1B222C),
        surfaceContainerHigh = Color(0xFF2E3847),
        surfaceContainerHighest = Color(0xFF242C38),
        outline = Color(0xFF6B7B8F),
        outlineVariant = Color(0xFF313D4D),
        error = Color(0xFFBF616A),
        onError = PureWhite
    )

    AppThemeOption.EMERALD_LUXE -> darkColorScheme(
        primary = Color(0xFF34D399),
        onPrimary = Color(0xFF051C14),
        primaryContainer = Color(0xFF0F4C3A),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF091412),
        secondaryContainer = Color(0xFF142924),
        onSecondaryContainer = Color(0xFFE6F6F1),
        tertiary = Color(0xFFFCD34D),
        onTertiary = Color(0xFF1A1404),
        background = Color(0xFF081311),
        onBackground = PureWhite,
        surface = Color(0xFF081311),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF0E1D1A),
        onSurfaceVariant = Color(0xFF9DBEB5),
        surfaceContainer = Color(0xFF0D1B18),
        surfaceContainerHigh = Color(0xFF1B3530),
        surfaceContainerHighest = Color(0xFF142824),
        outline = Color(0xFF5D8077),
        outlineVariant = Color(0xFF213E37),
        error = ErrorCoral,
        onError = PureWhite
    )

    AppThemeOption.RETRO_NEON -> darkColorScheme(
        primary = Color(0xFFF472B6),
        onPrimary = Color(0xFF210718),
        primaryContainer = Color(0xFF661A48),
        onPrimaryContainer = PureWhite,
        secondary = PureWhite,
        onSecondary = Color(0xFF0F0A1B),
        secondaryContainer = Color(0xFF22163A),
        onSecondaryContainer = Color(0xFFF5ECFA),
        tertiary = Color(0xFF38BDF8),
        onTertiary = Color(0xFF051822),
        background = Color(0xFF0E091A),
        onBackground = PureWhite,
        surface = Color(0xFF0E091A),
        onSurface = PureWhite,
        surfaceVariant = Color(0xFF150E26),
        onSurfaceVariant = Color(0xFFBBAAD1),
        surfaceContainer = Color(0xFF140D24),
        surfaceContainerHigh = Color(0xFF2B1C4B),
        surfaceContainerHighest = Color(0xFF201538),
        outline = Color(0xFF7B659B),
        outlineVariant = Color(0xFF342258),
        error = Color(0xFFFF5C8A),
        onError = PureWhite
    )
}

private val FlixShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun FlixVisionTheme(
    language: AppLanguage = AppLanguage.ENGLISH,
    themeOption: AppThemeOption = AppThemeOption.DEFAULT,
    content: @Composable () -> Unit
) {
    val isRtl = language.isRtl
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val localizedStrings = remember(language) { stringsFor(language) }
    val colorScheme = remember(themeOption) { colorSchemeForTheme(themeOption) }
    val typography = remember(isRtl) { flixTypography(isRtl = isRtl) }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppStrings provides localizedStrings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = FlixShapes,
            content = content
        )
    }
}
