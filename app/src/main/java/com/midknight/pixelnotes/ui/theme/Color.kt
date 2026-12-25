package com.midknight.pixelnotes.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.midknight.pixelnotes.features.appearance.AppColorPalette

val LightPrimary = Color(0xFF1F5FA8)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFD6E4FF)
val LightOnPrimaryContainer = Color(0xFF001B3D)
val LightSecondary = Color(0xFF535F74)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFD7E3F9)
val LightOnSecondaryContainer = Color(0xFF101C2E)
val LightTertiary = Color(0xFF6B538C)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFECDCFF)
val LightOnTertiaryContainer = Color(0xFF260D44)
val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)
val LightBackground = Color(0xFFF8F9FE)
val LightOnBackground = Color(0xFF191C20)
val LightSurface = Color(0xFFF8F9FE)
val LightOnSurface = Color(0xFF191C20)
val LightSurfaceVariant = Color(0xFFE0E2EC)
val LightOnSurfaceVariant = Color(0xFF44474F)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF2F3F9)
val LightSurfaceContainer = Color(0xFFECEDF4)
val LightSurfaceContainerHigh = Color(0xFFE6E8EE)
val LightSurfaceContainerHighest = Color(0xFFE0E2E9)
val LightOutline = Color(0xFF74777F)
val LightOutlineVariant = Color(0xFFC4C6D0)
val LightInverseSurface = Color(0xFF2E3036)
val LightInverseOnSurface = Color(0xFFF0F0F7)
val LightInversePrimary = Color(0xFFA9C7FF)
val LightScrim = Color(0xFF000000)

val DarkPrimary = Color(0xFFA9C7FF)
val DarkOnPrimary = Color(0xFF003063)
val DarkPrimaryContainer = Color(0xFF00468C)
val DarkOnPrimaryContainer = Color(0xFFD6E4FF)
val DarkSecondary = Color(0xFFBBC7DC)
val DarkOnSecondary = Color(0xFF253143)
val DarkSecondaryContainer = Color(0xFF3C475B)
val DarkOnSecondaryContainer = Color(0xFFD7E3F9)
val DarkTertiary = Color(0xFFD6BAFB)
val DarkOnTertiary = Color(0xFF3C255B)
val DarkTertiaryContainer = Color(0xFF533B73)
val DarkOnTertiaryContainer = Color(0xFFECDCFF)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkBackground = Color(0xFF111318)
val DarkOnBackground = Color(0xFFE2E2E9)
val DarkSurface = Color(0xFF111318)
val DarkOnSurface = Color(0xFFE2E2E9)
val DarkSurfaceVariant = Color(0xFF44474F)
val DarkOnSurfaceVariant = Color(0xFFC4C6D0)
val DarkSurfaceContainerLowest = Color(0xFF0C0E13)
val DarkSurfaceContainerLow = Color(0xFF191C20)
val DarkSurfaceContainer = Color(0xFF1D2025)
val DarkSurfaceContainerHigh = Color(0xFF282A2F)
val DarkSurfaceContainerHighest = Color(0xFF33353A)
val DarkOutline = Color(0xFF8E9099)
val DarkOutlineVariant = Color(0xFF44474F)
val DarkInverseSurface = Color(0xFFE2E2E9)
val DarkInverseOnSurface = Color(0xFF2E3036)
val DarkInversePrimary = Color(0xFF1F5FA8)
val DarkScrim = Color(0xFF000000)

private fun buildLightPaletteScheme(
    primary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    tertiary: Color,
    tertiaryContainer: Color,
    onTertiaryContainer: Color,
    inversePrimary: Color,
    background: Color = LightBackground,
    surfaceContainerLow: Color = LightSurfaceContainerLow,
    surfaceContainer: Color = LightSurfaceContainer,
    surfaceContainerHigh: Color = LightSurfaceContainerHigh,
    surfaceContainerHighest: Color = LightSurfaceContainerHighest
): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = Color.White,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = Color.White,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = background,
    onBackground = LightOnBackground,
    surface = background,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = surfaceContainerLow,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = inversePrimary,
    scrim = LightScrim
)

private fun buildDarkPaletteScheme(
    primary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onPrimaryContainer: Color,
    secondary: Color,
    onSecondary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
    tertiary: Color,
    onTertiary: Color,
    tertiaryContainer: Color,
    onTertiaryContainer: Color,
    inversePrimary: Color
): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,
    tertiary = tertiary,
    onTertiary = onTertiary,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = inversePrimary,
    scrim = DarkScrim
)

