package com.you.music.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import java.util.concurrent.ConcurrentHashMap

enum class Lang(val label: String, val code: String) {
    HINDI("Hindi", "hindi"),
    ENGLISH("English", "english")
}

data class Category(val title: String, val query: String)

data class ArtistEntry(val name: String, val query: String)

data class HomeData(
    val recommended: List<Song>,
    val fresh: List<Song>,
    val popular: List<Song>,
    val hits: List<Song>
) {
    val isEmpty: Boolean
        get() = recommended.isEmpty() && fresh.isEmpty() && popular.isEmpty() && hits.isEmpty()
}

data class HomeConfig(
    val recommendedDefault: String,
    val fresh: String,
    val popular: String,
    val hits: String,
    val rows: List<List<Category>>,
    val artists: List<ArtistEntry>
)

object HomeRepository {

    private val hindi = HomeConfig(
        recommendedDefault = "romantic hindi songs",
        fresh = "new hindi songs 2026",
        popular = "trending hindi songs today",
        hits = "top bollywood hit songs",
        rows = listOf(
            // Slot 1: Bollywood & Eras
            listOf(
                Category("Bollywood Hits", "bollywood hit songs"),
                Category("90s Hindi", "90s hindi songs"),
                Category("2000s Hindi", "2000s hindi songs"),
                Category("80s Classics", "80s hindi songs"),
                Category("Retro Gold", "old hindi classic songs")
            ),
            // Slot 2: Moods & Vibes (Sad, Party, Happy, Romantic, Lo-fi)
            listOf(
                Category("Sad Songs", "hindi sad emotional songs"),
                Category("Party Anthems", "bollywood party dance songs"),
                Category("Happy & Feel Good", "happy upbeat hindi songs"),
                Category("Romantic Love", "hindi romantic love songs"),
                Category("Lo-fi Chill", "hindi lofi chill songs")
            ),
            // Slot 3: Bhojpuri, Punjabi, Hollywood & Regional
            listOf(
                Category("Bhojpuri Hits", "superhit bhojpuri songs"),
                Category("Punjabi Beats", "punjabi hit songs"),
                Category("Hollywood Hits", "top hollywood english songs"),
                Category("Haryanvi Hits", "haryanvi hit songs"),
                Category("Devotional", "hindi bhakti songs")
            ),
            // Slot 4: Activity & Curated Mixes
            listOf(
                Category("Workout Boost", "hindi gym workout songs"),
                Category("Night Drive", "hindi long drive songs"),
                Category("Unplugged", "hindi unplugged acoustic songs"),
                Category("Hindi Best Mix", "best hindi playlist songs")
            )
        ),
        artists = listOf(
            ArtistEntry("Arijit Singh", "Arijit Singh"),
            ArtistEntry("Yo Yo Honey Singh", "Yo Yo Honey Singh"),
            ArtistEntry("KR\$NA", "KRSNA"),
            ArtistEntry("Diljit Dosanjh", "Diljit Dosanjh"),
            ArtistEntry("Shreya Ghoshal", "Shreya Ghoshal"),
            ArtistEntry("Badshah", "Badshah"),
            ArtistEntry("Atif Aslam", "Atif Aslam"),
            ArtistEntry("Pawan Singh", "Pawan Singh"),
            ArtistEntry("Khesari Lal Yadav", "Khesari Lal Yadav"),
            ArtistEntry("Neha Kakkar", "Neha Kakkar")
        )
    )

    private val english = HomeConfig(
        recommendedDefault = "english pop songs",
        fresh = "new english songs 2026",
        popular = "trending english songs today",
        hits = "top hollywood billboard hits",
        rows = listOf(
            // Slot 1: Hollywood & Top Genres
            listOf(
                Category("Hollywood Hits", "hollywood top hit songs"),
                Category("English Pop", "english pop hits"),
                Category("Hip Hop", "english hip hop hits"),
                Category("Rock Classics", "rock hit songs"),
                Category("R&B Vibes", "rnb hit songs")
            ),
            // Slot 2: Moods & Vibes
            listOf(
                Category("Happy & Feel Good", "happy feel good english songs"),
                Category("Sad Songs", "sad emotional english songs"),
                Category("Party Anthems", "english party dance hits"),
                Category("Chill & Lo-fi", "chill lofi beats songs"),
                Category("Workout Energy", "english workout gym songs")
            ),
            // Slot 3: Bollywood, Bhojpuri, Punjabi & Decades
            listOf(
                Category("Bollywood Hits", "bollywood hit songs"),
                Category("Punjabi Beats", "punjabi hit songs"),
                Category("Bhojpuri Hits", "superhit bhojpuri songs"),
                Category("90s Hits", "90s english hits"),
                Category("2000s Hits", "2000s english hits")
            )
        ),
        artists = listOf(
            ArtistEntry("The Weeknd", "The Weeknd"),
            ArtistEntry("Taylor Swift", "Taylor Swift"),
            ArtistEntry("Ed Sheeran", "Ed Sheeran"),
            ArtistEntry("Billie Eilish", "Billie Eilish"),
            ArtistEntry("Dua Lipa", "Dua Lipa"),
            ArtistEntry("Eminem", "Eminem"),
            ArtistEntry("Justin Bieber", "Justin Bieber"),
            ArtistEntry("Imagine Dragons", "Imagine Dragons")
        )
    )

