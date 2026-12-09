package com.you.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.you.music.R
import com.you.music.data.AudioTrackPref
import com.you.music.data.Channel
import com.you.music.data.Downloads
import com.you.music.data.History
import com.you.music.data.Likes
import com.you.music.data.MusicRepository
import com.you.music.data.PlaybackMode
import com.you.music.data.PlaybackSource
import com.you.music.data.Playlists
import com.you.music.data.Privacy
import com.you.music.data.Recommender
import com.you.music.data.SearchMode
import com.you.music.data.Song
import com.you.music.data.UiText
import com.you.music.data.VideoLibrary
import com.you.music.data.toMediaItem
import com.you.music.data.tr
import com.you.music.ui.theme.ThemeManager
import com.you.music.ui.theme.ThemeSettings
import com.you.music.ui.theme.neon
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val noiseWords = setOf(
    "official", "video", "audio", "lyrical", "lyrics", "lyric", "full",
    "song", "songs", "hd", "4k", "slowed", "reverb", "lofi", "status",
    "remix", "cover", "unplugged", "live", "version", "music", "from", "ft", "feat"
)

/** Normalizes a track title to detect duplicate uploads (audio/video/lyrical/slowed copies) */
private fun songFingerprint(title: String): String {
    val stripped = title.lowercase()
        .replace(Regex("\\(.*?\\)"), " ")
        .replace(Regex("\\[.*?\\]"), " ")
        .replace(Regex("#\\S+"), " ")
        .replace(Regex("\\s[-–|].*$"), " ")
        .replace(Regex("[^a-z0-9\\s]"), " ")
    val words = stripped.split(Regex("\\s+"))
        .filter { it.length >= 2 && it !in noiseWords }
        .take(4)
    return words.joinToString(" ").ifBlank { title.lowercase().trim() }
}

private fun isSameSongTitle(a: String, b: String): Boolean {
    if (a.isBlank() || b.isBlank()) return false
    if (a == b) return true
    if (a.length >= 6 && b.length >= 6 && (a.contains(b) || b.contains(a))) return true
    return false
}

class UiPlayerState {
    var mediaId by mutableStateOf("")
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var artwork by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
    var buffering by mutableStateOf(false)
    var hasMedia by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var error by mutableStateOf<String?>(null)
}

@Composable
fun rememberPlayerState(controller: MediaController?): UiPlayerState {
    val state = remember { UiPlayerState() }

    DisposableEffect(controller) {
        if (controller == null) {
            return@DisposableEffect onDispose { }
        }
        val sync = {
            state.hasMedia = controller.mediaItemCount > 0
            state.mediaId = controller.currentMediaItem?.mediaId ?: ""
            state.title = controller.mediaMetadata.title?.toString() ?: ""
            state.artist = controller.mediaMetadata.artist?.toString() ?: ""
            state.artwork = controller.mediaMetadata.artworkUri?.toString()
            Privacy.realOf(state.mediaId)?.let {
                state.title = it.title
                state.artist = it.artist
                state.artwork = it.thumb
            }
            state.isPlaying = controller.isPlaying
            state.buffering = controller.playbackState == Player.STATE_BUFFERING
            state.shuffle = controller.shuffleModeEnabled
            state.repeat = controller.repeatMode
            if (controller.isPlaying) state.error = null
        }
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                sync()
            }

            override fun onPlayerError(error: PlaybackException) {
                state.error = error.errorCodeName
            }
        }
        controller.addListener(listener)
        sync()
        onDispose { controller.removeListener(listener) }
    }

    LaunchedEffect(controller) {
        while (true) {
            controller?.let {
                state.position = it.currentPosition.coerceAtLeast(0L)
                state.duration = it.duration.coerceAtLeast(0L)
            }
            delay(400)
        }
    }
    return state
}

