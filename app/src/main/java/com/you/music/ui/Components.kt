package com.you.music.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.you.music.data.Song
import com.you.music.ui.theme.neon
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun Art(url: String?, modifier: Modifier, corner: Dp) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(corner)
    val model = remember(url) {
        ImageRequest.Builder(ctx)
            .data(url)
            .crossfade(320)
            .build()
    }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(0.75.dp, n.glassBorderSoft, shape)
    )
}

@Composable
fun TrackRow(
    song: Song,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(song.thumb, Modifier.size(52.dp), 12.dp)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                song.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Play next") },
                    onClick = { menu = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Add to queue") },
                    onClick = { menu = false; onAddToQueue() }
                )
            }
        }
    }
}

/**
 * Floating Neon Dark Glass MiniPlayer:
 * - Swipe left/right to skip next/previous
 * - Marquee scrolling title
 * - Dancing neon equalizer badge & glowing gradient progress line
 */
@Composable
fun MiniPlayer(
    state: UiPlayerState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit = {}
) {
    val n = MaterialTheme.neon
    val progress =
        if (state.duration > 0) (state.position.toFloat() / state.duration).coerceIn(0f, 1f) else 0f

    val latestNext by rememberUpdatedState(onNext)
    val latestPrev by rememberUpdatedState(onPrev)
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val slideOffset by animateFloatAsState(
        targetValue = if (dragging) dragX.coerceIn(-120f, 120f) * 0.26f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "miniSwipe"
    )

    val shape = RoundedCornerShape(22.dp)
    val cardBrush = Brush.horizontalGradient(
        listOf(
            n.glassFillStrong,
            n.accentStart.copy(alpha = if (n.isDark) 0.16f else 0.10f),
            n.glassFillStrong
        )
    )
    val borderBrush = Brush.linearGradient(
        listOf(
            n.accentStart.copy(alpha = 0.50f),
            n.glassBorderSoft,
            n.accentEnd.copy(alpha = 0.42f)
        )
    )

    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .graphicsLayer { translationX = slideOffset }
            .clip(shape)
            .background(n.surfaceDeep.copy(alpha = if (n.isDark) 0.86f else 0.92f), shape)
            .background(cardBrush, shape)
            .border(1.dp, borderBrush, shape)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        dragX = 0f
                    },
                    onDragCancel = {
                        dragging = false
                        dragX = 0f
                    },
                    onDragEnd = {
                        when {
                            dragX < -65f -> latestNext()
                            dragX > 65f -> latestPrev()
                        }
                        dragging = false
                        dragX = 0f
                    },
                    onHorizontalDrag = { _, amount ->
                        dragX += amount
                    }
                )
            }
            .clickable(onClick = onOpen)
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(46.dp)) {
                    Art(state.artwork, Modifier.size(46.dp), 12.dp)
                    if (state.isPlaying) {
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.68f))
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                        ) {
                            EqualizerBars(
                                isPlaying = true,
                                modifier = Modifier.size(width = 12.dp, height = 10.dp)
                            )
                        }
                    }
                }

                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = state.title.ifBlank { "Now Playing" },
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = state.artist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val onAccent = neonOnAccent()
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(neonGradientBrush(), CircleShape)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = onAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (state.buffering) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = n.accentEnd,
                    trackColor = n.glassBorderSoft
                )
            } else {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                ) {
                    drawRect(color = n.glassBorderSoft)
                    val filledW = (size.width * progress).coerceIn(0f, size.width)
                    if (filledW > 0f) {
                        drawRect(
                            brush = Brush.horizontalGradient(listOf(n.accentStart, n.accentEnd)),
                            size = androidx.compose.ui.geometry.Size(filledW, size.height)
                        )
                    }
                }
            }
        }
    }
}

/** Upgraded Glowing Neon Gradient WavySeekbar */
@Composable
fun WavySeekbar(
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val n = MaterialTheme.neon
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val latestOnSeek by rememberUpdatedState(onSeek)
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = (drag ?: progress).coerceIn(0f, 1f)

    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "phase"
    )
    val amp by animateFloatAsState(
        targetValue = if (isPlaying && drag == null) 4.5f else 0f,
        animationSpec = tween(300),
        label = "amp"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (drag != null) 1.3f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "thumbScale"
    )

    Canvas(
        modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { latestOnSeek((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        drag?.let(latestOnSeek)
                        drag = null
                    },
                    onDragCancel = { drag = null },
                    onHorizontalDrag = { change, _ ->
                        drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                )
            }
    ) {
        val midY = size.height / 2f
        val endX = size.width * shown
        val wave = 22.dp.toPx()
        val a = amp.dp.toPx()
        val stroke = 4.dp.toPx()
        val glowStroke = 10.dp.toPx()

        fun yAt(x: Float) = midY + a * sin(x / wave * 2f * PI.toFloat() - phase)

        drawLine(
            color = trackColor,
            start = Offset(endX, midY),
            end = Offset(size.width, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )

        val path = Path()
        path.moveTo(0f, yAt(0f))
        var x = 0f
        while (x <= endX) {
            path.lineTo(x, yAt(x))
            x += 3f
        }
        path.lineTo(endX, yAt(endX))

        val waveBrush = Brush.horizontalGradient(
            colors = listOf(n.accentStart, n.accentEnd),
            startX = 0f,
            endX = size.width.coerceAtLeast(1f)
        )
        val glowBrush = Brush.horizontalGradient(
            colors = listOf(n.accentStart.copy(alpha = 0.28f), n.accentEnd.copy(alpha = 0.28f)),
            startX = 0f,
            endX = size.width.coerceAtLeast(1f)
        )

        drawPath(path, glowBrush, style = Stroke(width = glowStroke, cap = StrokeCap.Round))
        drawPath(path, waveBrush, style = Stroke(width = stroke, cap = StrokeCap.Round))

        val thumbCenter = Offset(endX, yAt(endX))
        drawCircle(
            color = n.accentEnd.copy(alpha = 0.30f),
            radius = 12.dp.toPx() * thumbScale,
            center = thumbCenter
        )
        drawCircle(
            brush = waveBrush,
            radius = 6.5.dp.toPx() * thumbScale,
            center = thumbCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = 2.5.dp.toPx() * thumbScale,
            center = thumbCenter
        )
    }
}