    fun config(lang: Lang): HomeConfig = if (lang == Lang.ENGLISH) english else hindi

    private val cache = ConcurrentHashMap<Lang, HomeData>()
    private val cachedAt = ConcurrentHashMap<Lang, Long>()

    private val collections = ConcurrentHashMap<String, List<Song>>()
    private val images = ConcurrentHashMap<String, String>()

    private val gate = Semaphore(3)

    fun cachedData(lang: Lang): HomeData? = cache[lang]

    fun peekCollection(query: String): List<Song>? = collections[query]

    fun peekArtistImage(name: String): String? = images[name]

    suspend fun load(lang: Lang, force: Boolean = false): HomeData = coroutineScope {
        val old = cache[lang]
        val at = cachedAt[lang] ?: 0L
        if (!force && old != null && System.currentTimeMillis() - at < 30 * 60 * 1000L) {
            return@coroutineScope old
        }

        val cfg = config(lang)
        val a = async {
            val rec = try {
                Recommender.forYou(null, music = true, count = 10)
            } catch (_: Throwable) {
                emptyList()
            }
            if (rec.size >= 5) rec else safeSearch(recommendedQuery(cfg))
        }
        val b = async { safeSearch(cfg.fresh) }
        val c = async { safeSearch(cfg.popular) }
        val d = async { safeSearch(cfg.hits) }

        val recommended = a.await().take(10)
        val seen = recommended.map { it.url }.toMutableSet()
        val fresh = b.await().filter { seen.add(it.url) }.take(10)
        val popular = c.await().filter { seen.add(it.url) }.take(10)
        val hits = d.await().filter { seen.add(it.url) }.take(10)

        val data = HomeData(recommended, fresh, popular, hits)
        if (!data.isEmpty) {
            cache[lang] = data
            cachedAt[lang] = System.currentTimeMillis()
        }
        data
    }

    suspend fun collection(query: String): List<Song> {
        collections[query]?.let { return it }
        return gate.withPermit {
            collections[query]
                ?: safeSearch(query).take(30).also {
                    if (it.isNotEmpty()) collections[query] = it
                }
        }
    }

    suspend fun artistImage(entry: ArtistEntry): String? {
        images[entry.name]?.let { return it }

        val fromArtist = gate.withPermit {
            withContext(Dispatchers.IO) {
                try {
                    val service = ServiceList.YouTube
                    val handler = service.searchQHFactory.fromQuery(
                        entry.query,
                        listOf(YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS),
                        ""
                    )
                    SearchInfo.getInfo(service, handler)
                        .relatedItems
                        .filterIsInstance<ChannelInfoItem>()
                        .firstOrNull()
                        ?.thumbnails
                        ?.maxByOrNull { it.height }
                        ?.url
                } catch (_: Throwable) {
                    null
                }
            }
        }

        val url = fromArtist ?: collection("${entry.query} songs").firstOrNull()?.thumb
        if (url != null) images[entry.name] = url
        return url
    }

    private suspend fun safeSearch(query: String): List<Song> =
        try {
            MusicRepository.search(query)
        } catch (_: Throwable) {
            emptyList()
        }

    private fun recommendedQuery(cfg: HomeConfig): String {
        val artist = Likes.liked.value
            .map { it.artist.split(",", "&").first().trim() }
            .filter { it.isNotEmpty() && it != "Unknown" }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        return if (artist != null) "$artist songs" else cfg.recommendedDefault
    }
}
