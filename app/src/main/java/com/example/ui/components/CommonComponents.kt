package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun AmbientLiquidBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val ios26Preview = LocalLiquidGlass26Enabled.current
    val baseColor = MaterialTheme.colorScheme.background
    val warmGlow = MaterialTheme.colorScheme.primary
    val waterGlow = MaterialTheme.colorScheme.secondary
    val mistGlow = MaterialTheme.colorScheme.tertiary

    val ambientLayer = rememberGraphicsLayer()
    val ambientBackdrop = remember(ambientLayer) { LiquidGlassBackdropState(ambientLayer) }

    val blurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect
                .createBlurEffect(60f, 60f, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        } else {
            null
        }
    }
    val blurModifier = remember(blurEffect) {
        if (blurEffect != null) {
            Modifier.graphicsLayer { renderEffect = blurEffect }
        } else {
            Modifier
        }
    }

    val intensityBoost = if (ios26Preview) 1.24f else 1.0f

    val backgroundLayerModifier = if (ios26Preview) {
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInWindow()
                if (pos != ambientBackdrop.originInWindow) {
                    ambientBackdrop.originInWindow = pos
                }
            }
            .drawWithCache {
                val w = size.width
                val h = size.height

                val washBrush = Brush.verticalGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = ((if (isDark) 0.14f else 0.08f) * intensityBoost).coerceAtMost(0.45f)),
                        Color.Transparent,
                        waterGlow.copy(alpha = ((if (isDark) 0.18f else 0.10f) * intensityBoost).coerceAtMost(0.45f)),
                    ),
                )
                val sunriseCenter = Offset(w * 0.16f, h * 0.12f)
                val sunriseRadius = (w * 0.80f).coerceAtLeast(1f)
                val sunriseBrush = Brush.radialGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = ((if (isDark) 0.40f else 0.30f) * intensityBoost).coerceAtMost(0.60f)),
                        warmGlow.copy(alpha = (if (isDark) 0.16f else 0.11f) * intensityBoost),
                        Color.Transparent,
                    ),
                    center = sunriseCenter,
                    radius = sunriseRadius,
                )
                val twilightCenter = Offset(w * 0.88f, h * 0.42f)
                val twilightRadius = (w * 0.86f).coerceAtLeast(1f)
                val twilightBrush = Brush.radialGradient(
                    colors = listOf(
                        waterGlow.copy(alpha = ((if (isDark) 0.44f else 0.28f) * intensityBoost).coerceAtMost(0.62f)),
                        waterGlow.copy(alpha = (if (isDark) 0.16f else 0.11f) * intensityBoost),
                        Color.Transparent,
                    ),
                    center = twilightCenter,
                    radius = twilightRadius,
                )
                val mistCenter = Offset(w * 0.14f, h * 0.67f)
                val mistRadius = (w * 0.72f).coerceAtLeast(1f)
                val mistBrush = Brush.radialGradient(
                    colors = listOf(
                        mistGlow.copy(alpha = ((if (isDark) 0.32f else 0.22f) * intensityBoost).coerceAtMost(0.55f)),
                        mistGlow.copy(alpha = (if (isDark) 0.12f else 0.07f) * intensityBoost),
                        Color.Transparent,
                    ),
                    center = mistCenter,
                    radius = mistRadius,
                )
                val dockCenter = Offset(w * 0.72f, h * 0.91f)
                val dockRadius = (w * 0.76f).coerceAtLeast(1f)
                val dockBrush = Brush.radialGradient(
                    colors = listOf(
                        waterGlow.copy(alpha = ((if (isDark) 0.36f else 0.22f) * intensityBoost).coerceAtMost(0.55f)),
                        warmGlow.copy(alpha = (if (isDark) 0.12f else 0.06f) * intensityBoost),
                        Color.Transparent,
                    ),
                    center = dockCenter,
                    radius = dockRadius,
                )

                onDrawWithContent {
                    ambientLayer.record {
                        drawRect(color = baseColor)
                        drawRect(brush = washBrush)
                        drawCircle(brush = sunriseBrush, radius = sunriseRadius, center = sunriseCenter)
                        drawCircle(brush = twilightBrush, radius = twilightRadius, center = twilightCenter)
                        drawCircle(brush = mistBrush, radius = mistRadius, center = mistCenter)
                        drawCircle(brush = dockBrush, radius = dockRadius, center = dockCenter)
                    }
                    drawLayer(ambientLayer)
                }
            }
    } else {
        Modifier
            .fillMaxSize()
            .then(blurModifier)
            .drawWithCache {
                val w = size.width
                val h = size.height

                val washBrush = Brush.verticalGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = if (isDark) 0.14f else 0.08f),
                        Color.Transparent,
                        waterGlow.copy(alpha = if (isDark) 0.18f else 0.10f),
                    ),
                )
                val sunriseCenter = Offset(w * 0.16f, h * 0.12f)
                val sunriseRadius = (w * 0.80f).coerceAtLeast(1f)
                val sunriseBrush = Brush.radialGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = if (isDark) 0.40f else 0.30f),
                        warmGlow.copy(alpha = if (isDark) 0.16f else 0.11f),
                        Color.Transparent,
                    ),
                    center = sunriseCenter,
                    radius = sunriseRadius,
                )
                val twilightCenter = Offset(w * 0.88f, h * 0.42f)
                val twilightRadius = (w * 0.86f).coerceAtLeast(1f)
                val twilightBrush = Brush.radialGradient(
                    colors = listOf(
                        waterGlow.copy(alpha = if (isDark) 0.44f else 0.28f),
                        waterGlow.copy(alpha = if (isDark) 0.16f else 0.11f),
                        Color.Transparent,
                    ),
                    center = twilightCenter,
                    radius = twilightRadius,
                )
                val mistCenter = Offset(w * 0.14f, h * 0.67f)
                val mistRadius = (w * 0.72f).coerceAtLeast(1f)
                val mistBrush = Brush.radialGradient(
                    colors = listOf(
                        mistGlow.copy(alpha = if (isDark) 0.32f else 0.22f),
                        mistGlow.copy(alpha = if (isDark) 0.12f else 0.07f),
                        Color.Transparent,
                    ),
                    center = mistCenter,
                    radius = mistRadius,
                )
                val dockCenter = Offset(w * 0.72f, h * 0.91f)
                val dockRadius = (w * 0.76f).coerceAtLeast(1f)
                val dockBrush = Brush.radialGradient(
                    colors = listOf(
                        waterGlow.copy(alpha = if (isDark) 0.36f else 0.22f),
                        warmGlow.copy(alpha = if (isDark) 0.12f else 0.06f),
                        Color.Transparent,
                    ),
                    center = dockCenter,
                    radius = dockRadius,
                )

                onDrawBehind {
                    drawRect(brush = washBrush)
                    drawCircle(brush = sunriseBrush, radius = sunriseRadius, center = sunriseCenter)
                    drawCircle(brush = twilightBrush, radius = twilightRadius, center = twilightCenter)
                    drawCircle(brush = mistBrush, radius = mistRadius, center = mistCenter)
                    drawCircle(brush = dockBrush, radius = dockRadius, center = dockCenter)
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor),
    ) {
        Box(modifier = backgroundLayerModifier)

        if (ios26Preview) {
            CompositionLocalProvider(LocalGlassAmbientBackdrop provides ambientBackdrop) {
                content()
            }
        } else {
            content()
        }
    }
}