@Composable
fun MusicApp(
    controller: MediaController?,
    state: UiPlayerState,
    lastCrash: String?,
    settings: ThemeSettings,
    themeManager: ThemeManager
) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    RestoreVideoOnReturn(controller)

    // 0 = Video, 1 = Music, 2 = Profile
    var mainTab by remember { mutableIntStateOf(1) }
    var profileSection by remember { mutableStateOf<String?>(null) }
    var openChannel by remember { mutableStateOf<Channel?>(null) }
    var mixJob by remember { mutableStateOf<Job?>(null) }

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(SearchMode.ALL) }
    var showPlayer by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showWatch by remember { mutableStateOf(false) }
    var qualityTarget by remember { mutableStateOf<Song?>(null) }
    var miniVideoOff by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showBrowser by remember { mutableStateOf(false) }
    var browserQuery by remember { mutableStateOf("") }
    var crash by remember { mutableStateOf(lastCrash) }
    var tab by remember { mutableIntStateOf(0) }

    var collection by remember { mutableStateOf<Pair<String, List<Song>>?>(null) }

    var openPlaylistId by remember { mutableStateOf<String?>(null) }
    var addTarget by remember { mutableStateOf<Song?>(null) }
    var createThenAdd by remember { mutableStateOf<Song?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }

    val downloaded by Downloads.downloads.collectAsState()
    val progressMap by Downloads.progress.collectAsState()
    val dlError by Downloads.error.collectAsState()
    val liked by Likes.liked.collectAsState()
    val playlists by Playlists.all.collectAsState()
    val recent by History.recent.collectAsState()
    val videoDl by Downloads.videos.collectAsState()
    val videoMode by PlaybackMode.video.collectAsState()
    var inPip by remember { mutableStateOf(false) }
    PipEffect(
        enabled = videoMode && state.hasMedia && state.isPlaying,
        controller = controller,
        onChanged = { inPip = it }
    )
    val pendingDl by Downloads.pending.collectAsState()

    val openPlaylist = playlists.firstOrNull { it.id == openPlaylistId }
    val col = if (tab == 0 && !searchActive) collection else null

    val shown = when {
        col != null -> col.second
        tab == 0 -> results
        tab == 1 -> downloaded
        tab == 2 -> liked
        tab == 3 -> openPlaylist?.songs ?: emptyList()
        else -> recent
    }

    // Isolated 5-second history logger: Music stays in Music History, Video stays in VideoLibrary
    LaunchedEffect(state.mediaId) {
        if (state.mediaId.isNotEmpty()) {
            delay(5000)
            if (state.mediaId.isNotEmpty() && state.title.isNotEmpty()) {
                val played = Song(state.title, state.artist, state.mediaId, state.artwork)
                when {
                    Privacy.isActive() -> Privacy.logPlay(played, videoMode)
                    PlaybackSource.inVideoSection -> VideoLibrary.addRecent(played)
                    else -> History.add(played)
                }
            }
        }
    }

    val clearSearch: () -> Unit = {
        query = ""
        results = emptyList()
        status = ""
        searchActive = false
        collection = null
        focus.clearFocus()
    }

    BackHandler(enabled = col != null && mainTab == 1) { collection = null }
    BackHandler(enabled = tab == 3 && openPlaylist != null && mainTab == 1) { openPlaylistId = null }
    BackHandler(enabled = searchActive && tab == 0 && mainTab == 1) { clearSearch() }
    BackHandler(enabled = mainTab == 2 && profileSection != null) { profileSection = null }
    BackHandler(enabled = openChannel != null) { openChannel = null }
    BackHandler(enabled = showWatch) { showWatch = false }
    BackHandler(enabled = showPlayer) { showPlayer = false }
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = showPrivacy) { showPrivacy = false }

    val doSearch: () -> Unit = {
        if (query.isNotBlank()) {
            focus.clearFocus()
            tab = 0
            searchActive = true
            val m = mode
            scope.launch {
                status = UiText.pick("Searching...", "Search ho raha hai...")
                try {
                    results = MusicRepository.search(query, m)
                    status = if (results.isEmpty()) {
                        UiText.pick("No results found", "Kuch nahi mila")
                    } else ""
                } catch (e: Throwable) {
                    status = "Search error: ${e.javaClass.simpleName}: ${e.message}"
                }
            }
        }
    }

    val playRaw: (List<Song>, Int) -> Unit = { list, index ->
        controller?.let { c ->
            c.setMediaItems(list.map { it.toMediaItem() }, index, 0L)
            c.prepare()
            c.play()
        }
    }

    val playList: (List<Song>, Int) -> Unit = { list, index ->
        mixJob?.cancel()
        PlaybackSource.inVideoSection = false
        AudioTrackPref.clear()
        PlaybackMode.set(controller, false, reload = false)
        playRaw(list, index)
    }

    /**
     * Smart Radio Mix: plays the chosen track immediately, then fetches and queues up to 18
     * diverse related songs in the background while filtering out duplicate audio/video/remix
     * versions of the same song!
     */
    val playWithMix: (Song) -> Unit = { song ->
        mixJob?.cancel()
        PlaybackSource.inVideoSection = false
        AudioTrackPref.clear()
        PlaybackMode.set(controller, false, reload = false)
        controller?.let { c ->
            c.setMediaItem(song.toMediaItem())
            c.prepare()
            c.play()
        }
        mixJob = scope.launch {
            val seedFp = songFingerprint(song.title)
            val related = try {
                Recommender.related(song.url, minSec = 60L, maxSec = 600L)
            } catch (_: Throwable) {
                emptyList()
            }
            val fallback = if (related.size < 6) {
                try {
                    Recommender.forYou(null, music = true, count = 15)
                } catch (_: Throwable) {
                    emptyList()
                }
            } else emptyList()

            val seenUrls = HashSet<String>().apply { add(song.url) }
            val seenFps = ArrayList<String>().apply { add(seedFp) }
            val artistCounts = HashMap<String, Int>()
            val mix = ArrayList<Song>()

            for (cand in related + fallback) {
                if (!seenUrls.add(cand.url)) continue
                val fp = songFingerprint(cand.title)
                if (seenFps.any { isSameSongTitle(it, fp) }) continue
                val artistCount = artistCounts[cand.artist] ?: 0
                if (artistCount >= 2) continue
                artistCounts[cand.artist] = artistCount + 1
                seenFps.add(fp)
                mix.add(cand)
                if (mix.size >= 18) break
            }

            if (mix.isNotEmpty()) {
                controller?.let { c ->
                    if (c.currentMediaItem?.mediaId == song.url) {
                        c.addMediaItems(mix.map { it.toMediaItem() })
                    }
                }
            }
        }
    }

    val playNext: (Song) -> Unit = { song ->
        controller?.let { c ->
            if (c.mediaItemCount == 0) {
                PlaybackSource.inVideoSection = false
                c.setMediaItem(song.toMediaItem())
                c.prepare()
            } else {
                c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
            }
        }
    }

    val addToQueue: (Song) -> Unit = { song ->
        controller?.let { c ->
            if (c.mediaItemCount == 0) {
                PlaybackSource.inVideoSection = false
                c.setMediaItem(song.toMediaItem())
                c.prepare()
            } else {
                c.addMediaItem(song.toMediaItem())
            }
        }
    }

    val toggle: () -> Unit = {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    val playVideos: (List<Song>, Int) -> Unit = { list, index ->
        mixJob?.cancel()
        PlaybackSource.inVideoSection = true
        AudioTrackPref.clear()
        PlaybackMode.set(controller, true, reload = false)
        playRaw(list, index)
        miniVideoOff = false
        showWatch = true
    }

    val isHome = tab == 0 && !searchActive && col == null
    val infoLine = state.error?.let { "Player error: $it" } ?: dlError ?: status
    val currentPlaylistId = if (tab == 3) openPlaylist?.id else null

    if (inPip) {
        VideoSurface(controller, Modifier.fillMaxSize())
    } else {
        NeonBackdrop {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(Modifier.weight(1f)) {
                    if (mainTab == 0) {
                        VideoScreen(
                            downloadedVideos = videoDl,
                            pending = pendingDl,
                            onPlay = { list, index -> playVideos(list, index) },
                            onBrowser = { q ->
                                browserQuery = q
                                showBrowser = true
                            },
                            onDownload = { qualityTarget = it },
                            onSettings = { showSettings = true },
                            modifier = Modifier.weight(1f)
                        )
                    } else if (mainTab == 2) {
                        val sec = profileSection
                        if (sec == null) {
                            ProfileScreen(
                                recent = recent,
                                downloaded = downloaded,
                                liked = liked,
                                playlists = playlists.map {
                                    PlaylistCard(
                                        it.id,
                                        it.name,
                                        it.songs.firstOrNull()?.thumb,
                                        it.songs.size
                                    )
                                },
                                onPlay = { list, index -> playList(list, index) },
                                onSeeAll = { kind ->
                                    if (kind == "playlist") {
                                        mainTab = 1
                                        tab = 3
                                        openPlaylistId = null
                                        searchActive = false
                                        collection = null
                                    } else {
                                        profileSection = kind
                                    }
                                },
                                onPrivacy = { showPrivacy = true },
                                onOpenChannel = { ch -> openChannel = ch },
                                onOpenPlaylist = { id ->
                                    mainTab = 1
                                    tab = 3
                                    openPlaylistId = id
                                    searchActive = false
                                    collection = null
                                },
                                onSettings = { showSettings = true }
                            )
                        } else if (sec == "download") {
                            DownloadScreen(
                                songs = downloaded,
                                videos = videoDl,
                                pending = pendingDl,
                                onBack = { profileSection = null },
                                onPlaySong = { list, index -> playList(list, index) },
                                onPlayVideo = { list, index -> playVideos(list, index) },
                                onDeleteSong = { Downloads.remove(it) },
                                onDeleteVideo = { Downloads.removeVideo(it) },
                                onPause = { Downloads.pause(it) },
                                onResume = { Downloads.resume(it) },
                                onCancel = { Downloads.cancel(it) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            val list = when (sec) {
                                "recent" -> recent
                                "liked" -> liked
                                else -> downloaded
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIconButton(onClick = { profileSection = null }) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    when (sec) {
                                        "recent" -> tr("Recent", "Recent")
                                        "liked" -> tr("Liked Songs", "Liked Gaane")
                                        else -> tr("Downloads", "Download")
                                    },
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            LazyColumn(Modifier.weight(1f)) {
                                itemsIndexed(list) { index, song ->
                                    TrackItem(
                                        song = song,
                                        isDownloaded = downloaded.any { it.url == song.url },
                                        progress = progressMap[song.url],
                                        onClick = {
                                            if (sec == "recent") playWithMix(song)
                                            else playList(list, index)
                                        },
                                        onPlayNext = { playNext(song) },
                                        onAddToQueue = { addToQueue(song) },
                                        onDownloadToggle = { Downloads.toggle(song) },
                                        isLiked = liked.any { it.url == song.url },
                                        onLikeToggle = { Likes.toggle(song) },
                                        onAddToPlaylist = { addTarget = song },
                                        onRemove = null
                                    )
                                }
                            }
                        }
                    } else {
                        // Music Tab Top Brand Bar
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_art),
                                contentDescription = "LuxePlay Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        1.dp,
                                        neonGradientBrush(),
                                        RoundedCornerShape(10.dp)
                                    )
                            )
                            Spacer(Modifier.width(10.dp))
                            NeonBrandTitle(fontSize = 22.sp)
                            Spacer(Modifier.weight(1f))
                            GlassIconButton(onClick = { showSettings = true }, size = 40.dp) {
                                Icon(
                                    Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        NeonSearchBar(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = tr("Search songs, artists, videos...", "Gaana ya artist search karo..."),
                            showClear = query.isNotEmpty() || searchActive,
                            onClear = clearSearch,
                            onSearch = doSearch,
                            onDoubleTapIcon = {
                                browserQuery = query
                                showBrowser = true
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        val c = crash
                        if (c != null) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .glassSurface(corner = 18.dp, strong = true)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    tr("Last crash report:", "Last crash (screenshot bhejo):"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                SelectionContainer {
                                    Text(
                                        c.take(2500),
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 200.dp)
                                            .verticalScroll(rememberScrollState())
                                            .padding(vertical = 8.dp),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Button(onClick = { crash = null }) { Text(tr("Dismiss", "Close")) }
                            }
                        }

                        Row(
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NeonChip(
                                selected = tab == 0,
                                label = tr("Home", "Home"),
                                icon = Icons.Rounded.Home,
                                onClick = {
                                    tab = 0
                                    searchActive = false
                                    collection = null
                                }
                            )
                            NeonChip(
                                selected = tab == 1,
                                label = "${tr("Offline", "Offline")} ${downloaded.size}",
                                icon = Icons.Rounded.DownloadDone,
                                onClick = { tab = 1 }
                            )
                            NeonChip(
                                selected = tab == 2,
                                label = "${tr("Liked", "Liked")} ${liked.size}",
                                icon = Icons.Rounded.Favorite,
                                onClick = { tab = 2 }
                            )
                            NeonChip(
                                selected = tab == 3,
                                label = "${tr("Playlists", "Playlists")} ${playlists.size}",
                                icon = Icons.Rounded.QueueMusic,
                                onClick = {
                                    tab = 3
                                    openPlaylistId = null
                                }
                            )
                            NeonChip(
                                selected = tab == 4,
                                label = tr("Recent", "Recent"),
                                icon = Icons.Rounded.History,
                                onClick = { tab = 4 }
                            )
                        }

                        if (isHome) {
                            HomeScreen(
                                onPlay = { list, index ->
                                    val chosen = list.getOrNull(index)
                                    if (chosen != null) playWithMix(chosen)
                                    else playList(list, index)
                                },
                                onOpenCollection = { title, songs -> collection = title to songs },
                                modifier = Modifier.weight(1f)
                            )
                        } else if (tab == 3 && openPlaylist == null) {
                            Column(Modifier.weight(1f)) {
                                NeonChip(
                                    selected = false,
                                    label = tr("Import from YouTube link", "YouTube link se import karo"),
                                    icon = Icons.Rounded.Link,
                                    onClick = { showImport = true },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )
                                PlaylistList(
                                    playlists = playlists,
                                    onOpen = { openPlaylistId = it },
                                    onNew = {
                                        createThenAdd = null
                                        showCreate = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            if (searchActive && tab == 0) {
                                Row(
                                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        SearchMode.ALL to tr("All", "All"),
                                        SearchMode.SONGS to tr("Songs", "Songs"),
                                        SearchMode.VIDEOS to tr("Videos", "Videos")
                                    ).forEach { (m, label) ->
                                        NeonChip(
                                            selected = mode == m,
                                            label = label,
                                            onClick = {
                                                mode = m
                                                doSearch()
                                            }
                                        )
                                    }
                                }
                            }

                            if (col != null) {
                                CollectionHeader(
                                    name = col.first,
                                    onBack = { collection = null },
                                    onPlayAll = {
                                        if (col.second.isNotEmpty()) playList(col.second, 0)
                                    }
                                )
                            }

                            if (tab == 3 && openPlaylist != null) {
                                PlaylistHeader(
                                    name = openPlaylist.name,
                                    onBack = { openPlaylistId = null },
                                    onPlayAll = {
                                        if (openPlaylist.songs.isNotEmpty()) playList(openPlaylist.songs, 0)
                                    },
                                    onDelete = {
                                        Playlists.delete(openPlaylist.id)
                                        openPlaylistId = null
                                    }
                                )
                            }

                            if (infoLine.isNotBlank()) {
                                Text(
                                    infoLine,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val emptyText = when {
                                tab == 1 && downloaded.isEmpty() ->
                                    tr(
                                        "No offline downloads yet. Tap the 3-dot menu on any track to download.",
                                        "Abhi koi download nahi. Gaane ke 3-dot menu se Download dabao."
                                    )
                                tab == 2 && liked.isEmpty() ->
                                    tr(
                                        "No liked tracks yet. Tap the heart icon in the player.",
                                        "Abhi koi liked gaana nahi. Player me ♥ dabao."
                                    )
                                tab == 3 && openPlaylist != null && openPlaylist.songs.isEmpty() ->
                                    tr(
                                        "This playlist is empty. Use the 3-dot menu on any song to add it here.",
                                        "Ye playlist khali hai. Gaane ke 3-dot menu se Add to playlist karo."
                                    )
                                tab == 4 && recent.isEmpty() ->
                                    tr(
                                        "Nothing played yet. Songs played for 5+ seconds appear here.",
                                        "Abhi kuch nahi suna. Jo gaana 5 second se zyada sunoge, yahan aayega."
                                    )
                                else -> null
                            }
                            if (emptyText != null) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                        .glassSurface(corner = 18.dp)
                                        .padding(16.dp)
                                ) {
                                    Text(
                                        emptyText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val useSmartMix = (tab == 0 && searchActive) || tab == 4
                            LazyColumn(Modifier.weight(1f)) {
                                itemsIndexed(shown) { index, song ->
                                    TrackItem(
                                        song = song,
                                        isDownloaded = downloaded.any { it.url == song.url },
                                        progress = progressMap[song.url],
                                        onClick = {
                                            if (useSmartMix) playWithMix(song)
                                            else playList(shown, index)
                                        },
                                        onPlayNext = { playNext(song) },
                                        onAddToQueue = { addToQueue(song) },
                                        onDownloadToggle = { Downloads.toggle(song) },
                                        isLiked = liked.any { it.url == song.url },
                                        onLikeToggle = { Likes.toggle(song) },
                                        onAddToPlaylist = { addTarget = song },
                                        onRemove = currentPlaylistId?.let { pid ->
                                            { Playlists.removeSong(pid, song.url) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating MiniPlayer / MiniVideoBar
                AnimatedVisibility(
                    visible = state.hasMedia,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut()
                ) {
                    if (videoMode && !showWatch && !showPlayer && !miniVideoOff) {
                        MiniVideoBar(
                            state = state,
                            controller = controller,
                            onOpen = { showWatch = true },
                            onClose = {
                                mixJob?.cancel()
                                controller?.let { c ->
                                    c.stop()
                                    c.clearMediaItems()
                                }
                                AudioTrackPref.clear()
                                PlaybackMode.set(controller, false, reload = false)
                                PlaybackSource.inVideoSection = false
                                miniVideoOff = true
                            }
                        )
                    } else {
                        MiniPlayer(
                            state = state,
                            onOpen = { showPlayer = true },
                            onToggle = toggle,
                            onNext = { controller?.seekToNextMediaItem() },
                            onPrev = { controller?.seekToPreviousMediaItem() }
                        )
                    }
                }

                NeonBottomBar(
                    selectedTab = mainTab,
                    onSelect = { mainTab = it }
                )
            }

            // Channel Page Overlay
            val ch = openChannel
            if (ch != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.neon.surfaceDeep)
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    ChannelScreen(
                        channel = ch,
                        downloadedVideos = videoDl,
                        pending = pendingDl,
                        onBack = { openChannel = null },
                        onPlay = { list, index -> playVideos(list, index) },
                        onDownload = { qualityTarget = it }
                    )
                }
            }

            AnimatedVisibility(
                visible = showWatch,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.neon.surfaceDeep)
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    WatchScreen(
                        state = state,
                        controller = controller,
                        downloadedVideos = videoDl,
                        pending = pendingDl,
                        onClose = { showWatch = false },
                        onDownload = { qualityTarget = it },
                        onOpenChannel = { targetChannel ->
                            showWatch = false
                            openChannel = targetChannel
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = showPlayer,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.neon.surfaceDeep)
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    NowPlayingScreen(state, controller, onClose = { showPlayer = false })
                }
            }

            AnimatedVisibility(
                visible = showSettings,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.neon.surfaceDeep)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    SettingsScreen(settings, themeManager, onClose = { showSettings = false })
                }
            }

            if (showPrivacy) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.neon.surfaceDeep)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    PrivacyScreen(
                        controller = controller,
                        onClose = { showPrivacy = false },
                        onBrowser = {
                            browserQuery = ""
                            showBrowser = true
                        },
                        onPlay = { s, v ->
                            if (v) {
                                showPrivacy = false
                                playVideos(listOf(s), 0)
                            } else {
                                playWithMix(s)
                            }
                        }
                    )
                }
            }

            if (showBrowser) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.neon.surfaceDeep)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    BrowserScreen(
                        initialQuery = browserQuery,
                        onClose = { showBrowser = false }
                    )
                }
            }

            val qt = qualityTarget
            if (qt != null) {
                VideoQualityDialog(
                    song = qt,
                    onDismiss = { qualityTarget = null },
                    onPick = { q ->
                        Downloads.downloadVideo(qt, q)
                        qualityTarget = null
                    }
                )
            }

            val target = addTarget
            if (target != null) {
                AddToPlaylistDialog(
                    playlists = playlists,
                    onDismiss = { addTarget = null },
                    onPick = { id ->
                        Playlists.addSong(id, target)
                        addTarget = null
                    },
                    onNew = {
                        createThenAdd = target
                        addTarget = null
                        showCreate = true
                    }
                )
            }

            if (showCreate) {
                CreatePlaylistDialog(
                    onDismiss = {
                        showCreate = false
                        createThenAdd = null
                    },
                    onCreate = { name ->
                        val id = Playlists.create(name)
                        createThenAdd?.let { Playlists.addSong(id, it) }
                        createThenAdd = null
                        showCreate = false
                    }
                )
            }

            if (showImport) {
                ImportPlaylistDialog(
                    onDismiss = { showImport = false },
                    onDone = { showImport = false }
                )
            }
        }
    }
}

@Composable
private fun NeonSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showClear: Boolean,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    onDoubleTapIcon: () -> Unit,
    modifier: Modifier = Modifier
) {
    val n = MaterialTheme.neon
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .glassSurface(corner = 24.dp, strong = focused, accentBorder = focused)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = if (focused) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(20.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onDoubleTapIcon() })
                }
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(n.accentEnd),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (showClear) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NeonBottomBar(
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(26.dp)
    val items = listOf(
        Triple(0, tr("Video", "Video"), Icons.Rounded.SmartDisplay),
        Triple(1, tr("Music", "Music"), Icons.Rounded.MusicNote),
        Triple(2, tr("Profile", "Profile"), Icons.Rounded.Person)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
            .clip(shape)
            .background(n.glassFillStrong, shape)
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(
                        n.glassBorderSoft,
                        n.accentStart.copy(alpha = 0.35f),
                        n.accentEnd.copy(alpha = 0.35f),
                        n.glassBorderSoft
                    )
                ),
                shape
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (index, label, icon) ->
            NeonNavItem(
                selected = selectedTab == index,
                label = label,
                icon = icon,
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NeonNavItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onAccent = neonOnAccent()
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.94f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navScale"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "navColor"
    )
    val pillShape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(pillShape)
            .then(
                if (selected) {
                    Modifier.background(neonGradientBrush(), pillShape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun CollectionHeader(
    name: String,
    onBack: () -> Unit,
    onPlayAll: () -> Unit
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
    }
}
