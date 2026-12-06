package com.you.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.you.music.data.Playlist
import com.you.music.data.Song
import com.you.music.data.tr
import com.you.music.ui.theme.neon

@Composable
fun PlaylistList(
    playlists: List<Playlist>,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            NeonGradientButton(
                text = tr("New playlist", "Nayi playlist"),
                icon = Icons.Rounded.Add,
                onClick = onNew
            )
        }
        if (playlists.isEmpty()) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .glassSurface(corner = 18.dp)
                        .padding(18.dp)
                ) {
                    Text(
                        tr(
                            "No playlists yet. Tap New playlist above, or add songs from any track's 3-dot menu.",
                            "Abhi koi playlist nahi. Upar Nayi playlist dabao, ya kisi gaane ke 3-dot menu se Add to playlist karo."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        items(playlists, key = { it.id }) { p ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(corner = 18.dp, strong = false)
                    .clickable { onOpen(p.id) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlaylistCover(p.songs, Modifier.size(58.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        p.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tr("${p.songs.size} tracks", "${p.songs.size} gaane"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 2x2 album art mosaic if playlist has 4+ tracks, single cover otherwise */
@Composable
private fun PlaylistCover(songs: List<Song>, modifier: Modifier = Modifier) {
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(12.dp)
    val thumbs = songs.mapNotNull { it.thumb }.distinct()

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(n.accentStart.copy(alpha = 0.25f), n.accentEnd.copy(alpha = 0.20f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            thumbs.size >= 4 -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f)) {
                    Art(thumbs[0], Modifier.weight(1f).fillMaxSize(), 0.dp)
                    Art(thumbs[1], Modifier.weight(1f).fillMaxSize(), 0.dp)
                }
                Row(Modifier.weight(1f)) {
                    Art(thumbs[2], Modifier.weight(1f).fillMaxSize(), 0.dp)
                    Art(thumbs[3], Modifier.weight(1f).fillMaxSize(), 0.dp)
                }
            }
            thumbs.isNotEmpty() -> Art(thumbs.first(), Modifier.fillMaxSize(), 12.dp)
            else -> Icon(
                Icons.Rounded.QueueMusic,
                contentDescription = null,
                tint = n.accentEnd,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun PlaylistHeader(
    name: String,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(onClick = onBack, size = 40.dp) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        NeonGradientButton(
            text = tr("Play all", "Play all"),
            icon = Icons.Rounded.PlayArrow,
            onClick = onPlayAll
        )
        Spacer(Modifier.width(8.dp))
        GlassIconButton(onClick = onDelete, size = 40.dp) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = "Delete playlist",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun CreatePlaylistDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New playlist", "Nayi playlist")) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text(tr("Playlist name", "Playlist ka naam")) }
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name.trim()) }) {
                Text(tr("Create", "Banao"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Cancel")) } }
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    onNew: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Add to playlist", "Playlist me jodo")) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (playlists.isEmpty()) {
                    Text(
                        tr(
                            "No playlists yet. Tap New playlist below.",
                            "Abhi koi playlist nahi. Neeche Nayi playlist dabao."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                playlists.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(p.id) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlaylistCover(p.songs, Modifier.size(40.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                p.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                tr("${p.songs.size} tracks", "${p.songs.size} gaane"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onNew) { Text(tr("New playlist", "Nayi playlist")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Cancel")) } }
    )
}
