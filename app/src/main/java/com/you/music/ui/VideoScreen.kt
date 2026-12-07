package com.you.music.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.you.music.R
import com.you.music.data.AppLanguage
import com.you.music.data.Downloads
import com.you.music.data.Lang
import com.you.music.data.MusicRepository
import com.you.music.data.Pending
import com.you.music.data.Recommender
import com.you.music.data.SearchMode
import com.you.music.data.Song
import com.you.music.data.UiText
import com.you.music.data.VideoLayout
import com.you.music.data.VideoLibrary
import com.you.music.data.tr
import com.you.music.ui.theme.neon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Persists video tab & search state across bottom-tab switches */
object VideoState {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var query by mutableStateOf("")
    var searchActive by mutableStateOf(false)
    var searchResults by mutableStateOf<List<Song>>(emptyList())

    var tabKey by mutableStateOf("Home")
    var lists by mutableStateOf<Map<String, List<Song>>>(emptyMap())
    var loaded by mutableStateOf(setOf<String>())
    var loading by mutableStateOf(setOf<String>())
    var status by mutableStateOf("")
}

private class Topic(
    val label: String,
    val words: List<String>,
    val qHi: String,
    val qEn: String
)

private val allTopics = listOf(
    Topic("Free Fire", listOf("free fire", "freefire", "garena"), "free fire gameplay hindi", "free fire gameplay"),
    Topic("BGMI", listOf("bgmi", "pubg"), "bgmi gameplay hindi", "pubg mobile gameplay"),
    Topic("Minecraft", listOf("minecraft"), "minecraft hindi gameplay", "minecraft gameplay"),
    Topic("GTA", listOf("gta", "vice city"), "gta 6 gameplay hindi", "gta 6 gameplay"),
    Topic("Gaming", listOf("gameplay", "gaming", "gamer", "walkthrough"), "gaming videos hindi", "gaming videos"),
    Topic("Cricket", listOf("cricket", "ipl", "t20", "kohli", "rohit"), "cricket highlights hindi", "cricket highlights"),
    Topic("Fun", listOf("funny", "comedy", "prank", "roast", "meme"), "funny comedy videos hindi", "funny videos compilation"),
    Topic("Music", listOf("official video", "music video", "song", "lyrical", "remix"), "new hindi songs video", "new english songs official video"),
    Topic("News", listOf("news", "breaking", "live update"), "aaj ki taza khabar", "world news today"),
    Topic("Tech", listOf("tech", "review", "unboxing", "smartphone", "iphone"), "tech review hindi", "tech review"),
    Topic("Anime", listOf("anime", "naruto", "one piece"), "anime hindi dubbed", "anime episode"),
    Topic("Cooking", listOf("recipe", "cooking", "kitchen"), "recipe hindi", "easy recipes"),
    Topic("Movies", listOf("trailer", "movie", "web series"), "movie trailer hindi", "movie trailer")
)

private val fixedLabels = listOf("Gaming", "Fun", "Music", "News")

/** Builds personalized Video tabs strictly from Video-section watch history, likes & video downloads */
private fun computeTabs(
    videoRecent: List<Song>,
    videoLiked: List<Song>,
    videoDownloads: List<Song>
): Pair<List<String>, List<Topic>> {
    val texts = (videoRecent.take(60) + videoLiked + videoDownloads)
        .map { (it.title + " " + it.artist).lowercase() }

    val counts = allTopics.associateWith { t ->
        texts.count { x -> t.words.any { w -> x.contains(w) } }
    }
    val dyn = allTopics
        .filter { (counts[it] ?: 0) >= 2 }
        .sortedByDescending { counts[it] ?: 0 }
        .take(4)
    val dynLabels = dyn.map { it.label }
    val tabs = listOf("Home", "NEW", "Rec", "Trending") +
        dynLabels +
        fixedLabels.filter { it !in dynLabels }
    return tabs to dyn
}

private suspend fun safeList(block: suspend () -> List<Song>): List<Song> =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        emptyList()
    }

private suspend fun searchVideos(q: String): List<Song> =
    MusicRepository.search(q, SearchMode.VIDEOS)

private fun interleave(vararg lists: List<Song>): List<Song> {
    val out = ArrayList<Song>()
    val seen = HashSet<String>()
    var i = 0
    while (lists.any { i < it.size }) {
        for (l in lists) {
            if (i < l.size && seen.add(l[i].url)) out.add(l[i])
        }
        i++
    }
    return out
}

