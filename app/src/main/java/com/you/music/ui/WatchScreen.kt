package com.you.music.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.you.music.data.Channel
import com.you.music.data.Follows
import com.you.music.data.Likes
import com.you.music.data.MusicRepository
import com.you.music.data.Pending
import com.you.music.data.PlaybackMode
import com.you.music.data.Song
import com.you.music.data.UiText
import com.you.music.data.VideoQuality
import com.you.music.data.channelOf
import com.you.music.data.tr
import com.you.music.ui.theme.neon
import kotlinx.coroutines.delay

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
fun WatchScreen(
    state: UiPlayerState,
    controller: MediaController?,
    downloadedVideos: List<Song>,
    pending: List<Pending>,
    onClose: () -> Unit,
    onDownload: (Song) -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    Follows.init(ctx)
    val follows by Follows.channels.collectAsState()
    val likedList by Likes.liked.collectAsState()
    var channel by remember { mutableStateOf<Channel?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    var showQuality by remember { mutableStateOf(false) }
    var qualityLabelText by remember {
        val q = VideoQuality.get(ctx)
        mutableStateOf(if (q == 0) "Auto" else "${q}p")
    }

    LaunchedEffect(state.mediaId) {
        channel = null
        if (state.mediaId.isNotEmpty()) {
            channel = MusicRepository.channelOf(state.mediaId)
        }
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }

    DisposableEffect(fullscreen) {
        if (!fullscreen) {
            return@DisposableEffect onDispose { }
        }
        val act = ctx.findHostActivity()
        val window = act?.window
        if (act != null && window != null) {
            val ctrl = WindowCompat.getInsetsController(window, window.decorView)
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ctrl.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (act != null && window != null) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val song = Song(state.title, state.artist, state.mediaId, state.artwork)
    val saved = downloadedVideos.any { it.url == song.url }
    val pend = pending.firstOrNull { it.video && it.song.url == song.url }
    val isLiked = likedList.any { it.url == song.url }

    if (fullscreen) {
        PlayerBox(
            state = state,
            controller = controller,
            fullscreen = true,
            qualityText = qualityLabelText,
            onBack = { fullscreen = false },
            onFullscreen = { fullscreen = false },
            onSettings = { showQuality = true },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        NeonBackdrop(intensity = 0.9f) {
            Column(Modifier.fillMaxSize()) {
                PlayerBox(
                    state = state,
                    controller = controller,
                    fullscreen = false,
                    qualityText = qualityLabelText,
                    onBack = onClose,
                    onFullscreen = { fullscreen = true },
                    onSettings = { showQuality = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Video Title
                    Text(
                        text = state.title,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Sleek Frosted Glass Action Pills Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WatchActionPill(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            label = if (isLiked) tr("Liked", "Liked") else tr("Like", "Like"),
                            accented = isLiked,
                            enabled = state.mediaId.isNotEmpty(),
                            onClick = { Likes.toggle(song) }
                        )
                        WatchActionPill(
                            icon = if (saved) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                            label = when {
                                saved -> tr("Saved", "Downloaded")
                                pend != null ->
                                    (if (pend.paused) "⏸ " else "") + "${(pend.progress * 100).toInt()}%"
                                else -> tr("Download", "Download")
                            },
                            accented = saved,
                            enabled = !saved && pend == null && state.mediaId.isNotEmpty(),
                            onClick = { onDownload(song) }
                        )
                        WatchActionPill(
                            icon = Icons.Rounded.Headphones,
                            label = tr("Audio only", "Audio mode"),
                            accented = false,
                            enabled = state.mediaId.isNotEmpty(),
                            onClick = {
                                PlaybackMode.set(controller, false)
                                onClose()
                            }
                        )
                        WatchActionPill(
                            icon = Icons.Rounded.Tune,
                            label = qualityLabelText,
                            accented = false,
                            enabled = state.mediaId.isNotEmpty(),
                            onClick = { showQuality = true }
                        )
                        if (state.mediaId.isNotEmpty()) {
                            WatchActionPill(
                                icon = Icons.Rounded.Share,
                                label = tr("Share", "Share"),
                                accented = false,
                                enabled = true,
                                onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${state.title}\n${state.mediaId}")
                                    }
                                    ctx.startActivity(
                                        Intent.createChooser(
                                            send,
                                            UiText.pick("Share video", "Video share karo")
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // Channel Frosted Glass Card
                    val ch = channel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .glassSurface(corner = 18.dp, strong = false)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, neonGradientBrush(), CircleShape)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (ch?.avatar != null) {
                                AsyncImage(
                                    model = ch.avatar,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    (ch?.name ?: state.artist).take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = ch?.name ?: state.artist,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tr("Channel", "Channel"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (ch != null) {
                            val following = follows.any { it.url == ch.url }
                            if (following) {
                                NeonChip(
                                    selected = false,
                                    label = tr("Following", "Following"),
                                    onClick = { Follows.toggle(ch) }
                                )
                            } else {
                                NeonGradientButton(
                                    text = tr("Follow", "Follow"),
                                    onClick = { Follows.toggle(ch) }
                                )
                            }
                        }
                    }

                    RelatedSection(state.mediaId, controller)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (showQuality) {
        PlaybackQualityDialog(
            url = state.mediaId,
            controller = controller,
            onChanged = { q -> qualityLabelText = if (q == 0) "Auto" else "${q}p" },
            onDismiss = { showQuality = false }
        )
    }
}

@Composable
private fun WatchActionPill(
    icon: ImageVector,
    label: String,
    accented: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(50)
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        accented -> neonOnAccent()
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .clip(shape)
            .then(
                if (accented) {
                    Modifier.background(neonGradientBrush(), shape)
                } else {
                    Modifier
                        .background(n.glassFill, shape)
                        .border(1.dp, n.glassBorderSoft, shape)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (accented) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayerBox(
    state: UiPlayerState,
    controller: MediaController?,
    fullscreen: Boolean,
    qualityText: String,
    onBack: () -> Unit,
    onFullscreen: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val n = MaterialTheme.neon
    var controls by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    var drag by remember { mutableStateOf<Float?>(null) }
    // -1 = rewind 10s, 1 = forward 10s, 0 = none
    var seekFlash by remember { mutableIntStateOf(0) }
    var seekFlashTick by remember { mutableIntStateOf(0) }
    val duration = maxOf(state.duration, 1L).toFloat()

    // Auto-hide controls after 3.5 seconds while playing
    LaunchedEffect(controls, state.isPlaying, drag, tick) {
        if (controls && state.isPlaying && drag == null) {
            delay(3500)
            controls = false
        }
    }

    LaunchedEffect(seekFlashTick) {
        if (seekFlash != 0) {
            delay(700)
            seekFlash = 0
        }
    }

    val seekBy: (Long) -> Unit = { delta ->
        controller?.let {
            val target = (it.currentPosition + delta).coerceAtLeast(0L)
            val d = it.duration
            it.seekTo(if (d > 0) minOf(target, d) else target)
        }
    }

    Box(modifier.background(Color.Black)) {
        VideoSurface(controller, Modifier.fillMaxSize())

        // Tap = toggle controls, double tap = -10s / +10s with animated feedback
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(controller) {
                    detectTapGestures(
                        onTap = { controls = !controls },
                        onDoubleTap = { off ->
                            if (off.x < size.width / 2f) {
                                seekBy(-10_000L)
                                seekFlash = -1
                            } else {
                                seekBy(10_000L)
                                seekFlash = 1
                            }
                            seekFlashTick++
                            controls = true
                            tick++
                        }
                    )
                }
        )

        // Double-tap animated -10s / +10s visual badge
        AnimatedVisibility(
            visible = seekFlash == -1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            SeekFlashBadge(forward = false)
        }
        AnimatedVisibility(
            visible = seekFlash == 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 28.dp)
        ) {
            SeekFlashBadge(forward = true)
        }

        if (state.buffering) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = n.accentEnd
            )
        }

        AnimatedVisibility(
            visible = controls,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.65f),
                                Color.Black.copy(alpha = 0.20f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            ) {
                // Top Overlay: Back + Title (fullscreen) + Quality Pill
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    if (fullscreen) {
                        Text(
                            text = state.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .clickable {
                                tick++
                                onSettings()
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = qualityText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = {
                        tick++
                        onSettings()
                    }) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Quality",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Center Transport Controls
                if (!state.buffering) {
                    Row(
                        Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .clickable {
                                    controller?.seekToPreviousMediaItem()
                                    tick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphPrev(Modifier.size(22.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(neonGradientBrush(), CircleShape)
                                .border(1.5.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable {
                                    controller?.let { if (it.isPlaying) it.pause() else it.play() }
                                    tick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            val fg = neonOnAccent()
                            if (state.isPlaying) GlyphPause(Modifier.size(30.dp), color = fg)
                            else GlyphPlay(Modifier.size(30.dp), color = fg)
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .clickable {
                                    controller?.seekToNextMediaItem()
                                    tick++
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphNext(Modifier.size(22.dp))
                        }
                    }
                }

                // Bottom Timeline + Fullscreen
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        fmt((drag ?: state.position.toFloat()).toLong()),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = (drag ?: state.position.toFloat()).coerceIn(0f, duration),
                        onValueChange = {
                            drag = it
                            tick++
                        },
                        onValueChangeFinished = {
                            drag?.let { controller?.seekTo(it.toLong()) }
                            drag = null
                        },
                        valueRange = 0f..duration,
                        colors = SliderDefaults.colors(
                            thumbColor = n.accentEnd,
                            activeTrackColor = n.accentStart,
                            inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    Text(
                        fmt(state.duration),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = onFullscreen) {
                        GlyphFullscreen(Modifier.size(21.dp), exit = fullscreen)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekFlashBadge(forward: Boolean) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, neonGradientBrush(), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
        Text(
            text = if (forward) "+10s" else "-10s",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PlaybackQualityDialog(
    url: String,
    controller: MediaController?,
    onChanged: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    var heights by remember { mutableStateOf<List<Int>?>(null) }
    val current = VideoQuality.get(ctx)

    LaunchedEffect(url) {
        heights = try {
            if (url.isEmpty()) emptyList()
            else MusicRepository.videoHeights(url).filter { it in 144..1080 }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    val pick: (Int) -> Unit = { q ->
        VideoQuality.set(ctx, q)
        onChanged(q)
        PlaybackMode.reload(controller)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Video quality", "Video quality")) },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { pick(0) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("Auto (360p)", "Auto (360p)"),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (current == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (current == 0) n.accentEnd else MaterialTheme.colorScheme.onSurface
                    )
                    if (current == 0) Text("✓", color = n.accentEnd, fontWeight = FontWeight.Bold)
                }
                val list = heights
                if (list == null) {
                    Text(
                        tr("Loading HD options...", "HD quality dhundh raha hoon..."),
                        modifier = Modifier.padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    list.forEach { h ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { pick(h) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${h}p (HD)",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (current == h) FontWeight.Bold else FontWeight.Normal,
                                color = if (current == h) n.accentEnd else MaterialTheme.colorScheme.onSurface
                            )
                            if (current == h) Text("✓", color = n.accentEnd, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel", "Cancel")) }
        }
    )
}
