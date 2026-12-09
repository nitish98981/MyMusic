package com.you.music.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.you.music.data.AppLanguage
import com.you.music.data.ArtistEntry
import com.you.music.data.Category
import com.you.music.data.History
import com.you.music.data.HomeRepository
import com.you.music.data.Lang
import com.you.music.data.Song
import com.you.music.data.tr
import com.you.music.ui.theme.neon
import kotlinx.coroutines.launch
import java.util.Calendar

private fun String.sized(px: Int): String =
    replace(Regex("=w\\d+-h\\d+"), "=w$px-h$px")

private fun String.avatar(): String =
    replace(Regex("=s\\d+"), "=s300")

@Composable
fun HomeScreen(
    onPlay: (List<Song>, Int) -> Unit,
    onOpenCollection: (String, List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    val langState by AppLanguage.current.collectAsState()
    val recent by History.recent.collectAsState()
    val lang = langState ?: Lang.HINDI
    var data by remember(lang) { mutableStateOf(HomeRepository.cachedData(lang)) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(lang, reloadKey) {
        if (reloadKey > 0) data = null
        if (data == null) {
            data = HomeRepository.load(lang, force = reloadKey > 0)
        }
    }

    val cfg = remember(lang) { HomeRepository.config(lang) }
    val allCategories = remember(cfg) {
        val out = ArrayList<Category>()
        val maxCols = cfg.rows.maxOfOrNull { it.size } ?: 0
        for (col in 0 until maxCols) {
            for (row in cfg.rows) {
                if (col < row.size) out.add(row[col])
            }
        }
        out
    }

    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..11 -> tr("Good morning", "Good morning")
        in 12..16 -> tr("Good afternoon", "Good afternoon")
        in 17..21 -> tr("Good evening", "Good evening")
        else -> tr("Late night vibes", "Late night vibes")
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        // Greeting + Refresh Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    Text(
                        text = tr("Curated for your vibe", "Aaj ka vibe set karo"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GlassIconButton(
                    onClick = { reloadKey++ },
                    size = 38.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        val d = data
        when {
            d == null -> item { HomeShimmerSkeleton() }

            d.isEmpty -> item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .glassSurface(corner = 22.dp, strong = false)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tr(
                            "Couldn't load Home. Check your internet connection.",
                            "Home load nahi hua. Internet check karo."
                        ),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    NeonGradientButton(
                        text = tr("Retry", "Dobara try karo"),
                        icon = Icons.Rounded.Refresh,
                        onClick = { reloadKey++ }
                    )
                }
            }

            else -> {
                // Quick Picks 2-Column Glass Grid
                val quickSource = if (recent.size >= 4) recent.take(6) else d.recommended.take(4)
                if (quickSource.isNotEmpty()) {
                    item {
                        QuickPicksGrid(
                            songs = quickSource,
                            onPlay = onPlay
                        )
                    }
                }

                // Featured Hit Carousel
                if (d.hits.isNotEmpty()) {
                    item { SectionTitle(tr("Featured Hits", "Hit Songs")) }
                    item { HitCarousel(d.hits, onPlay) }
                }

                if (d.recommended.isNotEmpty()) {
                    item { SectionTitle(tr("Made For You", "Recommended")) }
                    item { SongRow(d.recommended, onPlay) }
                }
                if (d.fresh.isNotEmpty()) {
                    item { SectionTitle(tr("Fresh Drops", "New Songs")) }
                    item { SongRow(d.fresh, onPlay) }
                }
                if (d.popular.isNotEmpty()) {
                    item { SectionTitle(tr("Trending Today", "Today Popular")) }
                    item { SongRow(d.popular, onPlay) }
                }

                // Direct Playable Song Card Rows for every Mood & Genre (Bollywood, Sad, Bhojpuri, Party, Hollywood, Happy, etc.)
                items(allCategories, key = { it.query }) { category ->
                    GenreSongSection(
                        category = category,
                        onPlay = onPlay,
                        onSeeAll = { list -> onOpenCollection(category.title, list) }
                    )
                }

                item { SectionTitle(tr("Top Artists", "Artists")) }
                item { ArtistRow(cfg.artists, onOpenCollection) }
            }
        }
    }
}

/** Lazy-loaded horizontal Song Card row for each genre/mood slot (exact same style as Trending Today) */
@Composable
private fun GenreSongSection(
    category: Category,
    onPlay: (List<Song>, Int) -> Unit,
    onSeeAll: (List<Song>) -> Unit
) {
    var songs by remember(category.query) {
        mutableStateOf(HomeRepository.peekCollection(category.query))
    }

    LaunchedEffect(category.query) {
        if (songs == null) {
            songs = HomeRepository.collection(category.query)
        }
    }

    val list = songs
    if (list != null && list.isEmpty()) return

    SectionTitle(
        text = category.title,
        actionLabel = if (!list.isNullOrEmpty()) tr("See all", "Sab dekho") else null,
        onAction = if (!list.isNullOrEmpty()) { { onSeeAll(list) } } else null
    )

    if (list == null) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(4) {
                Column(
                    Modifier
                        .width(146.dp)
                        .glassSurface(corner = 18.dp, strong = false)
                        .padding(8.dp)
                ) {
                    ShimmerBox(Modifier.size(130.dp), corner = 14.dp)
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.85f).height(14.dp), corner = 6.dp)
                    Spacer(Modifier.height(5.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.55f).height(11.dp), corner = 6.dp)
                }
            }
        }
    } else {
        SongRow(list.take(12), onPlay)
    }
}

