package com.you.music.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.you.music.data.Accounts
import com.you.music.data.Channel
import com.you.music.data.CloudSync
import com.you.music.data.Follows
import com.you.music.data.Privacy
import com.you.music.data.Song
import com.you.music.data.tr
import com.you.music.ui.theme.neon
import java.io.File

data class PlaylistCard(val id: String, val name: String, val thumb: String?, val count: Int)

private val avatarEmoji = listOf("🎧", "🎵", "🎸", "🥁", "🎹", "🎤", "🔥", "⭐")
private val avatarColors = listOf(
    0xFFE57373L, 0xFF64B5F6L, 0xFF81C784L, 0xFFFFB74DL,
    0xFFBA68C8L, 0xFF4DB6ACL, 0xFFFF8A65L, 0xFFA1887FL
)

object ProfileStore {
    private var prefs: SharedPreferences? = null

    // 0..7 = default avatar, -1 = gallery photo
    var avatar by mutableStateOf(0)
    var photoVersion by mutableStateOf(0L)

    fun init(c: Context) {
        if (prefs != null) return
        val p = c.applicationContext.getSharedPreferences("profile", Context.MODE_PRIVATE)
        prefs = p
        avatar = p.getInt("avatar", 0)
        photoVersion = p.getLong("photoV", 0L)
    }

    fun photoFile(c: Context): File = File(c.filesDir, "avatar_$photoVersion.jpg")

    fun pickDefault(i: Int) {
        avatar = i
        prefs?.edit()?.putInt("avatar", i)?.apply()
    }

    fun savePhoto(c: Context, uri: Uri) {
        try {
            val v = System.currentTimeMillis()
            c.filesDir.listFiles()
                ?.filter { it.name.startsWith("avatar_") }
                ?.forEach { it.delete() }
            val out = File(c.filesDir, "avatar_$v.jpg")
            c.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
            photoVersion = v
            avatar = -1
            prefs?.edit()?.putInt("avatar", -1)?.putLong("photoV", v)?.apply()
        } catch (_: Throwable) {
            // ignore
        }
    }
}

@Composable
private fun DefaultAvatar(index: Int, size: Dp, modifier: Modifier = Modifier) {
    val i = index.coerceIn(0, 7)
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(avatarColors[i])),
        contentAlignment = Alignment.Center
    ) {
        Text(avatarEmoji[i], fontSize = (size.value * 0.48f).sp)
    }
}