fun colorSchemeForPalette(palette: AppColorPalette, darkTheme: Boolean): ColorScheme =
    when (palette) {
        AppColorPalette.COBALT_BLUE -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = DarkPrimary,
                onPrimary = DarkOnPrimary,
                primaryContainer = DarkPrimaryContainer,
                onPrimaryContainer = DarkOnPrimaryContainer,
                secondary = DarkSecondary,
                onSecondary = DarkOnSecondary,
                secondaryContainer = DarkSecondaryContainer,
                onSecondaryContainer = DarkOnSecondaryContainer,
                tertiary = DarkTertiary,
                onTertiary = DarkOnTertiary,
                tertiaryContainer = DarkTertiaryContainer,
                onTertiaryContainer = DarkOnTertiaryContainer,
                inversePrimary = DarkInversePrimary
            )
        } else {
            buildLightPaletteScheme(
                primary = LightPrimary,
                primaryContainer = LightPrimaryContainer,
                onPrimaryContainer = LightOnPrimaryContainer,
                secondary = LightSecondary,
                secondaryContainer = LightSecondaryContainer,
                onSecondaryContainer = LightOnSecondaryContainer,
                tertiary = LightTertiary,
                tertiaryContainer = LightTertiaryContainer,
                onTertiaryContainer = LightOnTertiaryContainer,
                inversePrimary = LightInversePrimary
            )
        }

        AppColorPalette.INDIGO -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFFBAC3FF),
                onPrimary = Color(0xFF1D2280),
                primaryContainer = Color(0xFF353AB2),
                onPrimaryContainer = Color(0xFFDEE1FF),
                secondary = Color(0xFFC3C5DD),
                onSecondary = Color(0xFF2D2F42),
                secondaryContainer = Color(0xFF434659),
                onSecondaryContainer = Color(0xFFDFE1F9),
                tertiary = Color(0xFFE5B8DF),
                onTertiary = Color(0xFF442542),
                tertiaryContainer = Color(0xFF5D3B5B),
                onTertiaryContainer = Color(0xFFFFD6F7),
                inversePrimary = Color(0xFF4A4AD8)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFF4A4AD8),
                primaryContainer = Color(0xFFDFE0FF),
                onPrimaryContainer = Color(0xFF0A0B5E),
                secondary = Color(0xFF5B5D72),
                secondaryContainer = Color(0xFFDFE1F9),
                onSecondaryContainer = Color(0xFF181A2C),
                tertiary = Color(0xFF775372),
                tertiaryContainer = Color(0xFFFFD6F7),
                onTertiaryContainer = Color(0xFF2E112C),
                inversePrimary = Color(0xFFBAC3FF),
                background = Color(0xFFF9F8FF),
                surfaceContainerLow = Color(0xFFF3F2FA),
                surfaceContainer = Color(0xFFEDEDf6),
                surfaceContainerHigh = Color(0xFFE7E7F1),
                surfaceContainerHighest = Color(0xFFE1E1EB)
            )
        }

        AppColorPalette.VIOLET -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFFD7B9FF),
                onPrimary = Color(0xFF43008C),
                primaryContainer = Color(0xFF601FC2),
                onPrimaryContainer = Color(0xFFECDCFF),
                secondary = Color(0xFFCEC2DC),
                onSecondary = Color(0xFF352D41),
                secondaryContainer = Color(0xFF4C4358),
                onSecondaryContainer = Color(0xFFEADDF8),
                tertiary = Color(0xFFF3B7C7),
                onTertiary = Color(0xFF4C2532),
                tertiaryContainer = Color(0xFF663B49),
                onTertiaryContainer = Color(0xFFFFD9E3),
                inversePrimary = Color(0xFF7B3CE0)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFF7B3CE0),
                primaryContainer = Color(0xFFECDCFF),
                onPrimaryContainer = Color(0xFF2A005E),
                secondary = Color(0xFF645B70),
                secondaryContainer = Color(0xFFEADDF8),
                onSecondaryContainer = Color(0xFF20182A),
                tertiary = Color(0xFF7F525F),
                tertiaryContainer = Color(0xFFFFD9E3),
                onTertiaryContainer = Color(0xFF32101C),
                inversePrimary = Color(0xFFD7B9FF),
                background = Color(0xFFFDF7FF),
                surfaceContainerLow = Color(0xFFF7F1FA),
                surfaceContainer = Color(0xFFF1EBF5),
                surfaceContainerHigh = Color(0xFFEBE5EF),
                surfaceContainerHighest = Color(0xFFE5DFEA)
            )
        }

        AppColorPalette.CRIMSON_ROSE -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFFFFB2BE),
                onPrimary = Color(0xFF670022),
                primaryContainer = Color(0xFF910035),
                onPrimaryContainer = Color(0xFFFFD9DE),
                secondary = Color(0xFFE5BDC2),
                onSecondary = Color(0xFF43292E),
                secondaryContainer = Color(0xFF5C3F44),
                onSecondaryContainer = Color(0xFFFFD9DE),
                tertiary = Color(0xFFEBBE91),
                onTertiary = Color(0xFF462A0A),
                tertiaryContainer = Color(0xFF60401E),
                onTertiaryContainer = Color(0xFFFFDCBA),
                inversePrimary = Color(0xFFC81D4E)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFFC81D4E),
                primaryContainer = Color(0xFFFFD9DE),
                onPrimaryContainer = Color(0xFF3F0014),
                secondary = Color(0xFF75565B),
                secondaryContainer = Color(0xFFFFD9DE),
                onSecondaryContainer = Color(0xFF2B1519),
                tertiary = Color(0xFF7A5733),
                tertiaryContainer = Color(0xFFFFDCBA),
                onTertiaryContainer = Color(0xFF2C1600),
                inversePrimary = Color(0xFFFFB2BE),
                background = Color(0xFFFFF8F8),
                surfaceContainerLow = Color(0xFFFAF0F1),
                surfaceContainer = Color(0xFFF4EAEA),
                surfaceContainerHigh = Color(0xFFEEE4E5),
                surfaceContainerHighest = Color(0xFFE8DEDF)
            )
        }

        AppColorPalette.TERRACOTTA -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFFFFB598),
                onPrimary = Color(0xFF5B1B00),
                primaryContainer = Color(0xFF812A00),
                onPrimaryContainer = Color(0xFFFFDBCD),
                secondary = Color(0xFFE7BEA9),
                onSecondary = Color(0xFF442B1D),
                secondaryContainer = Color(0xFF5D4031),
                onSecondaryContainer = Color(0xFFFFDBCD),
                tertiary = Color(0xFFD5C78E),
                onTertiary = Color(0xFF383006),
                tertiaryContainer = Color(0xFF50471B),
                onTertiaryContainer = Color(0xFFF2E3A8),
                inversePrimary = Color(0xFFD4520F)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFFD4520F),
                primaryContainer = Color(0xFFFFDBCD),
                onPrimaryContainer = Color(0xFF380D00),
                secondary = Color(0xFF775746),
                secondaryContainer = Color(0xFFFFDBCD),
                onSecondaryContainer = Color(0xFF2C160A),
                tertiary = Color(0xFF695F30),
                tertiaryContainer = Color(0xFFF2E3A8),
                onTertiaryContainer = Color(0xFF221C00),
                inversePrimary = Color(0xFFFFB598),
                background = Color(0xFFFFF8F5),
                surfaceContainerLow = Color(0xFFFAF1EC),
                surfaceContainer = Color(0xFFF4EBE6),
                surfaceContainerHigh = Color(0xFFEEE5E0),
                surfaceContainerHighest = Color(0xFFE8DFDA)
            )
        }

        AppColorPalette.AMBER_GOLD -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFFFFBC6E),
                onPrimary = Color(0xFF492900),
                primaryContainer = Color(0xFF693C00),
                onPrimaryContainer = Color(0xFFFFDDBA),
                secondary = Color(0xFFE2C19E),
                onSecondary = Color(0xFF412D15),
                secondaryContainer = Color(0xFF5A4329),
                onSecondaryContainer = Color(0xFFFFDDB8),
                tertiary = Color(0xFFBECFA0),
                onTertiary = Color(0xFF293514),
                tertiaryContainer = Color(0xFF3F4C29),
                onTertiaryContainer = Color(0xFFDAEBB9),
                inversePrimary = Color(0xFFC67608)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFF9C5B00),
                primaryContainer = Color(0xFFFFDDBA),
                onPrimaryContainer = Color(0xFF311A00),
                secondary = Color(0xFF735A3E),
                secondaryContainer = Color(0xFFFFDDB8),
                onSecondaryContainer = Color(0xFF291804),
                tertiary = Color(0xFF56643F),
                tertiaryContainer = Color(0xFFDAEBB9),
                onTertiaryContainer = Color(0xFF151F04),
                inversePrimary = Color(0xFFFFBC6E),
                background = Color(0xFFFFF8F3),
                surfaceContainerLow = Color(0xFFFAF2EA),
                surfaceContainer = Color(0xFFF4ECE3),
                surfaceContainerHigh = Color(0xFFEEE6DD),
                surfaceContainerHighest = Color(0xFFE8E0D7)
            )
        }

        AppColorPalette.EMERALD -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFF7ED9A4),
                onPrimary = Color(0xFF003920),
                primaryContainer = Color(0xFF005230),
                onPrimaryContainer = Color(0xFF9AF6BE),
                secondary = Color(0xFFB6CCB9),
                onSecondary = Color(0xFF213527),
                secondaryContainer = Color(0xFF374B3C),
                onSecondaryContainer = Color(0xFFD2E8D4),
                tertiary = Color(0xFFA2CEE0),
                onTertiary = Color(0xFF033544),
                tertiaryContainer = Color(0xFF204C5C),
                onTertiaryContainer = Color(0xFFBDEAFD),
                inversePrimary = Color(0xFF0E8854)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFF0E8854),
                primaryContainer = Color(0xFF9AF6BE),
                onPrimaryContainer = Color(0xFF002111),
                secondary = Color(0xFF4E6353),
                secondaryContainer = Color(0xFFD2E8D4),
                onSecondaryContainer = Color(0xFF0C1F13),
                tertiary = Color(0xFF3A6475),
                tertiaryContainer = Color(0xFFBDEAFD),
                onTertiaryContainer = Color(0xFF001F29),
                inversePrimary = Color(0xFF7ED9A4),
                background = Color(0xFFF5FBF6),
                surfaceContainerLow = Color(0xFFEFF5F0),
                surfaceContainer = Color(0xFFE9EFEA),
                surfaceContainerHigh = Color(0xFFE3E9E4),
                surfaceContainerHighest = Color(0xFFDDE3DE)
            )
        }

        AppColorPalette.OCEAN_TEAL -> if (darkTheme) {
            buildDarkPaletteScheme(
                primary = Color(0xFF7FD5CC),
                onPrimary = Color(0xFF003733),
                primaryContainer = Color(0xFF005049),
                onPrimaryContainer = Color(0xFF9CF2E8),
                secondary = Color(0xFFB0CCC8),
                onSecondary = Color(0xFF1B3532),
                secondaryContainer = Color(0xFF324B48),
                onSecondaryContainer = Color(0xFFCCE8E4),
                tertiary = Color(0xFFAFC9E8),
                onTertiary = Color(0xFF17324A),
                tertiaryContainer = Color(0xFF304962),
                onTertiaryContainer = Color(0xFFCEE5FF),
                inversePrimary = Color(0xFF0D8276)
            )
        } else {
            buildLightPaletteScheme(
                primary = Color(0xFF0D8276),
                primaryContainer = Color(0xFF9CF2E8),
                onPrimaryContainer = Color(0xFF00201D),
                secondary = Color(0xFF49635F),
                secondaryContainer = Color(0xFFCCE8E4),
                onSecondaryContainer = Color(0xFF05201D),
                tertiary = Color(0xFF47617A),
                tertiaryContainer = Color(0xFFCEE5FF),
                onTertiaryContainer = Color(0xFF001D33),
                inversePrimary = Color(0xFF7FD5CC),
                background = Color(0xFFF4FBF9),
                surfaceContainerLow = Color(0xFFEEF5F3),
                surfaceContainer = Color(0xFFE8EFED),
                surfaceContainerHigh = Color(0xFFE2E9E7),
                surfaceContainerHighest = Color(0xFFDCE3E1)
            )
        }
    }

fun applyPitchBlackAmoled(darkScheme: ColorScheme): ColorScheme = darkScheme.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0F14),
    surfaceContainer = Color(0xFF14171F),
    surfaceContainerHigh = Color(0xFF1C202A),
    surfaceContainerHighest = Color(0xFF242935),
    outlineVariant = Color(0xFF2B303C)
)
