package com.you.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaController
import com.you.music.data.LyricLine
import com.you.music.data.LyricsRepository
import com.you.music.data.LyricsResult
import com.you.music.data.tr
import com.you.music.ui.theme.neon

@Composable
fun LyricsView(
    state: UiPlayerState,
    controller: MediaController?,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    var loading by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<LyricsResult?>(null) }

    LaunchedEffect(state.title, state.artist) {
        if (state.title.isBlank()) return@LaunchedEffect
        loading = true
        result = null
        result = LyricsRepository.fetch(ctx, state.title, state.artist, state.duration / 1000)
        loading = false
    }

    Box(
        modifier = modifier
            .glassSurface(corner = 26.dp, strong = false, accentBorder = true),
        contentAlignment = Alignment.Center
    ) {
        val r = result
        when {
            loading -> LyricsShimmerSkeleton()
            r == null -> Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    n.accentStart.copy(alpha = 0.25f),
                                    n.accentEnd.copy(alpha = 0.20f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = n.accentEnd,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = tr("No lyrics found", "Lyrics nahi mile"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tr(
                        "Lyrics aren't available for this track yet, or you're offline.",
                        "Is gaane ke lyrics available nahi hain, ya internet band hai."
                    ),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            r.synced.isNotEmpty() -> SyncedLyrics(r.synced, state, controller)
            else -> PlainLyrics(r.plain)
        }
    }
}

@Composable
private fun LyricsShimmerSkeleton() {
    val widths = listOf(0.75f, 0.58f, 0.88f, 0.66f, 0.82f, 0.52f, 0.72f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        widths.forEachIndexed { idx, frac ->
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(if (idx == 2) 26.dp else 18.dp),
                corner = 10.dp
            )
        }
    }
}

@Composable
private fun PlainLyrics(plain: String) {
    val n = MaterialTheme.neon
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 20.dp)
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(n.glassFill)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = tr("Unsynced lyrics", "Plain lyrics"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = plain,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
        )
    }
}

@Composable
private fun SyncedLyrics(
    lines: List<LyricLine>,
    state: UiPlayerState,
    controller: MediaController?
) {
    val n = MaterialTheme.neon
    val listState = rememberLazyListState()
    val active = lines.indexOfLast { it.timeMs <= state.position + 220 }

    LaunchedEffect(active) {
        if (active >= 0 && !listState.isScrollInProgress) {
            listState.animateScrollToItem((active - 2).coerceAtLeast(0))
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 28.dp, bottom = 52.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(lines) { i, line ->
                val isActive = i == active
                val isPast = active >= 0 && i < active

                val scale by animateFloatAsState(
                    targetValue = if (isActive) 1.04f else 0.95f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "lyricScale"
                )
                val targetColor = when {
                    isActive -> if (n.isDark) Color.White else MaterialTheme.colorScheme.onSurface
                    isPast -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.48f)
                }
                val textColor by animateColorAsState(
                    targetValue = targetColor,
                    animationSpec = tween(260),
                    label = "lyricColor"
                )

                val lineShape = RoundedCornerShape(16.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(lineShape)
                        .then(
                            if (isActive) {
                                Modifier.background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            n.accentStart.copy(alpha = if (n.isDark) 0.24f else 0.16f),
                                            n.accentEnd.copy(alpha = if (n.isDark) 0.14f else 0.10f),
                                            Color.Transparent
                                        )
                                    ),
                                    lineShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable { controller?.seekTo(line.timeMs) }
                        .padding(horizontal = 14.dp, vertical = if (isActive) 11.dp else 7.dp)
                ) {
                    Text(
                        text = line.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (isActive) 21.sp else 17.sp,
                            lineHeight = if (isActive) 28.sp else 23.sp,
                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = textColor
                    )
                }
            }
        }

        // Subtle bottom hint badge
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            n.surfaceDeep.copy(alpha = if (n.isDark) 0.85f else 0.72f)
                        )
                    )
                )
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tr("Tap any line to seek", "Kisi bhi line par tap karke seek karo"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
            )
        }
    }
}
