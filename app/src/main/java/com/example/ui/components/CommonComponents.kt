package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
