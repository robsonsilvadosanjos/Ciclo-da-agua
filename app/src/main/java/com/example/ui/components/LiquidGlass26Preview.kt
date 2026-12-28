package com.example.ui.components

import android.content.res.Configuration
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeStyle
import com.example.ui.theme.MyApplicationTheme

/**
 * Controls the adaptive Apple / iOS 26 Liquid Glass styling across navigation bars,
 * floating action buttons, and overlay cards.
 */
val LocalLiquidGlass26Enabled = compositionLocalOf { false }

val LocalGlassContentBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }
val LocalGlassAmbientBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }
val LocalGlassLocalBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

@Stable
class LiquidGlassBackdropState(
    val layer: GraphicsLayer,
    val baseLuminance: Float? = null,
) {
    var originInWindow by mutableStateOf(Offset.Unspecified)
}

@Immutable
data class AdaptiveGlassPalette(
    val useLightInk: Boolean,
    val primaryInk: Color,
    val secondaryInk: Color,
    val effectiveLuminance: Float,
    val colorScheme: ColorScheme,
)

private val DeepGlassInk = Color(0xFF14181F)
private val CrispGlassWhite = Color(0xFFFFFFFF)

/**
 * Computes WCAG-aware adaptive ink color (crisp white vs deep dark ink) from the
 * composited luminance of the backdrop behind the glass and the glass tint itself.
 */
fun resolveAdaptiveGlassPalette(
    baseScheme: ColorScheme,
    glassTint: Color,
    fillAlpha: Float,
    underlyingLuminance: Float? = null,
): AdaptiveGlassPalette {
    val bgLum = (underlyingLuminance ?: baseScheme.background.luminance()).coerceIn(0f, 1f)
    val tintLum = glassTint.luminance().coerceIn(0f, 1f)
    val clampedAlpha = fillAlpha.coerceIn(0f, 1f)
    val effectiveLum = ((tintLum * clampedAlpha) + (bgLum * (1f - clampedAlpha))).coerceIn(0f, 1f)

    val whiteContrast = (1.0f + 0.05f) / (effectiveLum + 0.05f)
    val darkContrast = (effectiveLum + 0.05f) / (DeepGlassInk.luminance() + 0.05f)
    val useLightInk = effectiveLum < 0.36f || whiteContrast >= darkContrast

    val primaryInk = if (useLightInk) CrispGlassWhite else DeepGlassInk
    val secondaryInk = if (useLightInk) {
        Color.White.copy(alpha = 0.78f)
    } else {
        DeepGlassInk.copy(alpha = 0.74f)
    }

    val adaptedScheme = baseScheme.copy(
        onSurface = primaryInk,
        onSurfaceVariant = secondaryInk,
        onBackground = primaryInk,
    )

    return AdaptiveGlassPalette(
        useLightInk = useLightInk,
        primaryInk = primaryInk,
        secondaryInk = secondaryInk,
        effectiveLuminance = effectiveLum,
        colorScheme = adaptedScheme,
    )
}

@Composable
fun rememberLiquidGlass26RenderEffect(
    blurRadiusPx: Float = 28f,
    saturation: Float = 1.22f,
): ComposeRenderEffect? = remember(blurRadiusPx, saturation) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val colorMatrix = ColorMatrix().apply { setSaturation(saturation) }
        val saturationEffect = RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(colorMatrix),
        )
        val blurEffect = RenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            Shader.TileMode.MIRROR,
        )
        RenderEffect.createChainEffect(blurEffect, saturationEffect).asComposeRenderEffect()
    } else {
        null
    }
}

