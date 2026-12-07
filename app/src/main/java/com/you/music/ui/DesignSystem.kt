package com.you.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.you.music.ui.theme.neon

/** High-contrast foreground color for elements sitting directly on the neon gradient */
@Composable
fun neonOnAccent(): Color {
    val n = MaterialTheme.neon
    val avgLum = (n.accentStart.luminance() + n.accentEnd.luminance()) / 2f
    return if (avgLum > 0.56f) Color(0xFF0A0A14) else Color.White
}

@Composable
fun neonGradientBrush(): Brush {
    val n = MaterialTheme.neon
    return Brush.horizontalGradient(listOf(n.accentStart, n.accentEnd))
}

/**
 * Full-screen atmospheric Neon Dark Glass backdrop.
 * Shifts smoothly with album art / preset colors at 60fps on Android 8+.
 */
@Composable
fun NeonBackdrop(
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    val n = MaterialTheme.neon
    Box(
        modifier
            .fillMaxSize()
            .background(n.surfaceDeep)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val topAlpha = (if (n.isAmoled) 0.24f else if (n.isDark) 0.42f else 0.55f) * intensity
            val botAlpha = (if (n.isAmoled) 0.18f else if (n.isDark) 0.34f else 0.45f) * intensity
            val accentAlpha = (if (n.isAmoled) 0.12f else if (n.isDark) 0.20f else 0.18f) * intensity

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        n.ambientTop.copy(alpha = topAlpha.coerceIn(0f, 1f)),
                        n.accentStart.copy(alpha = accentAlpha.coerceIn(0f, 1f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.10f),
                    radius = (maxOf(w, h) * 0.72f).coerceAtLeast(1f)
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        n.ambientBottom.copy(alpha = botAlpha.coerceIn(0f, 1f)),
                        n.accentEnd.copy(alpha = (accentAlpha * 0.85f).coerceIn(0f, 1f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f, h * 0.78f),
                    radius = (maxOf(w, h) * 0.68f).coerceAtLeast(1f)
                )
            )
        }
        content()
    }
}

/** Frosted dark-glass card modifier with luminous hairline gradient border */
@Composable
fun Modifier.glassSurface(
    corner: Dp = 20.dp,
    strong: Boolean = false,
    accentBorder: Boolean = false
): Modifier {
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(corner)
    val fillBrush = if (strong) {
        Brush.verticalGradient(
            listOf(
                n.glassFillStrong,
                n.glassFillStrong.copy(alpha = (n.glassFillStrong.alpha * 0.94f).coerceIn(0f, 1f))
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                n.glassFill,
                n.glassFill.copy(alpha = (n.glassFill.alpha * 0.55f).coerceIn(0f, 1f))
            )
        )
    }
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(
            listOf(
                n.accentStart.copy(alpha = 0.75f),
                n.accentEnd.copy(alpha = 0.55f)
            )
        )
    } else {
        Brush.verticalGradient(listOf(n.glassBorder, n.glassBorderSoft))
    }

    return this
        .clip(shape)
        .background(fillBrush, shape)
        .border(1.dp, borderBrush, shape)
}

/** Sleek rounded neon pill chip */
@Composable
fun NeonChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val n = MaterialTheme.neon
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chipScale"
    )
    val onAccent = neonOnAccent()
    val contentColor by animateColorAsState(
        targetValue = if (selected) onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "chipText"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(neonGradientBrush(), shape)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
                } else {
                    Modifier
                        .background(n.glassFill, shape)
                        .border(1.dp, n.glassBorderSoft, shape)
                }
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}

/** Glowing gradient pill CTA button with tactile spring bounce */
@Composable
fun NeonGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "btnScale"
    )
    val fg = neonOnAccent()
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(neonGradientBrush(), shape)
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

/** Circular frosted glass icon button */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    accented: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val n = MaterialTheme.neon
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "iconBtnScale"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .then(
                if (accented) {
                    Modifier
                        .background(neonGradientBrush(), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                } else {
                    Modifier
                        .background(n.glassFill, CircleShape)
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(n.glassBorder, n.glassBorderSoft)),
                            CircleShape
                        )
                }
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** Animated dark-glass shimmer skeleton placeholder */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    corner: Dp = 14.dp
) {
    val n = MaterialTheme.neon
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerShift"
    )
    val base = if (n.isDark) Color(0x16FFFFFF) else Color(0x14000000)
    val highlight = if (n.isDark) Color(0x2EFFFFFF) else Color(0x28FFFFFF)
    val shape = RoundedCornerShape(corner)

    Box(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(shift * 420f, 0f),
                    end = Offset((shift + 1f) * 420f, 180f)
                ),
                shape
            )
    )
}

/** 3-bar dancing neon audio equalizer */
@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 3
) {
    val n = MaterialTheme.neon
    val transition = rememberInfiniteTransition(label = "eq")
    val f0 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(460, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "eq0"
    )
    val f1 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(
            tween(540, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "eq1"
    )
    val f2 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            tween(390, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "eq2"
    )
    val levels = listOf(f0, f1, f2)
    val brush = Brush.verticalGradient(listOf(n.accentEnd, n.accentStart))

    Canvas(modifier.size(width = 16.dp, height = 14.dp)) {
        val count = barCount.coerceIn(1, 3)
        val gap = size.width * 0.16f
        val barW = (size.width - gap * (count - 1)) / count
        for (i in 0 until count) {
            val hFrac = if (isPlaying) levels[i % levels.size] else 0.26f
            val barH = (size.height * hFrac).coerceAtLeast(barW)
            val x = i * (barW + gap)
            val y = size.height - barH
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

/** Signature "LuxePlay" wordmark ("Luxe" crisp foreground + "Play" accent gradient) */
@Composable
fun NeonBrandTitle(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp
) {
    val n = MaterialTheme.neon
    val text = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.ExtraBold
            )
        ) {
            append("Luxe")
        }
        withStyle(
            SpanStyle(
                brush = Brush.horizontalGradient(listOf(n.accentStart, n.accentEnd)),
                fontWeight = FontWeight.ExtraBold
            )
        ) {
            append("Play")
        }
    }
    Text(
        text = text,
        fontSize = fontSize,
        letterSpacing = (-0.5).sp,
        modifier = modifier
    )
}
