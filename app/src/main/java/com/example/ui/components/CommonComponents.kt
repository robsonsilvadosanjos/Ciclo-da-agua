package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
    val baseColor = MaterialTheme.colorScheme.background
    val warmGlow = MaterialTheme.colorScheme.primary
    val waterGlow = MaterialTheme.colorScheme.secondary
    val mistGlow = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Gentle atmospheric wash so glass panes always have depth to refract
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = if (isDark) 0.08f else 0.05f),
                        Color.Transparent,
                        waterGlow.copy(alpha = if (isDark) 0.11f else 0.07f),
                    ),
                ),
            )

            // Upper-left warm sunrise refraction orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        warmGlow.copy(alpha = if (isDark) 0.28f else 0.22f),
                        warmGlow.copy(alpha = if (isDark) 0.10f else 0.07f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.14f, h * 0.11f),
                    radius = w * 0.82f,
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.14f, h * 0.11f),
            )

            // Mid-right aquatic twilight refraction orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        waterGlow.copy(alpha = if (isDark) 0.32f else 0.22f),
                        waterGlow.copy(alpha = if (isDark) 0.11f else 0.08f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.90f, h * 0.43f),
                    radius = w * 0.88f,
                ),
                radius = w * 0.88f,
                center = Offset(w * 0.90f, h * 0.43f),
            )

            // Mid-left cool water mist pool
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        mistGlow.copy(alpha = if (isDark) 0.22f else 0.17f),
                        mistGlow.copy(alpha = if (isDark) 0.07f else 0.05f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.16f, h * 0.68f),
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.16f, h * 0.68f),
            )

            // Bottom-right soft dusk reflection under navigation dock
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        waterGlow.copy(alpha = if (isDark) 0.24f else 0.18f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.76f, h * 0.92f),
                    radius = w * 0.78f,
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.76f, h * 0.92f),
            )
        }

        content()
    }
}

@Composable
fun liquidGlassBorder(
    isDark: Boolean = isSystemInDarkTheme(),
    width: Dp = 1.25.dp,
    highlightAlpha: Float? = null,
): BorderStroke {
    val topAlpha = highlightAlpha ?: if (isDark) 0.38f else 0.96f
    val bottomAlpha = if (isDark) 0.18f else 0.56f
    val chromaticTint = MaterialTheme.colorScheme.secondary

    // Multi-stop Fresnel rim: strong top-left glint, soft refracted center, subtle bottom-right counter-glint
    return BorderStroke(
        width = width,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = topAlpha),
                chromaticTint.copy(alpha = if (isDark) 0.18f else 0.18f),
                Color.White.copy(alpha = bottomAlpha),
            ),
        ),
    )
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    fillAlpha: Float? = null,
    borderWidth: Dp = 1.25.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    val resolvedFillAlpha = fillAlpha ?: if (isDark) 0.44f else 0.46f
    val topGlossAlpha = if (isDark) 0.16f else 0.58f
    val midGlossAlpha = if (isDark) 0.03f else 0.14f
    val bottomRimGlowAlpha = if (isDark) 0.08f else 0.24f
    val glassBorder = liquidGlassBorder(isDark = isDark, width = borderWidth)

    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .then(clickModifier)
            .background(tint.copy(alpha = resolvedFillAlpha), shape)
            .drawBehind {
                // Curved glossy liquid refraction sheen across diagonal pane
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = topGlossAlpha),
                            Color.White.copy(alpha = midGlossAlpha),
                            Color.White.copy(alpha = bottomRimGlowAlpha),
                        ),
                    ),
                )
                // Soft upper-left curved meniscus specular bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.14f else 0.46f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.14f, 0f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.14f, 0f),
                )
                // Subtle top inner glass lip highlight
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.15f else 0.52f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.22f).coerceAtLeast(18f),
                    ),
                )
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
        fillAlpha = if (isDark) 0.34f else 0.36f,
        borderWidth = 0.9.dp,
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
        fillAlpha = if (isDark) 0.54f else 0.58f,
        borderWidth = 1.dp,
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
) {
    val isDark = isSystemInDarkTheme()
    val border = if (glassOverlay) {
        BorderStroke(
            width = 0.9.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
                    Color.White.copy(alpha = if (isDark) 0.14f else 0.42f),
                ),
            ),
        )
    } else {
        null
    }

    val pillShape = RoundedCornerShape(50.dp)
    Surface(
        modifier = modifier,
        shape = pillShape,
        color = if (glassOverlay) containerColor.copy(alpha = containerColor.alpha.coerceAtMost(0.68f)) else containerColor,
        contentColor = contentColor,
        border = border,
    ) {
        Box(
            modifier = if (glassOverlay) {
                Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.12f else 0.34f),
                            Color.Transparent,
                        ),
                    ),
                )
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
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    Box(modifier = modifier) {
        AsyncImage(
            model = drawableRes,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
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

fun formatDateTimePtBr(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("pt-BR"))
    return formatter.format(Date(timestampMillis))
}

fun formatClockTime(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
    return formatter.format(Date(timestampMillis))
}

data class AndaraiClockParts(
    val hourMinute: String,
    val seconds: String,
    val fullTime: String,
)

private val ANDARAI_TIMEZONE: TimeZone = TimeZone.getTimeZone("America/Bahia")

fun formatAndaraiClockParts(timestampMillis: Long): AndaraiClockParts {
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("pt-BR")).apply {
        timeZone = ANDARAI_TIMEZONE
    }
    val full = formatter.format(Date(timestampMillis))
    return AndaraiClockParts(
        hourMinute = full.substring(0, 5),
        seconds = full.substring(6, 8),
        fullTime = full,
    )
}

@Composable
fun AndaraiDigitalClock(
    modifier: Modifier = Modifier,
) {
    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            currentMillis = now
            val sleepMs = (1_000L - (now % 1_000L)).coerceIn(50L, 1_000L)
            delay(sleepMs)
        }
    }

    val parts = formatAndaraiClockParts(currentMillis)
    val clockDescription = stringResource(R.string.home_clock_cd, parts.fullTime)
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
                        .alpha(dotAlpha)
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
            }
        }
    }
}