@Composable
private fun HomeShimmerSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShimmerBox(Modifier.weight(1f).height(54.dp), corner = 14.dp)
                    ShimmerBox(Modifier.weight(1f).height(54.dp), corner = 14.dp)
                }
            }
        }
        ShimmerBox(Modifier.width(130.dp).height(20.dp), corner = 8.dp)
        ShimmerBox(Modifier.fillMaxWidth().aspectRatio(1.68f), corner = 24.dp)
        ShimmerBox(Modifier.width(150.dp).height(20.dp), corner = 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Column(Modifier.width(142.dp)) {
                    ShimmerBox(Modifier.size(142.dp), corner = 18.dp)
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.85f).height(14.dp), corner = 6.dp)
                    Spacer(Modifier.height(5.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.55f).height(11.dp), corner = 6.dp)
                }
            }
        }
    }
}

@Composable
private fun QuickPicksGrid(
    songs: List<Song>,
    onPlay: (List<Song>, Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        songs.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEachIndexed { colIdx, song ->
                    val actualIndex = rowIdx * 2 + colIdx
                    QuickPickTile(
                        song = song,
                        onClick = { onPlay(songs, actualIndex) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickPickTile(
    song: Song,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "qpScale"
    )

    Row(
        modifier = modifier
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassSurface(corner = 14.dp, strong = false)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(song.thumb?.sized(240), Modifier.size(56.dp), 14.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = song.title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                lineHeight = 16.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SectionTitle(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val n = MaterialTheme.neon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 22.dp, end = 16.dp, bottom = 10.dp),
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
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = n.accentEnd,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun HitCarousel(
    hits: List<Song>,
    onPlay: (List<Song>, Int) -> Unit
) {
    val n = MaterialTheme.neon
    val featured = remember(hits) { hits.take(5) }
    if (featured.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { featured.size })

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val song = featured[page]
            HeroCard(song = song, rank = page + 1) {
                onPlay(hits, page)
            }
        }

        if (featured.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(featured.size) { index ->
                    val active = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (active) 22.dp else 6.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dotWidth"
                    )
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .then(
                                if (active) Modifier.background(neonGradientBrush())
                                else Modifier.background(n.glassBorder)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCard(song: Song, rank: Int, onClick: () -> Unit) {
    val n = MaterialTheme.neon
    val shape = RoundedCornerShape(24.dp)

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.68f)
            .clip(shape)
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        n.accentStart.copy(alpha = 0.65f),
                        n.glassBorderSoft,
                        n.accentEnd.copy(alpha = 0.55f)
                    )
                ),
                shape
            )
            .clickable(onClick = onClick)
    ) {
        Art(song.thumb?.sized(800), Modifier.fillMaxSize(), 24.dp)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.12f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.86f)
                        )
                    )
                )
        )

        Box(
            Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(50))
                .background(neonGradientBrush())
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "#$rank ${tr("TOP HIT", "HIT")}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = neonOnAccent()
            )
        }

        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    song.artist,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(neonGradientBrush(), CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = neonOnAccent(),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun SongRow(songs: List<Song>, onPlay: (List<Song>, Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(songs) { index, song ->
            SongCard(song) { onPlay(songs, index) }
        }
    }
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardScale"
    )

    Column(
        Modifier
            .width(146.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassSurface(corner = 18.dp, strong = false)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(8.dp)
    ) {
        Box(Modifier.size(130.dp)) {
            Art(song.thumb?.sized(400), Modifier.fillMaxSize(), 14.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            song.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 2.dp, top = 8.dp, end = 2.dp)
        )
        Text(
            song.artist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 2.dp)
        )
    }
}

@Composable
private fun ArtistRow(
    artists: List<ArtistEntry>,
    onOpen: (String, List<Song>) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(artists) { artist -> ArtistItem(artist, onOpen) }
    }
}

@Composable
private fun ArtistItem(
    entry: ArtistEntry,
    onOpen: (String, List<Song>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var image by remember(entry.name) {
        mutableStateOf(HomeRepository.peekArtistImage(entry.name))
    }
    LaunchedEffect(entry.name) {
        if (image == null) image = HomeRepository.artistImage(entry)
    }

    Column(
        Modifier
            .width(92.dp)
            .clickable {
                scope.launch {
                    val songs = HomeRepository.collection("${entry.query} songs")
                    if (songs.isNotEmpty()) onOpen(entry.name, songs)
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(86.dp)
                .clip(CircleShape)
                .border(1.5.dp, neonGradientBrush(), CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val img = image
            if (img != null) {
                Art(img.avatar(), Modifier.fillMaxSize(), 42.dp)
            } else {
                Text(
                    entry.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Text(
            entry.name,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 7.dp)
        )
    }
}
