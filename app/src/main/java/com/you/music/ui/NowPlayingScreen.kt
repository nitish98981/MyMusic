package com.you.music.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import com.you.music.data.AudioTrackOption
import com.you.music.data.AudioTrackPref
import com.you.music.data.Downloads
import com.you.music.data.Likes
import com.you.music.data.MusicRepository
import com.you.music.data.PlaybackMode
import com.you.music.data.Playlists
import com.you.music.data.Privacy
import com.you.music.data.Song
import com.you.music.data.UiText
import com.you.music.data.VideoQuality
import com.you.music.data.tr
import com.you.music.playback.SleepTimer
import com.you.music.ui.theme.neon
import kotlinx.coroutines.delay

private fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

private fun String.bigArt(): String =
    replace(Regex("=w\\d+-h\\d+"), "=w800-h800")

private fun qualityLabel(q: Int): String = if (q == 0) "Auto" else "${q}p"

internal fun formatQualityOption(height: Int): String =
    if (height >= 720) "${height}p HD" else "${height}p"

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Sleek YouTube-style thin glowing scrub bar (shared by NowPlaying fullscreen & WatchScreen) */
@Composable
internal fun NeonVideoScrubBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    onScrubChange: ((Float?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val n = MaterialTheme.neon
    val latestSeek by rememberUpdatedState(onSeek)
    val latestScrub by rememberUpdatedState(onScrubChange)
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = (drag ?: progress).coerceIn(0f, 1f)
    val dragging = drag != null

    val trackH by animateFloatAsState(if (dragging) 6f else 4f, label = "scrubH")
    val thumbR by animateFloatAsState(if (dragging) 8.5f else 6f, label = "scrubR")

    Canvas(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val f = (off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    latestSeek(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off ->
                        val f = (off.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        drag = f
                        latestScrub?.invoke(f)
                    },
                    onDragEnd = {
                        drag?.let(latestSeek)
                        drag = null
                        latestScrub?.invoke(null)
                    },
                    onDragCancel = {
                        drag = null
                        latestScrub?.invoke(null)
                    },
                    onHorizontalDrag = { change, _ ->
                        val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        drag = f
                        latestScrub?.invoke(f)
                    }
                )
            }
    ) {
        val midY = size.height / 2f
        val endX = size.width * shown
        val strokePx = trackH.dp.toPx()

        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )

        val brush = Brush.horizontalGradient(
            colors = listOf(n.accentStart, n.accentEnd),
            startX = 0f,
            endX = size.width.coerceAtLeast(1f)
        )
        if (endX > 0f) {
            drawLine(
                brush = brush,
                start = Offset(0f, midY),
                end = Offset(endX, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        drawCircle(
            color = n.accentEnd.copy(alpha = 0.35f),
            radius = (thumbR + 4f).dp.toPx(),
            center = Offset(endX, midY)
        )
        drawCircle(
            brush = brush,
            radius = thumbR.dp.toPx(),
            center = Offset(endX, midY)
        )
        drawCircle(
            color = Color.White,
            radius = (thumbR * 0.42f).dp.toPx(),
            center = Offset(endX, midY)
        )
    }
}

/** Shared Multi-Language Audio Track Picker Dialog */
@Composable
internal fun AudioTrackDialog(
    tracks: List<AudioTrackOption>,
    selectedId: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val n = MaterialTheme.neon
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = n.accentEnd)
                Spacer(Modifier.width(8.dp))
                Text(tr("Audio language", "Audio language"))
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
            ) {
                item {
                    val isAuto = selectedId == null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(null) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Default / Original", "Default / Original"),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isAuto) FontWeight.Bold else FontWeight.Normal,
                            color = if (isAuto) n.accentEnd else MaterialTheme.colorScheme.onSurface
                        )
                        if (isAuto) Text("✓", color = n.accentEnd, fontWeight = FontWeight.Bold)
                    }
                }
                itemsIndexed(tracks) { _, track ->
                    val chosen = selectedId == track.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(track.id) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = track.label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                            color = if (chosen) n.accentEnd else MaterialTheme.colorScheme.onSurface
                        )
                        if (chosen) Text("✓", color = n.accentEnd, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Close", "Band karo")) }
        }
    )
}