private suspend fun fetchHome(ctx: Context, hindi: Boolean, dyn: List<Topic>): List<Song> =
    coroutineScope {
        val a = async { safeList { Recommender.forYou(ctx, music = false, count = 20) } }
        val b = async {
            safeList {
                searchVideos(if (hindi) "trending hindi video today" else "trending videos today")
            }
        }
        val c = async {
            val t = dyn.firstOrNull()
            if (t == null) emptyList() else safeList { searchVideos(if (hindi) t.qHi else t.qEn) }
        }
        interleave(a.await(), c.await(), b.await())
    }

private suspend fun fetchByKey(ctx: Context, key: String, dyn: List<Topic>): List<Song> {
    val hindi = AppLanguage.current.value == Lang.HINDI
    return when (key) {
        "Home" -> fetchHome(ctx, hindi, dyn)
        "NEW" -> searchVideos(
            if (hindi) "new trending videos india 2026" else "new trending videos 2026"
        )
        "Rec" -> {
            val rec = safeList { Recommender.forYou(ctx, music = false) }
            if (rec.size >= 6) rec
            else searchVideos(
                if (hindi) "popular hindi videos" else "popular entertainment videos"
            )
        }
        "Trending" -> searchVideos(
            if (hindi) "trending hindi video today" else "trending videos today"
        )
        else -> {
            val t = allTopics.firstOrNull { it.label == key }
            if (t == null) emptyList() else searchVideos(if (hindi) t.qHi else t.qEn)
        }
    }
}

