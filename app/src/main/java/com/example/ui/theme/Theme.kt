package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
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

private val DarkColorScheme = darkColorScheme(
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

private val RitmoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RitmoShapes,
        content = content,
    )
}