@Composable
fun NowPlayingScreen(
    state: UiPlayerState,
    controller: MediaController?,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon

    var showLyrics by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showQuality by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var quality by remember { mutableIntStateOf(VideoQuality.get(ctx)) }
    var audioTracks by remember { mutableStateOf<List<AudioTrackOption>>(emptyList()) }

    val selectedTrackPair by AudioTrackPref.selected.collectAsState()
    val activeAudioId = selectedTrackPair?.takeIf { it.first == state.mediaId }?.second

    LaunchedEffect(state.mediaId) {
        audioTracks = if (state.mediaId.isNotEmpty()) {
            MusicRepository.audioTracks(state.mediaId)
        } else {
            emptyList()
        }
    }

    var dismissDragY by remember { mutableFloatStateOf(0f) }
    var dismissing by remember { mutableStateOf(false) }
    val dismissOffset by animateFloatAsState(
        targetValue = if (dismissing) dismissDragY.coerceAtLeast(0f) * 0.45f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dismissY"
    )
    val latestClose by rememberUpdatedState(onClose)

    BackHandler(enabled = showQueue) { showQueue = false }
    BackHandler(enabled = showLyrics) { showLyrics = false }
    BackHandler(enabled = fullscreen) { fullscreen = false }

    val videoMode by PlaybackMode.video.collectAsState()
    val downloaded by Downloads.downloads.collectAsState()
    val progressMap by Downloads.progress.collectAsState()
    val likedList by Likes.liked.collectAsState()
    val playlists by Playlists.all.collectAsState()
    val sleepEndAt by SleepTimer.endAt.collectAsState()

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepEndAt) {
        while (sleepEndAt != 0L) {
            nowMs = System.currentTimeMillis()
            delay(15_000)
        }
    }
    val sleepMinutesLeft =
        if (sleepEndAt == 0L) 0L else ((sleepEndAt - nowMs) / 60_000L + 1).coerceAtLeast(1L)

    LaunchedEffect(videoMode) {
        if (!videoMode) fullscreen = false
    }

    // Properly restore Portrait & system bars unconditionally whenever leaving fullscreen
    val activity = remember(ctx) { ctx.findActivity() }
    DisposableEffect(fullscreen) {
        val act = activity
        val window = act?.window
        if (!fullscreen) {
            if (act != null && window != null) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            return@DisposableEffect onDispose { }
        }
        if (act != null && window != null) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val insets = WindowCompat.getInsetsController(window, window.decorView)
            insets.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (act != null && window != null) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(state.error) {
        if (state.error != null && videoMode) {
            if (VideoQuality.get(ctx) > 0) {
                VideoQuality.set(ctx, 0)
                quality = 0
                PlaybackMode.reload(controller)
                Toast.makeText(
                    ctx,
                    UiText.pick(
                        "HD stream unavailable, switched to Auto quality",
                        "HD video nahi chala, Auto quality par wapas"
                    ),
                    Toast.LENGTH_LONG
                ).show()
            } else {
                PlaybackMode.set(controller, false)
                Toast.makeText(
                    ctx,
                    UiText.pick(
                        "No video stream found, switched to Song mode",
                        "Is gaane ka video nahi mila, Song mode me chala diya"
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
            state.error = null
        }
    }

    val progress =
        if (state.duration > 0) (state.position.toFloat() / state.duration).coerceIn(0f, 1f) else 0f
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    val active = n.accentEnd

    val mediaId = state.mediaId.takeIf { it.isNotEmpty() }
    val currentSong = mediaId?.let { Song(state.title, state.artist, it, state.artwork) }
    val isLiked = mediaId != null && likedList.any { it.url == mediaId }
    val isDownloaded = mediaId != null && downloaded.any { it.url == mediaId }
    val downloadProg = mediaId?.let { progressMap[it] }

    if (fullscreen) {
        FullscreenVideo(state, controller, onExit = { fullscreen = false })
    } else {
        NeonBackdrop(intensity = 1.45f) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .graphicsLayer { translationY = dismissOffset }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    dismissing = true
                                    dismissDragY = 0f
                                },
                                onDragCancel = {
                                    dismissing = false
                                    dismissDragY = 0f
                                },
                                onDragEnd = {
                                    if (dismissDragY > 110f) latestClose()
                                    dismissing = false
                                    dismissDragY = 0f
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    dismissDragY = (dismissDragY + dragAmount).coerceAtLeast(0f)
                                }
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .padding(bottom = 10.dp)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f))
                    )

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconButton(onClick = onClose, size = 42.dp) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        ModeTogglePill(
                            videoMode = videoMode,
                            onSelect = { isVid -> PlaybackMode.set(controller, isVid) }
                        )

                        Spacer(Modifier.weight(1f))

                        GlassIconButton(
                            onClick = { showLyrics = !showLyrics },
                            size = 42.dp,
                            accented = showLyrics
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = "Lyrics",
                                tint = if (showLyrics) neonOnAccent() else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                val visualMode = when {
                    showLyrics -> 2
                    videoMode -> 1
                    else -> 0
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = visualMode,
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(200)) },
                        label = "playerShowcase"
                    ) { modeIdx ->
                        when (modeIdx) {
                            2 -> LyricsView(
                                state = state,
                                controller = controller,
                                modifier = Modifier.fillMaxSize()
                            )

                            1 -> BoxWithConstraints(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                val boxW = minOf(maxWidth, maxHeight * (16f / 10f)).coerceAtLeast(120.dp)
                                val boxH = (boxW * (10f / 16f)).coerceAtMost(maxHeight)
                                Box(
                                    modifier = Modifier
                                        .width(boxW)
                                        .height(boxH)
                                        .clip(RoundedCornerShape(22.dp))
                                        .border(
                                            1.dp,
                                            Brush.linearGradient(
                                                listOf(n.accentStart.copy(0.55f), n.accentEnd.copy(0.45f))
                                            ),
                                            RoundedCornerShape(22.dp)
                                        )
                                ) {
                                    VideoArea(
                                        controller = controller,
                                        modifier = Modifier.fillMaxSize(),
                                        rounded = false
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (audioTracks.isNotEmpty()) {
                                            Box(
                                                Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(Color.Black.copy(alpha = 0.62f))
                                                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                                                    .clickable { showAudioDialog = true }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    text = audioTracks.firstOrNull { it.id == activeAudioId }
                                                        ?.label?.take(10)
                                                        ?: tr("Audio", "Audio"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(Color.Black.copy(alpha = 0.62f))
                                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                                                .clickable { showQuality = true }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = qualityLabel(quality),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.62f))
                                                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                                .clickable { fullscreen = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Fullscreen,
                                                contentDescription = "Fullscreen",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            else -> SwipeableNeonArtwork(
                                artworkUrl = state.artwork?.bigArt(),
                                isPlaying = state.isPlaying,
                                onTap = { showLyrics = true },
                                onSwipeNext = { controller?.seekToNextMediaItem() },
                                onSwipePrev = { controller?.seekToPreviousMediaItem() }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = state.title.ifBlank { tr("Nothing playing", "Koi gaana nahi chal raha") },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.isPlaying) {
                                EqualizerBars(
                                    isPlaying = true,
                                    modifier = Modifier.size(width = 14.dp, height = 11.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                            }
                            Text(
                                text = state.artist.ifBlank { tr("Unknown artist", "Unknown artist") },
                                style = MaterialTheme.typography.bodyMedium,
                                color = inactive,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    val likeScale by animateFloatAsState(
                        targetValue = if (isLiked) 1.12f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "likeBounce"
                    )
                    GlassIconButton(
                        onClick = { currentSong?.let { Likes.toggle(it) } },
                        size = 44.dp,
                        accented = isLiked
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) neonOnAccent() else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = likeScale
                                    scaleY = likeScale
                                }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                WavySeekbar(
                    progress = progress,
                    isPlaying = state.isPlaying,
                    onSeek = { f ->
                        if (state.duration > 0) {
                            controller?.seekTo((f * state.duration).toLong())
                        }
                    }
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        fmtTime(state.position),
                        style = MaterialTheme.typography.labelMedium,
                        color = inactive
                    )
                    if (state.buffering) {
                        Text(
                            tr("Buffering...", "Loading..."),
                            style = MaterialTheme.typography.labelSmall,
                            color = active
                        )
                    }
                    Text(
                        fmtTime(state.duration),
                        style = MaterialTheme.typography.labelMedium,
                        color = inactive
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TransportToggleButton(
                        icon = Icons.Rounded.Shuffle,
                        description = "Shuffle",
                        active = state.shuffle,
                        onClick = {
                            controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
                        }
                    )

                    GlassIconButton(
                        onClick = { controller?.seekToPreviousMediaItem() },
                        size = 50.dp
                    ) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    HeroPlayPauseButton(
                        isPlaying = state.isPlaying,
                        buffering = state.buffering,
                        onClick = {
                            controller?.let { if (it.isPlaying) it.pause() else it.play() }
                        }
                    )

                    GlassIconButton(
                        onClick = { controller?.seekToNextMediaItem() },
                        size = 50.dp
                    ) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    TransportToggleButton(
                        icon = if (state.repeat == Player.REPEAT_MODE_ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        description = "Repeat",
                        active = state.repeat != Player.REPEAT_MODE_OFF,
                        onClick = {
                            controller?.let {
                                it.repeatMode = when (it.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            }
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(corner = 22.dp, strong = false)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockActionButton(
                        icon = if (isDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        label = when {
                            downloadProg != null -> "${(downloadProg * 100).toInt()}%"
                            isDownloaded -> tr("Saved", "Saved")
                            else -> tr("Save", "Download")
                        },
                        active = isDownloaded || downloadProg != null,
                        enabled = currentSong != null && downloadProg == null,
                        onClick = { currentSong?.let { Downloads.toggle(it) } }
                    )

                    DockActionButton(
                        icon = Icons.Rounded.PlaylistAdd,
                        label = tr("Playlist", "Playlist"),
                        active = false,
                        enabled = currentSong != null,
                        onClick = { showPlaylistPicker = true }
                    )

                    DockActionButton(
                        icon = Icons.Rounded.Bedtime,
                        label = if (sleepEndAt != 0L) "${sleepMinutesLeft}m" else tr("Timer", "Timer"),
                        active = sleepEndAt != 0L,
                        enabled = true,
                        onClick = { showSleepDialog = true }
                    )

                    DockActionButton(
                        icon = Icons.Rounded.QueueMusic,
                        label = tr("Queue", "Queue"),
                        active = showQueue,
                        enabled = (controller?.mediaItemCount ?: 0) > 0,
                        onClick = { showQueue = true }
                    )

                    Box {
                        DockActionButton(
                            icon = Icons.Rounded.Tune,
                            label = tr("More", "More"),
                            active = menuOpen,
                            enabled = true,
                            onClick = { menuOpen = true }
                        )
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (audioTracks.isNotEmpty()) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Language, contentDescription = null) },
                                    text = { Text(tr("Audio language", "Audio language")) },
                                    onClick = {
                                        menuOpen = false
                                        showAudioDialog = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Fullscreen, contentDescription = null) },
                                text = { Text(tr("Full screen video", "Full screen video")) },
                                onClick = {
                                    menuOpen = false
                                    if (!videoMode) PlaybackMode.set(controller, true)
                                    fullscreen = true
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                text = { Text("${tr("Video quality", "Video quality")}: ${qualityLabel(quality)}") },
                                onClick = {
                                    menuOpen = false
                                    showQuality = true
                                }
                            )
                            if (mediaId != null) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    text = { Text(tr("Share track", "Share karo")) },
                                    onClick = {
                                        menuOpen = false
                                        val shareText = "${state.title} - ${state.artist}\n$mediaId"
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        ctx.startActivity(
                                            Intent.createChooser(
                                                send,
                                                UiText.pick("Share track", "Gaana share karo")
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                if (state.error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Player error: ${state.error}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showAudioDialog && mediaId != null) {
        AudioTrackDialog(
            tracks = audioTracks,
            selectedId = activeAudioId,
            onPick = { trackId ->
                AudioTrackPref.set(controller, mediaId, trackId)
                showAudioDialog = false
            },
            onDismiss = { showAudioDialog = false }
        )
    }

    if (showQuality) {
        QualityDialog(
            url = mediaId,
            current = quality,
            videoMode = videoMode,
            onPick = { q ->
                quality = q
                VideoQuality.set(ctx, q)
                showQuality = false
                if (videoMode) PlaybackMode.reload(controller)
            },
            onDismiss = { showQuality = false }
        )
    }

    if (showQueue && controller != null) {
        QueueDialog(
            controller = controller,
            isPlaying = state.isPlaying,
            onDismiss = { showQueue = false }
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            activeEndAt = sleepEndAt,
            minutesLeft = sleepMinutesLeft,
            onPick = { mins ->
                if (mins == 0) SleepTimer.cancel() else SleepTimer.start(mins)
                showSleepDialog = false
            },
            onDismiss = { showSleepDialog = false }
        )
    }

    if (showPlaylistPicker && currentSong != null) {
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { showPlaylistPicker = false },
            onPick = { id ->
                Playlists.addSong(id, currentSong)
                showPlaylistPicker = false
                Toast.makeText(
                    ctx,
                    UiText.pick("Added to playlist", "Playlist me add ho gaya"),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onNew = {
                showPlaylistPicker = false
                showCreatePlaylist = true
            }
        )
    }

    if (showCreatePlaylist && currentSong != null) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { name ->
                val id = Playlists.create(name)
                Playlists.addSong(id, currentSong)
                showCreatePlaylist = false
            }
        )
    }
}

@Composable
private fun ModeTogglePill(
    videoMode: Boolean,
    onSelect: (Boolean) -> Unit
) {
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(n.glassFill, shape)
            .border(1.dp, n.glassBorderSoft, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(false to tr("Song", "Song"), true to tr("Video", "Video")).forEach { (isVid, label) ->
            val selected = videoMode == isVid
            val fg = if (selected) neonOnAccent() else MaterialTheme.colorScheme.onSurfaceVariant
            Box(
                modifier = Modifier
                    .clip(shape)
                    .then(
                        if (selected) Modifier.background(neonGradientBrush(), shape)
                        else Modifier
                    )
                    .clickable { onSelect(isVid) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = fg
                )
            }
        }
    }
}

@Composable
private fun SwipeableNeonArtwork(
    artworkUrl: String?,
    isPlaying: Boolean,
    onTap: () -> Unit,
    onSwipeNext: () -> Unit,
    onSwipePrev: () -> Unit
) {
    val n = MaterialTheme.neon
    val latestNext by rememberUpdatedState(onSwipeNext)
    val latestPrev by rememberUpdatedState(onSwipePrev)

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }

    val playScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.91f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artPlayScale"
    )
    val offsetX by animateFloatAsState(
        targetValue = if (dragging) dragX.coerceIn(-180f, 180f) * 0.45f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "artSwipeX"
    )

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val side = minOf(maxWidth, maxHeight * 0.94f).coerceAtLeast(120.dp)

        Canvas(modifier = Modifier.size(side * 1.06f)) {
            val r = (size.minDimension * 0.56f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        n.accentStart.copy(alpha = if (isPlaying) 0.36f else 0.18f),
                        n.accentEnd.copy(alpha = if (isPlaying) 0.20f else 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = r
                ),
                radius = r
            )
        }

        val shape = RoundedCornerShape(26.dp)
        Box(
            modifier = Modifier
                .size(side)
                .graphicsLayer {
                    scaleX = playScale
                    scaleY = playScale
                    translationX = offsetX
                    rotationZ = offsetX * 0.03f
                }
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
                                dragX < -80f -> latestNext()
                                dragX > 80f -> latestPrev()
                            }
                            dragging = false
                            dragX = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragX += dragAmount
                        }
                    )
                }
                .clip(shape)
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            n.accentStart.copy(alpha = 0.65f),
                            n.glassBorderSoft,
                            n.accentEnd.copy(alpha = 0.65f)
                        )
                    ),
                    shape = shape
                )
                .clickable(onClick = onTap)
        ) {
            Art(
                url = artworkUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 26.dp
            )
        }
    }
}

@Composable
private fun HeroPlayPauseButton(
    isPlaying: Boolean,
    buffering: Boolean,
    onClick: () -> Unit
) {
    val n = MaterialTheme.neon
    val onAccent = neonOnAccent()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "heroPlayScale"
    )

    Box(
        modifier = Modifier.size(86.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = (size.minDimension / 2f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        n.accentStart.copy(alpha = 0.42f),
                        n.accentEnd.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    radius = r
                ),
                radius = r
            )
        }
        Box(
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(neonGradientBrush(), CircleShape)
                .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (buffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = onAccent,
                    strokeWidth = 3.dp
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = onAccent,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@Composable
private fun TransportToggleButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val n = MaterialTheme.neon
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) n.accentEnd else Color.Transparent)
        )
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val n = MaterialTheme.neon
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        active -> n.accentEnd
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun QueueDialog(
    controller: MediaController,
    isPlaying: Boolean,
    onDismiss: () -> Unit
) {
    val n = MaterialTheme.neon
    var refreshKey by remember { mutableIntStateOf(0) }
    val currentIdx = remember(refreshKey, controller.currentMediaItemIndex) {
        controller.currentMediaItemIndex
    }
    val items = remember(refreshKey, controller.mediaItemCount, currentIdx) {
        (0 until controller.mediaItemCount).map { i ->
            val m = controller.getMediaItemAt(i)
            val real = Privacy.realOf(m.mediaId)
            Triple(
                real?.title ?: (m.mediaMetadata.title?.toString() ?: "Track ${i + 1}"),
                real?.artist ?: (m.mediaMetadata.artist?.toString() ?: ""),
                real?.thumb ?: m.mediaMetadata.artworkUri?.toString()
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = n.accentEnd,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("${tr("Up Next", "Queue")} (${items.size})")
            }
        },
        text = {
            if (items.isEmpty()) {
                Text(tr("Queue is empty.", "Queue khali hai."))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(items) { index, (title, artist, thumb) ->
                        val isCurrent = index == currentIdx
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .then(
                                    if (isCurrent) {
                                        Modifier
                                            .background(n.accentStart.copy(alpha = 0.20f), shape)
                                            .border(1.dp, n.accentStart.copy(alpha = 0.45f), shape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    controller.seekTo(index, 0L)
                                    controller.play()
                                    onDismiss()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Art(thumb, Modifier.size(42.dp), 10.dp)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) n.accentEnd else MaterialTheme.colorScheme.onSurface
                                )
                                if (artist.isNotBlank()) {
                                    Text(
                                        text = artist,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isCurrent) {
                                EqualizerBars(
                                    isPlaying = isPlaying,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            } else {
                                IconButton(
                                    onClick = {
                                        controller.removeMediaItem(index)
                                        refreshKey++
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Close", "Band karo")) }
        }
    )
}

@Composable
private fun SleepTimerDialog(
    activeEndAt: Long,
    minutesLeft: Long,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val n = MaterialTheme.neon
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = n.accentEnd)
                Spacer(Modifier.width(8.dp))
                Text(tr("Sleep timer", "Sleep timer"))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (activeEndAt == 0L) {
                        tr("Pause playback automatically after:", "Gaana kitni der baad apne aap ruke:")
                    } else {
                        tr(
                            "Playback will pause in $minutesLeft min",
                            "Gaana $minutesLeft minute me ruk jayega"
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                listOf(0, 15, 30, 45, 60).forEach { mins ->
                    val label = if (mins == 0) {
                        tr("Off", "Band karo")
                    } else {
                        tr("$mins minutes", "$mins minute")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(mins) }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        if (mins == 0 && activeEndAt == 0L) {
                            Text("✓", color = n.accentEnd, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Close", "Close")) }
        }
    )
}

@Composable
private fun QualityDialog(
    url: String?,
    current: Int,
    videoMode: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var heights by remember { mutableStateOf<List<Int>?>(null) }

    LaunchedEffect(url) {
        heights = if (url == null) {
            emptyList()
        } else {
            try {
                MusicRepository.videoHeights(url)
            } catch (_: Throwable) {
                emptyList()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Video quality", "Video quality")) },
        text = {
            Column {
                QualityRow(
                    tr("Auto (360p, saves data)", "Auto (360p, kam data)"),
                    current == 0
                ) { onPick(0) }

                val list = heights
                if (list == null) {
                    Text(
                        tr("Loading video qualities...", "Video options load ho rahe hain..."),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else if (list.isEmpty()) {
                    Text(
                        tr("No extra qualities available for this video", "Is video ke extra options nahi mile"),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    list.forEach { h ->
                        QualityRow(formatQualityOption(h), current == h) { onPick(h) }
                    }
                }

                Text(
                    text = if (videoMode) {
                        tr(
                            "480p or 720p gives the smoothest playback on most devices.",
                            "1080p kuch phones par atak sakta hai. 480p ya 720p behtar."
                        )
                    } else {
                        tr("Applies when Video mode is enabled.", "Ye Video mode me lagega.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close", "Close")) } }
    )
}

@Composable
private fun QualityRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val n = MaterialTheme.neon
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) n.accentEnd else MaterialTheme.colorScheme.onSurface
        )
        if (selected) {
            Text("✓", color = n.accentEnd, fontWeight = FontWeight.Bold)
        }
    }
}

/** True full-bleed fullscreen video with sleek neon scrub bar and double-tap +/-10s */
@Composable
private fun FullscreenVideo(
    state: UiPlayerState,
    controller: MediaController?,
    onExit: () -> Unit
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var scrubOverride by remember { mutableStateOf<Float?>(null) }
    val progress =
        if (state.duration > 0) (state.position.toFloat() / state.duration).coerceIn(0f, 1f) else 0f

    LaunchedEffect(controlsVisible, state.isPlaying, scrubOverride) {
        if (controlsVisible && state.isPlaying && scrubOverride == null) {
            delay(3500)
            controlsVisible = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(controller) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        controller?.let { c ->
                            val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                            val target = (c.currentPosition + delta).coerceAtLeast(0L)
                            val dur = c.duration
                            c.seekTo(if (dur > 0) minOf(target, dur) else target)
                        }
                    }
                )
            }
    ) {
        VideoArea(controller, Modifier.fillMaxSize(), rounded = false)

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
            ) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onExit) {
                        Icon(
                            Icons.Rounded.FullscreenExit,
                            contentDescription = "Exit full screen",
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = state.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(neonGradientBrush(), CircleShape)
                        .clickable {
                            controller?.let { if (it.isPlaying) it.pause() else it.play() }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = neonOnAccent(),
                        modifier = Modifier.size(34.dp)
                    )
                }

                val shownMs = scrubOverride?.let { (it * state.duration).toLong() } ?: state.position
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    NeonVideoScrubBar(
                        progress = progress,
                        onSeek = { f ->
                            if (state.duration > 0) {
                                controller?.seekTo((f * state.duration).toLong())
                            }
                        },
                        onScrubChange = { scrubOverride = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            fmtTime(shownMs),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            fmtTime(state.duration),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

/** Video display surface maintaining true aspect ratio */
@Composable
private fun VideoArea(
    controller: MediaController?,
    modifier: Modifier,
    rounded: Boolean = true
) {
    var ratio by remember { mutableFloatStateOf(16f / 9f) }

    DisposableEffect(controller) {
        if (controller == null) {
            return@DisposableEffect onDispose { }
        }
        val applySize = { size: VideoSize ->
            if (size.width > 0 && size.height > 0) {
                ratio = size.width * size.pixelWidthHeightRatio / size.height
            }
        }
        applySize(controller.videoSize)
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                applySize(videoSize)
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { context -> TextureView(context) },
            update = { view -> controller?.setVideoTextureView(view) },
            onRelease = { view -> controller?.clearVideoTextureView(view) },
            modifier = Modifier
                .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f)
                .then(if (rounded) Modifier.clip(RoundedCornerShape(16.dp)) else Modifier)
                .background(Color.Black)
        )
    }
}