@Composable
fun liquidGlassBorder(
    isDark: Boolean = isSystemInDarkTheme(),
    width: Dp = 0.9.dp,
    highlightAlpha: Float? = null,
): BorderStroke {
    val chromaticTint = MaterialTheme.colorScheme.secondary
    return remember(isDark, width, highlightAlpha, chromaticTint) {
        val topAlpha = highlightAlpha ?: if (isDark) 0.60f else 0.98f
        val midClearAlpha = if (isDark) 0.07f else 0.26f
        val chromaticAlpha = if (isDark) 0.22f else 0.16f
        val bottomAlpha = if (isDark) 0.30f else 0.72f

        BorderStroke(
            width = width,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color.White.copy(alpha = midClearAlpha),
                    chromaticTint.copy(alpha = chromaticAlpha),
                    Color.White.copy(alpha = bottomAlpha),
                ),
            ),
        )
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    fillAlpha: Float? = null,
    borderWidth: Dp = 0.9.dp,
    shadowElevation: Dp = 0.dp,
    preferContentBackdrop: Boolean = false,
    underlyingLuminanceHint: Float? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    if (LocalLiquidGlass26Enabled.current) {
        val previewElevation = if (shadowElevation > 0.dp) shadowElevation else 12.dp
        val previewBorderWidth = if (borderWidth < 1.dp) 1.dp else borderWidth
        LiquidGlass26Surface(
            modifier = modifier,
            shape = shape,
            tint = tint,
            fillAlpha = fillAlpha,
            borderWidth = previewBorderWidth,
            shadowElevation = previewElevation,
            preferContentBackdrop = preferContentBackdrop,
            underlyingLuminanceHint = underlyingLuminanceHint,
            onClick = onClick,
            content = content,
        )
        return
    }
    val isDark = isSystemInDarkTheme()
    val resolvedFillAlpha = fillAlpha ?: if (isDark) 0.30f else 0.38f
    val topGlossAlpha = if (isDark) 0.20f else 0.44f
    val midGlossAlpha = if (isDark) 0.02f else 0.08f
    val bottomRimGlowAlpha = if (isDark) 0.10f else 0.22f
    val shadowColor = remember(isDark) {
        if (isDark) {
            Color.Black.copy(alpha = 0.38f)
        } else {
            Color(0xFF1A2233).copy(alpha = 0.09f)
        }
    }
    val glassBorder = liquidGlassBorder(isDark = isDark, width = borderWidth)

    val elevationModifier = if (shadowElevation > 0.dp) {
        Modifier.shadow(
            elevation = shadowElevation,
            shape = shape,
            clip = false,
            ambientColor = shadowColor,
            spotColor = shadowColor,
        )
    } else {
        Modifier
    }

    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .then(elevationModifier)
            .then(clickModifier)
            .background(tint.copy(alpha = resolvedFillAlpha), shape)
            .drawWithCache {
                val diagonalSheen = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = topGlossAlpha),
                        Color.White.copy(alpha = midGlossAlpha),
                        Color.White.copy(alpha = bottomRimGlowAlpha),
                    ),
                )
                val meniscusCenter = Offset(size.width * 0.12f, 0f)
                val meniscusRadius = (size.width * 0.54f).coerceAtLeast(1f)
                val meniscusBrush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.18f else 0.42f),
                        Color.Transparent,
                    ),
                    center = meniscusCenter,
                    radius = meniscusRadius,
                )
                val topLipBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.24f else 0.58f),
                        Color.White.copy(alpha = if (isDark) 0.05f else 0.12f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = (size.height * 0.14f).coerceAtLeast(14f),
                )
                val bottomShadeBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        if (isDark) {
                            Color.Black.copy(alpha = 0.16f)
                        } else {
                            Color(0xFF1F2A3C).copy(alpha = 0.04f)
                        },
                    ),
                    startY = (size.height * 0.78f).coerceAtLeast(0f),
                    endY = size.height,
                )

                onDrawBehind {
                    drawRect(brush = diagonalSheen)
                    drawCircle(brush = meniscusBrush, radius = meniscusRadius, center = meniscusCenter)
                    drawRect(brush = topLipBrush)
                    drawRect(brush = bottomShadeBrush)
                }
            }
            .border(glassBorder, shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun LiquidGlassWell(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    tint: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    LiquidGlassSurface(
        modifier = modifier,
        shape = shape,
        tint = tint,
        contentColor = contentColor,
        fillAlpha = if (isDark) 0.22f else 0.28f,
        borderWidth = 0.75.dp,
        shadowElevation = 0.dp,
        content = content,
    )
}

@Composable
fun LiquidGlassIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.surfaceContainer,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
) {
    val isDark = isSystemInDarkTheme()
    LiquidGlassSurface(
        modifier = modifier.size(size),
        shape = CircleShape,
        tint = tint,
        contentColor = iconTint,
        fillAlpha = if (isDark) 0.44f else 0.50f,
        borderWidth = 0.85.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    glassOverlay: Boolean = true,
    underlyingLuminanceHint: Float? = null,
) {
    val ios26Preview = LocalLiquidGlass26Enabled.current
    if (ios26Preview && glassOverlay) {
        val effectiveFill = containerColor.alpha.coerceIn(0.20f, 0.44f)
        val adaptive = resolveAdaptiveGlassPalette(
            baseScheme = MaterialTheme.colorScheme,
            glassTint = containerColor.copy(alpha = 1f),
            fillAlpha = effectiveFill,
            underlyingLuminance = underlyingLuminanceHint,
        )
        val pillTint = if (containerColor.alpha < 0.9f) {
            containerColor.copy(alpha = 1f)
        } else {
            containerColor
        }
        LiquidGlass26Surface(
            modifier = modifier,
            shape = RoundedCornerShape(50.dp),
            tint = pillTint,
            fillAlpha = effectiveFill,
            borderWidth = 1.dp,
            shadowElevation = 6.dp,
            blurRadiusPx = 21f,
            underlyingLuminanceHint = underlyingLuminanceHint,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = adaptive.primaryInk,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = adaptive.primaryInk,
                    maxLines = 1,
                )
            }
        }
        return
    }

    val isDark = isSystemInDarkTheme()
    val border = remember(isDark, glassOverlay) {
        if (glassOverlay) {
            BorderStroke(
                width = 0.8.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.56f else 0.94f),
                        Color.White.copy(alpha = if (isDark) 0.12f else 0.34f),
                        Color.White.copy(alpha = if (isDark) 0.28f else 0.62f),
                    ),
                ),
            )
        } else {
            null
        }
    }
    val topGlossBrush = remember(isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.18f else 0.42f),
                Color.Transparent,
            ),
        )
    }

    val pillShape = RoundedCornerShape(50.dp)
    Surface(
        modifier = modifier,
        shape = pillShape,
        color = if (glassOverlay) containerColor.copy(alpha = containerColor.alpha.coerceAtMost(0.56f)) else containerColor,
        contentColor = contentColor,
        border = border,
    ) {
        Box(
            modifier = if (glassOverlay) {
                Modifier.background(topGlossBrush)
            } else {
                Modifier
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun BannerArtwork(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(drawableRes),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier.fillMaxSize(),
    )
}

fun formatCountdown(targetMillis: Long, nowMillis: Long): String {
    val diffMinutes = ((targetMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
    val hours = diffMinutes / 60L
    val minutes = diffMinutes % 60L
    return when {
        diffMinutes == 0L -> "agora"
        hours == 0L -> "${minutes}min"
        minutes == 0L -> "${hours}h"
        else -> "${hours}h ${minutes}min"
    }
}

private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")
private val ANDARAI_TIMEZONE: TimeZone = TimeZone.getTimeZone("America/Bahia")

private val DATE_TIME_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("dd MMM • HH:mm", PT_BR_LOCALE)
}
private val DAY_MONTH_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("dd/MM", PT_BR_LOCALE)
}
private val CLOCK_TIME_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("HH:mm", PT_BR_LOCALE)
}
private val ANDARAI_CLOCK_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("HH:mm:ss", PT_BR_LOCALE).apply {
        timeZone = ANDARAI_TIMEZONE
    }
}

