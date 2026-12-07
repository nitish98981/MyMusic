package com.you.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.you.music.data.Channel
import com.you.music.data.ChannelDetails
import com.you.music.data.Follows
import com.you.music.data.MusicRepository
import com.you.music.data.Pending
import com.you.music.data.Song
import com.you.music.data.loadChannel
import com.you.music.data.tr
import com.you.music.ui.theme.neon

private fun formatSubscribers(count: Long): String = when {
    count <= 0L -> ""
    count >= 1_000_000_000L -> "%.1fB".format(count / 1_000_000_000.0)
    count >= 1_000_000L -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000L -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}

@Composable
fun ChannelScreen(
    channel: Channel,
    downloadedVideos: List<Song>,
    pending: List<Pending>,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onDownload: (Song) -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    Follows.init(ctx)
    val follows by Follows.channels.collectAsState()

    var details by remember(channel.url) { mutableStateOf<ChannelDetails?>(null) }
    var loading by remember(channel.url) { mutableStateOf(true) }
    var error by remember(channel.url) { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(channel.url, reloadKey) {
        loading = true
        error = null
        try {
            details = MusicRepository.loadChannel(channel)
        } catch (e: Throwable) {
            error = e.message ?: "Failed to load channel"
        }
        loading = false
    }

    val activeChannel = details?.channel ?: channel
    val isFollowing = follows.any { it.url == activeChannel.url }
    val subs = details?.subscriberCount ?: -1L
    val subsFormatted = formatSubscribers(subs)

    NeonBackdrop(intensity = 1.0f) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Channel Banner + Back Button
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    n.accentStart.copy(alpha = 0.40f),
                                    n.accentEnd.copy(alpha = 0.35f)
                                )
                            )
                        )
                ) {
                    val bannerUrl = details?.banner
                    if (bannerUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(ctx).data(bannerUrl).crossfade(300).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Transparent,
                                        n.surfaceDeep
                                    )
                                )
                            )
                    )
                    GlassIconButton(
                        onClick = onBack,
                        size = 40.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }
            }

            // Channel Header Card (Avatar + Name + Subscribers + Follow)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .glassSurface(corner = 22.dp, accentBorder = true)
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .border(2.dp, neonGradientBrush(), CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            val avatarUrl = activeChannel.avatar
                            if (avatarUrl != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx).data(avatarUrl).crossfade(280).build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    activeChannel.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(Modifier.width(14.dp))

                        Column(Modifier.weight(1f)) {
                            Text(
                                text = activeChannel.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subsFormatted.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "$subsFormatted ${tr("subscribers", "subscribers")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = n.accentEnd,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    val desc = details?.description?.trim().orEmpty()
                    if (desc.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    if (isFollowing) {
                        NeonChip(
                            selected = false,
                            label = tr("Following", "Following"),
                            onClick = { Follows.toggle(activeChannel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        NeonGradientButton(
                            text = tr("Follow Channel", "Channel Follow karo"),
                            onClick = { Follows.toggle(activeChannel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Section Title
            item {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .width(4.dp)
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(n.accentStart, n.accentEnd)))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = tr("Latest Videos", "Channel ke Videos"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            when {
                loading -> item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        repeat(5) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .glassSurface(corner = 16.dp)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShimmerBox(Modifier.width(140.dp).aspectRatio(16f / 9f), corner = 12.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    ShimmerBox(Modifier.fillMaxWidth(0.92f).height(14.dp), corner = 6.dp)
                                    Spacer(Modifier.height(6.dp))
                                    ShimmerBox(Modifier.fillMaxWidth(0.65f).height(12.dp), corner = 6.dp)
                                }
                            }
                        }
                    }
                }

                error != null -> item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .glassSurface(corner = 20.dp)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tr(
                                "Couldn't load channel videos. Check internet and try again.",
                                "Channel load nahi hua. Internet check karke dobara try karo."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        NeonGradientButton(
                            text = tr("Retry", "Retry"),
                            icon = Icons.Rounded.Refresh,
                            onClick = { reloadKey++ }
                        )
                    }
                }

                else -> {
                    val videos = details?.videos.orEmpty()
                    if (videos.isEmpty()) {
                        item {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .glassSurface(corner = 16.dp)
                                    .padding(16.dp)
                            ) {
                                Text(
                                    tr("No videos found on this channel.", "Is channel par koi video nahi mila."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        itemsIndexed(videos) { index, v ->
                            val saved = downloadedVideos.any { it.url == v.url }
                            val pend = pending.firstOrNull { it.video && it.song.url == v.url }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .glassSurface(corner = 16.dp)
                                    .clickable { onPlay(videos, index) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(138.dp)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(v.thumb).crossfade(260).build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp)
                                ) {
                                    Text(
                                        text = v.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (pend != null) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "${(pend.progress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = n.accentEnd
                                        )
                                    }
                                }
                                GlassIconButton(
                                    onClick = { if (!saved && pend == null) onDownload(v) },
                                    size = 34.dp,
                                    accented = saved
                                ) {
                                    Icon(
                                        imageVector = if (saved) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                        contentDescription = "Download",
                                        tint = if (saved) neonOnAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