@Composable
fun LiquidGlass26Surface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    fillAlpha: Float? = null,
    borderWidth: Dp = 0.75.dp,
    shadowElevation: Dp = 8.dp,
    blurRadiusPx: Float = 28f,
    saturation: Float = 1.22f,
    preferContentBackdrop: Boolean = false,
    underlyingLuminanceHint: Float? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val backdropState = when {
        LocalGlassLocalBackdrop.current != null -> LocalGlassLocalBackdrop.current
        preferContentBackdrop -> LocalGlassContentBackdrop.current ?: LocalGlassAmbientBackdrop.current
        else -> LocalGlassAmbientBackdrop.current ?: LocalGlassContentBackdrop.current
    }

    // Matte Apple-style frosted veil: milky translucent in light mode, smoked slate in dark mode
    val resolvedFillAlpha = fillAlpha ?: if (isDark) 0.54f else 0.62f
    val adaptive = resolveAdaptiveGlassPalette(
        baseScheme = MaterialTheme.colorScheme,
        glassTint = tint,
        fillAlpha = resolvedFillAlpha,
        underlyingLuminance = underlyingLuminanceHint ?: backdropState?.baseLuminance,
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "frosted_glass_press_scale",
    )
    val pressHighlightState = animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 80 else 220),
        label = "frosted_glass_press_highlight",
    )

    val glassEffect = rememberLiquidGlass26RenderEffect(
        blurRadiusPx = blurRadiusPx,
        saturation = saturation,
    )

    val shadowColor = remember(isDark, adaptive.useLightInk) {
        if (isDark || adaptive.useLightInk) {
            Color.Black.copy(alpha = 0.30f)
        } else {
            Color(0xFF0E1621).copy(alpha = 0.08f)
        }
    }

    var surfaceOriginInWindow by remember { mutableStateOf(Offset.Unspecified) }

    // Subtle hairline frosted rim without harsh glossy hotspots
    val resolvedBorderWidth = if (borderWidth > 0.85.dp) 0.8.dp else borderWidth
    val frostedHairlineBorder = remember(isDark, resolvedBorderWidth, adaptive.useLightInk) {
        val topAlpha = if (adaptive.useLightInk) 0.18f else 0.72f
        val sideAlpha = if (adaptive.useLightInk) 0.09f else 0.34f
        val bottomAlpha = if (adaptive.useLightInk) 0.06f else 0.22f
        BorderStroke(
            width = resolvedBorderWidth,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color.White.copy(alpha = sideAlpha),
                    Color.White.copy(alpha = bottomAlpha),
                ),
            ),
        )
    }

    val frostVeilBase = remember(tint, isDark, adaptive.useLightInk) {
        if (adaptive.useLightInk && tint == Color.White) {
            Color(0xFF1C2026)
        } else {
            tint
        }
    }

    val interactiveModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                val scale = pressScaleState.value
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
    } else {
        Modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                if (pos != surfaceOriginInWindow) {
                    surfaceOriginInWindow = pos
                }
            }
            .then(interactiveModifier),
    ) {
        // Real frosted backdrop slice with 28px Gaussian blur + subtle Apple vibrancy (API 31+)
        if (backdropState != null && glassEffect != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { renderEffect = glassEffect }
                    .drawBehind {
                        val rootOrigin = backdropState.originInWindow
                        if (rootOrigin != Offset.Unspecified && surfaceOriginInWindow != Offset.Unspecified) {
                            val dx = surfaceOriginInWindow.x - rootOrigin.x
                            val dy = surfaceOriginInWindow.y - rootOrigin.y
                            translate(left = -dx, top = -dy) {
                                drawLayer(backdropState.layer)
                            }
                        }
                    },
            )
        }

        // Matte milky/smoked frost diffusion + restrained press tint + crisp hairline border
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val matteVeil = Brush.verticalGradient(
                        colors = listOf(
                            frostVeilBase.copy(alpha = (resolvedFillAlpha + 0.08f).coerceAtMost(0.84f)),
                            frostVeilBase.copy(alpha = resolvedFillAlpha),
                            frostVeilBase.copy(alpha = (resolvedFillAlpha - 0.04f).coerceAtLeast(0.16f)),
                        ),
                    )
                    val subtleTopDiffusion = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (adaptive.useLightInk) 0.055f else 0.18f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.25f).coerceAtLeast(18f),
                    )
                    onDrawBehind {
                        drawRect(brush = matteVeil)
                        drawRect(brush = subtleTopDiffusion)
                        val highlight = pressHighlightState.value
                        if (highlight > 0.01f) {
                            val feedbackColor = if (adaptive.useLightInk) Color.White else Color.Black
                            drawRect(feedbackColor.copy(alpha = highlight * 0.08f))
                        }
                    }
                }
                .border(frostedHairlineBorder, shape),
        )

        MaterialTheme(colorScheme = adaptive.colorScheme) {
            CompositionLocalProvider(LocalContentColor provides adaptive.primaryInk) {
                content()
            }
        }
    }
}

