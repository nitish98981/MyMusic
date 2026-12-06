package com.you.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.you.music.data.Song
import com.you.music.data.tr
import com.you.music.ui.theme.neon

@Composable
fun TrackItem(
    song: Song,
    isDownloaded: Boolean,
    progress: Float?,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownloadToggle: () -> Unit,
    isLiked: Boolean,
    onLikeToggle: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: (() -> Unit)? = null
) {
    val n = MaterialTheme.neon
    var menu by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .glassSurface(corner = 16.dp, strong = false)
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    song.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isLiked) {
                Icon(
                    Icons.Rounded.Favorite,
                    contentDescription = "Liked",
                    tint = n.accentEnd,
                    modifier = Modifier.size(17.dp)
                )
            }
            if (isDownloaded) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.DownloadDone,
                    contentDescription = "Downloaded",
                    tint = n.accentStart,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.PlaylistPlay, contentDescription = null) },
                        text = { Text(tr("Play next", "Agla chalao")) },
                        onClick = { menu = false; onPlayNext() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.QueueMusic, contentDescription = null) },
                        text = { Text(tr("Add to queue", "Queue me jodo")) },
                        onClick = { menu = false; onAddToQueue() }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                        text = { Text(tr("Add to playlist", "Playlist me jodo")) },
                        onClick = { menu = false; onAddToPlaylist() }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null
                            )
                        },
                        text = { Text(if (isLiked) tr("Unlike", "Unlike") else tr("Like", "Like")) },
                        onClick = { menu = false; onLikeToggle() }
                    )
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isDownloaded) Icons.Rounded.Delete else Icons.Rounded.Download,
                                contentDescription = null
                            )
                        },
                        text = {
                            Text(
                                if (isDownloaded) tr("Remove download", "Download hatao")
                                else tr("Download", "Download")
                            )
                        },
                        onClick = { menu = false; onDownloadToggle() }
                    )
                    if (onRemove != null) {
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null) },
                            text = { Text(tr("Remove from playlist", "Playlist se hatao")) },
                            onClick = { menu = false; onRemove() }
                        )
                    }
                }
            }
        }
        if (progress != null) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .padding(bottom = 6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
            ) {
                drawRect(color = n.glassBorderSoft)
                val w = (size.width * progress.coerceIn(0f, 1f))
                if (w > 0f) {
                    drawRect(
                        brush = Brush.horizontalGradient(listOf(n.accentStart, n.accentEnd)),
                        size = Size(w, size.height)
                    )
                }
            }
        }
    }
}
