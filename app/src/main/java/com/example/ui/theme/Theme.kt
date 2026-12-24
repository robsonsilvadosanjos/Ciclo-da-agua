package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeStyle

private val SunsetLight = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = OnTerracottaPrimary,
    primaryContainer = ApricotContainer,
    onPrimaryContainer = OnApricotContainer,
    secondary = TwilightSecondary,
    onSecondary = OnTwilightSecondary,
    secondaryContainer = DuskMistContainer,
    onSecondaryContainer = OnDuskMistContainer,
    tertiary = SageTertiary,
    onTertiary = OnSageTertiary,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = OnSageContainer,
    background = AlabasterBackground,
    onBackground = OnAlabaster,
    surface = WarmCreamSurface,
    onSurface = OnAlabaster,
    surfaceVariant = WarmSurfaceContainer,
    onSurfaceVariant = WarmMutedText,
    surfaceContainerLowest = WarmCreamSurface,
    surfaceContainerLow = WarmSurfaceLow,
    surfaceContainer = WarmSurfaceContainer,
    surfaceContainerHigh = WarmSurfaceHigh,
    surfaceContainerHighest = WarmOutlineVariant,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight,
)

private val SunsetDark = darkColorScheme(
    primary = AmberGlowDark,
    onPrimary = OnAmberGlowDark,
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = OnTerracottaContainerDark,
    secondary = PeriwinkleDark,
    onSecondary = OnPeriwinkleDark,
    secondaryContainer = IndigoContainerDark,
    onSecondaryContainer = OnIndigoContainerDark,
    tertiary = MintSageDark,
    onTertiary = OnMintSageDark,
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = OnSageContainerDark,
    background = ObsidianBackground,
    onBackground = OnObsidian,
    surface = DuskSurface,
    onSurface = OnObsidian,
    surfaceVariant = DuskSurfaceContainer,
    onSurfaceVariant = DuskMutedText,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = DuskSurfaceLow,
    surfaceContainer = DuskSurfaceContainer,
    surfaceContainerHigh = DuskSurfaceHigh,
    surfaceContainerHighest = DuskOutlineVariant,
    outline = DuskOutline,
    outlineVariant = DuskOutlineVariant,
)

private val OceanLight = lightColorScheme(
    primary = Color(0xFF1E6091),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E8F5),
    onPrimaryContainer = Color(0xFF0A253A),
    secondary = Color(0xFF2B4C7E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFE9FC),
    onSecondaryContainer = Color(0xFF0E2240),
    tertiary = Color(0xFF1A759F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD4F1F9),
    onTertiaryContainer = Color(0xFF072C3D),
    background = Color(0xFFF4F8FB),
    onBackground = Color(0xFF131B22),
    surface = Color(0xFFFCFDFE),
    onSurface = Color(0xFF131B22),
    surfaceVariant = Color(0xFFE4EDF4),
    onSurfaceVariant = Color(0xFF536371),
    surfaceContainerLowest = Color(0xFFFCFDFE),
    surfaceContainerLow = Color(0xFFEAF1F7),
    surfaceContainer = Color(0xFFE4EDF4),
    surfaceContainerHigh = Color(0xFFD9E5EF),
    surfaceContainerHighest = Color(0xFFCBDCEB),
    outline = Color(0xFF70869B),
    outlineVariant = Color(0xFFD2E0EE),
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight,
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF5BA4E6),
    onPrimary = Color(0xFF0A253A),
    primaryContainer = Color(0xFF13456F),
    onPrimaryContainer = Color(0xFFD9E8F5),
    secondary = Color(0xFF82B1FF),
    onSecondary = Color(0xFF0E2240),
    secondaryContainer = Color(0xFF1B365D),
    onSecondaryContainer = Color(0xFFDFE9FC),
    tertiary = Color(0xFF48CAE4),
    onTertiary = Color(0xFF072C3D),
    tertiaryContainer = Color(0xFF0D4759),
    onTertiaryContainer = Color(0xFFD4F1F9),
    background = Color(0xFF0B1117),
    onBackground = Color(0xFFE6EDF2),
    surface = Color(0xFF131B22),
    onSurface = Color(0xFFE6EDF2),
    surfaceVariant = Color(0xFF1C2732),
    onSurfaceVariant = Color(0xFF9BAFBF),
    surfaceContainerLowest = Color(0xFF0B1117),
    surfaceContainerLow = Color(0xFF17222C),
    surfaceContainer = Color(0xFF1C2732),
    surfaceContainerHigh = Color(0xFF263340),
    surfaceContainerHighest = Color(0xFF344554),
    outline = Color(0xFF7B92A8),
    outlineVariant = Color(0xFF253748),
)

private val ForestLight = lightColorScheme(
    primary = Color(0xFF2D6A4F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4EBDE),
    onPrimaryContainer = Color(0xFF0B291B),
    secondary = Color(0xFF40916C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8F3DC),
    onSecondaryContainer = Color(0xFF0F3221),
    tertiary = Color(0xFF52B788),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2F3EC),
    onTertiaryContainer = Color(0xFF133827),
    background = Color(0xFFF4F9F6),
    onBackground = Color(0xFF122018),
    surface = Color(0xFFFBFCFB),
    onSurface = Color(0xFF122018),
    surfaceVariant = Color(0xFFE5F1EB),
    onSurfaceVariant = Color(0xFF53665D),
    surfaceContainerLowest = Color(0xFFFBFCFB),
    surfaceContainerLow = Color(0xFFEBF5F0),
    surfaceContainer = Color(0xFFE5F1EB),
    surfaceContainerHigh = Color(0xFFD9ECE3),
    surfaceContainerHighest = Color(0xFFCCE4D8),
    outline = Color(0xFF738E81),
    outlineVariant = Color(0xFFD2E4DA),
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight,
)

private val ForestDark = darkColorScheme(
    primary = Color(0xFF74C69D),
    onPrimary = Color(0xFF0B291B),
    primaryContainer = Color(0xFF1B4D35),
    onPrimaryContainer = Color(0xFFD4EBDE),
    secondary = Color(0xFF52B788),
    onSecondary = Color(0xFF0F3221),
    secondaryContainer = Color(0xFF2D6A4F),
    onSecondaryContainer = Color(0xFFD8F3DC),
    tertiary = Color(0xFF95D5B2),
    onTertiary = Color(0xFF133827),
    tertiaryContainer = Color(0xFF1F523A),
    onTertiaryContainer = Color(0xFFE2F3EC),
    background = Color(0xFF0D1411),
    onBackground = Color(0xFFE3EDE7),
    surface = Color(0xFF141F1A),
    onSurface = Color(0xFFE3EDE7),
    surfaceVariant = Color(0xFF1E2D26),
    onSurfaceVariant = Color(0xFFA2B8AD),
    surfaceContainerLowest = Color(0xFF0D1411),
    surfaceContainerLow = Color(0xFF182620),
    surfaceContainer = Color(0xFF1E2D26),
    surfaceContainerHigh = Color(0xFF283A32),
    surfaceContainerHighest = Color(0xFF354B41),
    outline = Color(0xFF819E90),
    outlineVariant = Color(0xFF253B31),
)

private val RitmoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeStyle: AppThemeStyle = AppThemeStyle.SUNSET,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.OCEAN -> if (darkTheme) OceanDark else OceanLight
        AppThemeStyle.FOREST -> if (darkTheme) ForestDark else ForestLight
        AppThemeStyle.SUNSET -> if (darkTheme) SunsetDark else SunsetLight
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RitmoShapes,
        content = content,
    )
}