/**
 * Apple Adaptive Frosted Glass button with matte blur, hairline border,
 * soft elevation, adaptive ink contrast, and restrained scale + press tint.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    fillAlpha: Float? = null,
    shadowElevation: Dp = 6.dp,
    preferContentBackdrop: Boolean = false,
    underlyingLuminanceHint: Float? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    LiquidGlass26Surface(
        modifier = modifier,
        shape = shape,
        tint = tint,
        fillAlpha = fillAlpha,
        borderWidth = 0.75.dp,
        shadowElevation = shadowElevation,
        preferContentBackdrop = preferContentBackdrop,
        underlyingLuminanceHint = underlyingLuminanceHint,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
fun LiquidGlassFloatingIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.surface,
    preferContentBackdrop: Boolean = true,
) {
    LiquidGlass26Surface(
        modifier = modifier.size(48.dp),
        shape = CircleShape,
        tint = tint,
        borderWidth = 0.75.dp,
        shadowElevation = 8.dp,
        preferContentBackdrop = preferContentBackdrop,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

@Preview(
    name = "Liquid Glass iOS 26 - Claro",
    showBackground = true,
    widthDp = 390,
    heightDp = 760,
)
@Preview(
    name = "Liquid Glass iOS 26 - Escuro",
    showBackground = true,
    widthDp = 390,
    heightDp = 760,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun LiquidGlass26InteractiveLabPreview() {
    MyApplicationTheme(themeStyle = AppThemeStyle.WINTER) {
        CompositionLocalProvider(LocalLiquidGlass26Enabled provides true) {
            val contentLayer = rememberGraphicsLayer()
            var contentOrigin by remember { mutableStateOf(Offset.Unspecified) }
            val contentBackdrop = remember(contentLayer) { LiquidGlassBackdropState(contentLayer) }
            contentBackdrop.originInWindow = contentOrigin

            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { contentOrigin = it.positionInWindow() }
                        .drawWithCache {
                            onDrawWithContent {
                                contentLayer.record {
                                    this@onDrawWithContent.drawContent()
                                }
                                drawLayer(contentLayer)
                            }
                        },
                ) {
                    AmbientLiquidBackground {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "Ciclo da Água",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "Preview Liquid Glass iOS 26",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LiquidGlassFloatingIconButton(
                                    icon = Icons.Rounded.Share,
                                    contentDescription = "Compartilhar",
                                    onClick = {},
                                )
                            }

                            LiquidGlass26Surface(
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.WbSunny, contentDescription = null)
                                        Text(
                                            text = "09:00 • Ligar a água",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                    Text(
                                        text = "Blur 23px, saturação +48%, borda especular 1dp e adaptação automática de contraste.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        LiquidGlassButton(
                                            onClick = {},
                                            tint = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("Já liguei", style = MaterialTheme.typography.labelLarge)
                                        }
                                        LiquidGlassButton(
                                            onClick = {},
                                            tint = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Icon(Icons.Rounded.NightsStay, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("18:30", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(64.dp))
                        }
                    }
                }

                CompositionLocalProvider(LocalGlassContentBackdrop provides contentBackdrop) {
                    LiquidGlass26Surface(
                        shape = RoundedCornerShape(32.dp),
                        shadowElevation = 20.dp,
                        preferContentBackdrop = true,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Início", fontWeight = FontWeight.SemiBold)
                            Text("Histórico", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Ajustes", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