fun formatDateTimePtBr(timestampMillis: Long): String {
    return DATE_TIME_FORMATTER.get()!!.format(Date(timestampMillis))
}

fun formatDayMonthPtBr(timestampMillis: Long): String {
    return DAY_MONTH_FORMATTER.get()!!.format(Date(timestampMillis))
}

fun formatClockTime(timestampMillis: Long): String {
    return CLOCK_TIME_FORMATTER.get()!!.format(Date(timestampMillis))
}

@Immutable
data class AndaraiClockParts(
    val hourMinute: String,
    val seconds: String,
    val fullTime: String,
    val period: String,
)

fun formatAndaraiClockParts(timestampMillis: Long): AndaraiClockParts {
    val full = ANDARAI_CLOCK_FORMATTER.get()!!.format(Date(timestampMillis))
    val hour24 = full.substring(0, 2).toIntOrNull() ?: 0
    return AndaraiClockParts(
        hourMinute = full.substring(0, 5),
        seconds = full.substring(6, 8),
        fullTime = full,
        period = if (hour24 < 12) "AM" else "PM",
    )
}

@Composable
fun AndaraiDigitalClock(
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                currentMillis = now
                val sleepMs = (1_000L - (now % 1_000L)).coerceIn(50L, 1_000L)
                delay(sleepMs)
            }
        }
    }

    val parts = remember(currentMillis / 1_000L) { formatAndaraiClockParts(currentMillis) }
    val clockDescription = stringResource(R.string.home_clock_cd, "${parts.fullTime} ${parts.period}")
    val pulseTransition = rememberInfiniteTransition(label = "andarai_clock_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dot_alpha",
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .testTag("andarai_digital_clock")
            .semantics(mergeDescendants = true) {
                contentDescription = clockDescription
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary),
                )
                Text(
                    text = stringResource(R.string.home_clock_location),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = parts.hourMinute,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        letterSpacing = 0.6.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = parts.seconds,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        maxLines = 1,
                    )
                }
                Text(
                    text = parts.period,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        letterSpacing = 0.3.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(bottom = 1.dp)
                        .testTag("andarai_clock_period"),
                    maxLines = 1,
                )
            }
        }
    }
}