@Composable
fun VideoScreen(
    downloadedVideos: List<Song>,
    pending: List<Pending>,
    onPlay: (List<Song>, Int) -> Unit,
    onDownload: (Song) -> Unit,
    onSettings: () -> Unit,
    onBrowser: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    VideoLayout.init(ctx)
    VideoLibrary.init(ctx)
    val big by VideoLayout.bigList.collectAsState()
    val videoRecent by VideoLibrary.recent.collectAsState()
    val videoLiked by VideoLibrary.liked.collectAsState()
    val focus = LocalFocusManager.current

    val computed = remember(videoRecent.size, videoLiked.size, downloadedVideos.size) {
        computeTabs(videoRecent, videoLiked, downloadedVideos)
    }
    val tabs = computed.first
    val dyn = computed.second

    val loadTab: (String, Boolean) -> Unit = { key, force ->
        if ((force || key !in VideoState.loaded) && key !in VideoState.loading) {
            VideoState.loading = VideoState.loading + key
            VideoState.status = ""
            VideoState.scope.launch {
                try {
                    val res = fetchByKey(ctx, key, dyn)
                    VideoState.lists = VideoState.lists + (key to res)
                    VideoState.loaded = VideoState.loaded + key
                    if (res.isEmpty()) {
                        VideoState.status = UiText.pick(
                            "Nothing found. Tap the tab again to retry.",
                            "Kuch nahi mila. Tab dobara dabao."
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    VideoState.status = "Error: ${e.javaClass.simpleName}: ${e.message}"
                } finally {
                    VideoState.loading = VideoState.loading - key
                }
            }
        }
    }

    val runSearch: (String) -> Unit = { q ->
        if (q.isNotBlank()) {
            focus.clearFocus()
            VideoState.searchActive = true
            VideoState.status = UiText.pick("Searching...", "Search ho raha hai...")
            VideoState.scope.launch {
                try {
                    VideoState.searchResults = searchVideos(q)
                    VideoState.status = if (VideoState.searchResults.isEmpty()) {
                        UiText.pick("No videos found", "Kuch nahi mila")
                    } else ""
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    VideoState.status = "Search error: ${e.javaClass.simpleName}: ${e.message}"
                }
            }
        }
    }

    LaunchedEffect(VideoState.tabKey) {
        if (VideoState.tabKey !in tabs) VideoState.tabKey = "Home"
        loadTab(VideoState.tabKey, false)
    }

    val list = if (VideoState.searchActive) VideoState.searchResults
    else VideoState.lists[VideoState.tabKey] ?: emptyList()
    val isLoading = !VideoState.searchActive && VideoState.tabKey in VideoState.loading

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_art),
                contentDescription = "MyMusic Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, neonGradientBrush(), RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = tr("Videos", "Videos"),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            Spacer(Modifier.weight(1f))
            GlassIconButton(
                onClick = { VideoLayout.set(ctx, !big) },
                size = 40.dp
            ) {
                Icon(
                    imageVector = if (big) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                    contentDescription = "Toggle layout",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            GlassIconButton(onClick = onSettings, size = 40.dp) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        VideoSearchBar(
            value = VideoState.query,
            onValueChange = { VideoState.query = it },
            placeholder = tr("Search videos, gaming, news...", "Video search karo..."),
            showClear = VideoState.query.isNotEmpty() || VideoState.searchActive,
            onClear = {
                VideoState.query = ""
                VideoState.searchActive = false
                VideoState.status = ""
                focus.clearFocus()
            },
            onSearch = { runSearch(VideoState.query) },
            onDoubleTapIcon = { onBrowser(VideoState.query) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        if (!VideoState.searchActive) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs) { key ->
                    NeonChip(
                        selected = VideoState.tabKey == key,
                        label = key,
                        onClick = {
                            if (VideoState.tabKey == key) loadTab(key, true)
                            else VideoState.tabKey = key
                        }
                    )
                }
            }
        }

        if (isLoading && list.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = n.accentEnd,
                trackColor = Color.Transparent
            )
        }

        if (VideoState.status.isNotBlank()) {
            Text(
                VideoState.status,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isLoading && list.isEmpty()) {
            VideoShimmerSkeleton(big = big, modifier = Modifier.weight(1f))
        } else if (big) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                itemsIndexed(list) { index, v ->
                    val saved = downloadedVideos.any { it.url == v.url }
                    val pend = pending.firstOrNull { it.video && it.song.url == v.url }
                    BigVideoCard(
                        video = v,
                        saved = saved,
                        pending = pend,
                        onClick = { onPlay(list, index) },
                        onDownload = { onDownload(v) }
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                itemsIndexed(list) { index, v ->
                    val saved = downloadedVideos.any { it.url == v.url }
                    val pend = pending.firstOrNull { it.video && it.song.url == v.url }
                    GridVideoCard(
                        video = v,
                        saved = saved,
                        pending = pend,
                        onClick = { onPlay(list, index) },
                        onDownload = { onDownload(v) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoSearchBar(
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
private fun VideoShimmerSkeleton(big: Boolean, modifier: Modifier = Modifier) {
    if (big) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            repeat(3) {
                Column {
                    ShimmerBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f), corner = 18.dp)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShimmerBox(Modifier.size(36.dp), corner = 18.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            ShimmerBox(Modifier.fillMaxWidth(0.88f).height(14.dp), corner = 6.dp)
                            Spacer(Modifier.height(6.dp))
                            ShimmerBox(Modifier.fillMaxWidth(0.45f).height(11.dp), corner = 6.dp)
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            repeat(3) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(2) {
                        Column(Modifier.weight(1f)) {
                            ShimmerBox(Modifier.fillMaxWidth().aspectRatio(16f / 9f), corner = 14.dp)
                            Spacer(Modifier.height(8.dp))
                            ShimmerBox(Modifier.fillMaxWidth(0.9f).height(12.dp), corner = 6.dp)
                            Spacer(Modifier.height(5.dp))
                            ShimmerBox(Modifier.fillMaxWidth(0.5f).height(10.dp), corner = 6.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigVideoCard(
    video: Song,
    saved: Boolean,
    pending: Pending?,
    onClick: () -> Unit,
    onDownload: () -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    val imgModel = remember(video.thumb) {
        ImageRequest.Builder(ctx).data(video.thumb).crossfade(300).build()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(corner = 20.dp, strong = false)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = imgModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (saved || pending != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(1.dp, n.accentStart.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (saved) tr("Offline", "Saved")
                        else "${if (pending!!.paused) "⏸ " else ""}${(pending.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(n.accentStart.copy(alpha = 0.30f), n.accentEnd.copy(alpha = 0.25f))
                        )
                    )
                    .border(1.dp, n.glassBorderSoft, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = video.artist.take(1).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = video.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            GlassIconButton(
                onClick = { if (!saved && pending == null) onDownload() },
                size = 36.dp,
                accented = saved
            ) {
                Icon(
                    imageVector = if (saved) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = "Download",
                    tint = if (saved) neonOnAccent() else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GridVideoCard(
    video: Song,
    saved: Boolean,
    pending: Pending?,
    onClick: () -> Unit,
    onDownload: () -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    val imgModel = remember(video.thumb) {
        ImageRequest.Builder(ctx).data(video.thumb).crossfade(300).build()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(corner = 16.dp, strong = false)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = imgModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (saved || pending != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (saved) "✓" else "${(pending!!.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = n.accentEnd
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = video.artist,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(
                    onClick = { if (!saved && pending == null) onDownload() },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = if (saved) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        contentDescription = "Download",
                        tint = if (saved) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
