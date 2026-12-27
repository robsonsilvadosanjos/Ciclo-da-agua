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
import androidx.compose.foundation.background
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

private val DeepGlassInk = Color(0xFF0E151D)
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
    blurRadiusPx: Float = 23f,
    saturation: Float = 1.48f,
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
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 14.dp,
    blurRadiusPx: Float = 23f,
    saturation: Float = 1.48f,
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

    val resolvedFillAlpha = fillAlpha ?: if (isDark) 0.24f else 0.30f
    val adaptive = resolveAdaptiveGlassPalette(
        baseScheme = MaterialTheme.colorScheme,
        glassTint = tint,
        fillAlpha = resolvedFillAlpha,
        underlyingLuminance = underlyingLuminanceHint ?: backdropState?.baseLuminance,
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.955f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 460f),
        label = "liquid_glass_press_scale",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 90 else 280),
        label = "liquid_glass_press_glow",
    )

    val glassEffect = rememberLiquidGlass26RenderEffect(
        blurRadiusPx = blurRadiusPx,
        saturation = saturation,
    )

    val shadowColor = remember(isDark, adaptive.useLightInk) {
        if (isDark || adaptive.useLightInk) {
            Color.Black.copy(alpha = 0.42f)
        } else {
            Color(0xFF0E1B2B).copy(alpha = 0.14f)
        }
    }

    var surfaceOriginInWindow by remember { mutableStateOf(Offset.Unspecified) }

    val chromaticTint = MaterialTheme.colorScheme.secondary
    val specularBorder = remember(isDark, borderWidth, chromaticTint, adaptive.useLightInk) {
        val topLeftAlpha = if (adaptive.useLightInk) 0.72f else 0.95f
        val midAlpha = if (adaptive.useLightInk) 0.10f else 0.24f
        val rimBottomRightAlpha = if (adaptive.useLightInk) 0.26f else 0.58f
        BorderStroke(
            width = borderWidth,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = topLeftAlpha),
                    Color.White.copy(alpha = midAlpha),
                    chromaticTint.copy(alpha = if (adaptive.useLightInk) 0.24f else 0.18f),
                    Color.White.copy(alpha = rimBottomRightAlpha),
                ),
            ),
        )
    }

    val interactiveModifier = if (onClick != null) {
        Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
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
            .then(interactiveModifier)
            .background(tint.copy(alpha = resolvedFillAlpha), shape),
    ) {
        // Real backdrop slice with 23px blur + 1.48x saturation (API 31+)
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

        // Translucent frost + specular top-left light refraction + interactive press glow
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(tint.copy(alpha = (resolvedFillAlpha * 0.65f).coerceIn(0.10f, 0.42f)))
                .drawWithCache {
                    val topLeftSpecular = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (adaptive.useLightInk) 0.24f else 0.56f),
                            Color.White.copy(alpha = if (adaptive.useLightInk) 0.04f else 0.14f),
                            Color.Transparent,
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.85f, size.height * 0.85f),
                    )
                    val meniscusCenter = Offset(size.width * 0.15f, 0f)
                    val meniscusRadius = (size.width * 0.62f).coerceAtLeast(1f)
                    val meniscusBloom = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (adaptive.useLightInk) 0.20f else 0.48f),
                            Color.Transparent,
                        ),
                        center = meniscusCenter,
                        radius = meniscusRadius,
                    )
                    val topEdgeLip = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (adaptive.useLightInk) 0.30f else 0.66f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.16f).coerceAtLeast(12f),
                    )
                    onDrawBehind {
                        drawRect(brush = topLeftSpecular)
                        drawCircle(brush = meniscusBloom, radius = meniscusRadius, center = meniscusCenter)
                        drawRect(brush = topEdgeLip)
                        if (pressGlow > 0.01f) {
                            drawRect(Color.White.copy(alpha = pressGlow * 0.26f))
                        }
                    }
                }
                .border(specularBorder, shape),
        )

        // Dynamic press border intensification
        if (pressGlow > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = 1.25.dp,
                        color = Color.White.copy(alpha = pressGlow * 0.72f),
                        shape = shape,
                    ),
            )
        }

        MaterialTheme(colorScheme = adaptive.colorScheme) {
            CompositionLocalProvider(LocalContentColor provides adaptive.primaryInk) {
                content()
            }
        }
    }
}

/**
 * Tactile Liquid Glass floating button with deep backdrop blur, specular 1dp rim,
 * soft outer shadow, adaptive text/icon contrast, and scale + specular glow micro-interaction.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    fillAlpha: Float? = null,
    shadowElevation: Dp = 14.dp,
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
        borderWidth = 1.dp,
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
        borderWidth = 1.dp,
        shadowElevation = 14.dp,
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
