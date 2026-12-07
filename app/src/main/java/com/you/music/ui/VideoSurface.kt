package com.you.music.ui

import android.content.Context
import android.content.ContextWrapper
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import com.you.music.data.PlaybackMode
import com.you.music.ui.theme.neon

tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}

/** Restores video mode on return ONLY if active media is still loaded (never revives closed video) */
@Composable
fun RestoreVideoOnReturn(controller: MediaController?) {
    val ctx = LocalContext.current
    DisposableEffect(ctx, controller) {
        val owner = ctx.findLifecycleOwner()
        var wasVideo = false
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> {
                    wasVideo = PlaybackMode.video.value && (controller?.mediaItemCount ?: 0) > 0
                }
                Lifecycle.Event.ON_START -> {
                    if (wasVideo && !PlaybackMode.video.value && (controller?.mediaItemCount ?: 0) > 0) {
                        PlaybackMode.set(controller, true)
                    }
                    wasVideo = false
                }
                else -> {}
            }
        }
        owner?.lifecycle?.addObserver(obs)
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }
}

/** Displays video maintaining its true aspect ratio */
@Composable
fun VideoSurface(controller: MediaController?, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    var gen by remember { mutableIntStateOf(0) }
    val tvRef = remember { arrayOfNulls<TextureView>(1) }

    DisposableEffect(ctx) {
        val owner = ctx.findLifecycleOwner()
        var ready = false
        val obs = LifecycleEventObserver { _, e ->
            if (ready && e == Lifecycle.Event.ON_START) gen++
        }
        owner?.lifecycle?.addObserver(obs)
        ready = true
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }

    DisposableEffect(controller) {
        if (controller == null) {
            return@DisposableEffect onDispose { }
        }
        val update: (VideoSize) -> Unit = { size ->
            if (size.width > 0 && size.height > 0) {
                aspect = size.width * size.pixelWidthHeightRatio / size.height
            }
        }
        update(controller.videoSize)
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                update(videoSize)
            }
        }
        controller.addListener(listener)
        onDispose {
            controller.removeListener(listener)
            val tv = tvRef[0]
            if (tv != null) controller.clearVideoTextureView(tv)
        }
    }

    LaunchedEffect(controller) {
        val tv = tvRef[0]
        if (tv != null) controller?.setVideoTextureView(tv)
    }

    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        key(gen) {
            AndroidView(
                factory = { c ->
                    TextureView(c).also { tv ->
                        tvRef[0] = tv
                        controller?.setVideoTextureView(tv)
                    }
                },
                modifier = Modifier.aspectRatio(aspect)
            )
        }
    }
}

/** Floating Neon Glass mini video bar. Single tap = play/pause, double tap = expand WatchScreen */
@Composable
fun MiniVideoBar(
    state: UiPlayerState,
    controller: MediaController?,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    val n = MaterialTheme.neon
    val progress =
        if (state.duration > 0) (state.position.toFloat() / state.duration).coerceIn(0f, 1f) else 0f
    val toggle: () -> Unit = {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }
    val shape = RoundedCornerShape(22.dp)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(shape)
            .background(n.glassFillStrong, shape)
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        n.accentStart.copy(alpha = 0.50f),
                        n.glassBorderSoft,
                        n.accentEnd.copy(alpha = 0.45f)
                    )
                ),
                shape
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(width = 118.dp, height = 66.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, n.glassBorderSoft, RoundedCornerShape(12.dp))
            ) {
                VideoSurface(controller, Modifier.fillMaxSize())
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(controller) {
                            detectTapGestures(
                                onTap = { toggle() },
                                onDoubleTap = { onOpen() }
                            )
                        }
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onOpen() },
                            onDoubleTap = { onOpen() }
                        )
                    }
            ) {
                Text(
                    state.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                Text(
                    state.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val fg = neonOnAccent()
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(neonGradientBrush(), CircleShape)
                    .clickable(onClick = toggle),
                contentAlignment = Alignment.Center
            ) {
                if (state.isPlaying) {
                    GlyphPause(Modifier.size(18.dp), fg)
                } else {
                    GlyphPlay(Modifier.size(18.dp), fg)
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(2.5.dp)
        ) {
            drawRect(color = n.glassBorderSoft)
            val w = (size.width * progress).coerceIn(0f, size.width)
            if (w > 0f) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(n.accentStart, n.accentEnd)),
                    size = Size(w, size.height)
                )
            }
        }
    }
}