@Composable
fun ProfileScreen(
    recent: List<Song>,
    downloaded: List<Song>,
    liked: List<Song>,
    playlists: List<PlaylistCard>,
    onPlay: (List<Song>, Int) -> Unit,
    onSeeAll: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onSettings: () -> Unit,
    onPrivacy: () -> Unit = {},
    onOpenChannel: (Channel) -> Unit = {}
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    ProfileStore.init(ctx)
    Follows.init(ctx)
    val follows by Follows.channels.collectAsState()
    val privActive by Privacy.active.collectAsState()
    val accountUser by Accounts.current.collectAsState()
    val cloudEmail by CloudSync.email.collectAsState()
    val cloudStatus by CloudSync.status.collectAsState()
    var showPicker by remember { mutableStateOf(false) }

    val pickPhoto = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) ProfileStore.savePhoto(ctx, uri)
        showPicker = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Profile", "Profile"),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                modifier = Modifier.weight(1f)
            )
            GlassIconButton(onClick = onSettings, size = 40.dp) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .glassSurface(corner = 24.dp, strong = false, accentBorder = true)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clickable { showPicker = true },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(CircleShape)
                        .border(2.dp, neonGradientBrush(), CircleShape)
                        .padding(3.dp)
                ) {
                    val a = ProfileStore.avatar
                    if (a == -1 && ProfileStore.photoVersion != 0L) {
                        AsyncImage(
                            model = ProfileStore.photoFile(ctx),
                            contentDescription = "Profile",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        DefaultAvatar(a, 84.dp, Modifier.fillMaxSize())
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(neonGradientBrush())
                        .border(1.5.dp, n.surfaceDeep, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit photo",
                        tint = neonOnAccent(),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    cloudEmail != null -> cloudEmail!!.substringBefore("@")
                    accountUser != null -> "@$accountUser"
                    else -> tr("Guest Listener", "Guest")
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(Modifier.height(6.dp))
            // Cloud Sync Status Pill (1-tap opens Settings)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(n.glassFill)
                    .border(
                        1.dp,
                        if (cloudEmail != null) n.accentEnd.copy(alpha = 0.55f) else n.glassBorderSoft,
                        RoundedCornerShape(50)
                    )
                    .clickable(onClick = onSettings)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (cloudEmail != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = if (cloudEmail != null) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (cloudEmail != null) {
                        cloudStatus.ifBlank { tr("Cloud Synced", "Cloud Synced") }
                    } else {
                        tr("Sign in for Cloud Backup", "Cloud Backup ke liye login karo")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (cloudEmail != null) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChip(
                    count = liked.size,
                    label = tr("Liked", "Liked"),
                    onClick = { onSeeAll("liked") },
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    count = downloaded.size,
                    label = tr("Saved", "Download"),
                    onClick = { onSeeAll("download") },
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    count = playlists.size,
                    label = tr("Playlists", "Playlists"),
                    onClick = { onSeeAll("playlist") },
                    modifier = Modifier.weight(1f)
                )
                StatChip(
                    count = follows.size,
                    label = tr("Follow", "Follow"),
                    onClick = { follows.firstOrNull()?.let(onOpenChannel) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .glassSurface(corner = 20.dp, strong = false, accentBorder = privActive)
                .clickable(onClick = onPrivacy)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (privActive) neonGradientBrush()
                        else Brush.linearGradient(
                            listOf(n.accentStart.copy(alpha = 0.24f), n.accentEnd.copy(alpha = 0.20f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (privActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = if (privActive) neonOnAccent() else n.accentEnd,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (privActive) tr("Privacy Vault • ON", "Privacy mode • ON")
                    else tr("Privacy Vault", "Privacy mode"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (privActive) n.accentEnd else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tr(
                        "Hidden playback, private history & DuckDuckGo",
                        "Chhupa hua playback, private history aur browser"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ProfileSongRow(
            title = tr("Recently Played", "Recent"),
            kind = "recent",
            songs = recent,
            emptyText = tr("Nothing played recently", "Abhi kuch nahi suna"),
            onPlay = onPlay,
            onSeeAll = onSeeAll
        )

        ProfileSongRow(
            title = tr("Downloads", "Download"),
            kind = "download",
            songs = downloaded,
            emptyText = tr("No downloads yet", "Abhi koi download nahi"),
            onPlay = onPlay,
            onSeeAll = onSeeAll
        )

        ProfileSongRow(
            title = tr("Liked Songs", "Liked"),
            kind = "liked",
            songs = liked,
            emptyText = tr("No liked songs yet", "Abhi koi liked gaana nahi"),
            onPlay = onPlay,
            onSeeAll = onSeeAll
        )

        ProfileSectionTitle(tr("Following", "Follow"))
        if (follows.isEmpty()) {
            EmptyGlassNote(tr("Not following any channels yet", "Abhi kisi channel ko follow nahi kiya"))
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(follows) { ch ->
                    Column(
                        Modifier
                            .width(80.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenChannel(ch) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, neonGradientBrush(), CircleShape)
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (ch.avatar != null) {
                                AsyncImage(
                                    model = ch.avatar,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    ch.name.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            ch.name,
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        ProfileSectionTitle(tr("Playlists", "Playlist"))
        if (playlists.isEmpty()) {
            EmptyGlassNote(tr("No playlists yet", "Abhi koi playlist nahi"))
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(playlists) { p ->
                    Column(
                        Modifier
                            .width(168.dp)
                            .glassSurface(corner = 16.dp)
                            .clickable { onOpenPlaylist(p.id) }
                            .padding(8.dp)
                    ) {
                        AsyncImage(
                            model = p.thumb,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Text(
                            p.name,
                            modifier = Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            tr("${p.count} tracks", "${p.count} songs"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    SeeAllTile("${tr("See all", "Sab dekho")}\n${playlists.size}") {
                        onSeeAll("playlist")
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showPicker) {
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(tr("Profile avatar", "Profile photo")) },
            text = {
                Column {
                    (0 until 2).forEach { r ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            (0 until 4).forEach { c ->
                                val i = r * 4 + c
                                val sel = ProfileStore.avatar == i
                                DefaultAvatar(
                                    i,
                                    52.dp,
                                    Modifier
                                        .then(
                                            if (sel) Modifier.border(
                                                3.dp,
                                                n.accentEnd,
                                                CircleShape
                                            ) else Modifier
                                        )
                                        .clickable {
                                            ProfileStore.pickDefault(i)
                                            showPicker = false
                                        }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickPhoto.launch("image/*") }) {
                    Text(tr("Choose from gallery", "Gallery se photo"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(tr("Close", "Close")) }
            }
        )
    }
}

@Composable
private fun StatChip(
    count: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val n = MaterialTheme.neon
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(n.glassFill)
            .border(1.dp, n.glassBorderSoft, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = n.accentEnd
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileSectionTitle(title: String) {
    val n = MaterialTheme.neon
    Row(
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(17.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(n.accentStart, n.accentEnd)))
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyGlassNote(text: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .glassSurface(corner = 14.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SeeAllTile(label: String, onClick: () -> Unit) {
    val n = MaterialTheme.neon
    Box(
        Modifier
            .width(150.dp)
            .aspectRatio(16f / 11f)
            .glassSurface(corner = 16.dp, accentBorder = true)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = n.accentEnd
        )
    }
}

@Composable
private fun ProfileSongRow(
    title: String,
    kind: String,
    songs: List<Song>,
    emptyText: String,
    onPlay: (List<Song>, Int) -> Unit,
    onSeeAll: (String) -> Unit
) {
    ProfileSectionTitle(title)

    if (songs.isEmpty()) {
        EmptyGlassNote(emptyText)
        return
    }

    val shown = songs.take(10)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(shown.size) { i ->
            val s = shown[i]
            Column(
                Modifier
                    .width(166.dp)
                    .glassSurface(corner = 16.dp)
                    .clickable { onPlay(songs, i) }
                    .padding(8.dp)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = s.thumb,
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
                            .background(Color.Black.copy(alpha = 0.62f)),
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
                Text(
                    s.title,
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        item {
            SeeAllTile("${tr("See all", "Sab dekho")}\n${songs.size}") { onSeeAll(kind) }
        }
    }
}
