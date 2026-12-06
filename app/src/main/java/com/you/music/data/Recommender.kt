package com.you.music.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

object Recommender {

    private class Cand(val song: Song, val seconds: Long)

    private val spam = listOf("#shorts", "whatsapp status", "ringtone", "reaction")

    private fun isSpam(title: String): Boolean {
        val t = title.lowercase()
        return spam.any { t.contains(it) }
    }

    // Keep audio-only / lyric tracks out of Video section recommendations
    private fun audioish(s: Song): Boolean {
        val t = s.title.lowercase()
        return s.artist.endsWith("- Topic") ||
            t.contains("audio") || t.contains("lyric") || t.contains("jukebox") ||
            t.contains("slowed") || t.contains("reverb") || t.contains("8d")
    }

    private fun okDuration(sec: Long, min: Long, max: Long): Boolean =
        sec < 0 || sec in min..max

    /** Related items for a video, filtering spam & disliked items */
    suspend fun related(
        url: String,
        minSec: Long = 45L,
        maxSec: Long = Long.MAX_VALUE
    ): List<Song> {
        val disliked = VideoLibrary.disliked.value
        return fetch(url)
            .filter { okDuration(it.seconds, minSec, maxSec) }
            .map { it.song }
            .filter { it.url != url && it.url !in disliked }
    }

    private suspend fun fetch(url: String): List<Cand> = withContext(Dispatchers.IO) {
        try {
            val info = StreamCache.info(url)
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter {
                    it.streamType != StreamType.LIVE_STREAM &&
                        it.streamType != StreamType.AUDIO_LIVE_STREAM
                }
                .filter { !isSpam(it.name) }
                .map {
                    Cand(
                        Song(
                            title = it.name,
                            artist = it.uploaderName ?: "Unknown",
                            url = it.url,
                            thumb = it.thumbnails.maxByOrNull { t -> t.width }?.url
                                ?: it.thumbnails.firstOrNull()?.url
                        ),
                        it.duration
                    )
                }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Separate recommendation pools:
     * - music = true: ONLY uses Music Likes, Audio Downloads, Music History.
     * - music = false (Video tab): ONLY uses VideoLibrary (Video History + Video Likes) & Video Downloads.
     *   Anything played inside Music section NEVER enters Video recommendations!
     */
    suspend fun forYou(ctx: Context?, music: Boolean, count: Int = 30): List<Song> {
        if (ctx != null) {
            Follows.init(ctx)
            VideoLibrary.init(ctx)
        }

        val liked: List<Song>
        val downloaded: List<Song>
        val recent: List<Song>
        val crossSectionUrls: Set<String>

        if (music) {
            liked = Likes.liked.value
            downloaded = Downloads.downloads.value
            recent = History.recent.value
            crossSectionUrls = VideoLibrary.recent.value.map { it.url }.toSet()
        } else {
            liked = VideoLibrary.liked.value
            downloaded = Downloads.videos.value
            recent = VideoLibrary.recent.value
            crossSectionUrls = (History.recent.value + Likes.liked.value + Downloads.downloads.value)
                .map { it.url }
                .toSet()
        }

        val disliked = VideoLibrary.disliked.value

        // url -> (song, weight)
        val weight = HashMap<String, Pair<Song, Int>>()
        fun add(list: List<Song>, w: Int) {
            list.forEach { s ->
                if (s.url in disliked) return@forEach
                val old = weight[s.url]
                if (old == null || old.second < w) weight[s.url] = s to w
            }
        }
        add(recent.take(30), 1)
        add(downloaded, 2)
        add(liked, 3)
        if (weight.isEmpty()) return emptyList()

        val seen = HashSet<String>(weight.keys).apply {
            addAll(disliked)
            addAll(crossSectionUrls)
        }
        val loved = HashSet<String>()
        (liked + downloaded).forEach { loved.add(it.artist) }
        val followed = Follows.channels.value.map { it.name }.toSet()

        // Weighted random selection of up to 6 seeds for fresh variety
        val pool = weight.values.toMutableList()
        val seeds = ArrayList<Pair<Song, Int>>()
        while (seeds.size < 6 && pool.isNotEmpty()) {
            val total = pool.sumOf { it.second }
            var r = kotlin.random.Random.nextInt(total)
            var idx = 0
            for ((i, p) in pool.withIndex()) {
                r -= p.second
                if (r < 0) {
                    idx = i
                    break
                }
            }
            seeds.add(pool.removeAt(idx))
        }

        val results = coroutineScope {
            seeds.map { s -> async { fetch(s.first.url) } }.awaitAll()
        }

        val score = HashMap<String, Double>()
        val songOf = HashMap<String, Song>()
        results.forEachIndexed { i, list ->
            val w = seeds[i].second
            list.forEachIndexed { rank, c ->
                val ok = if (music) okDuration(c.seconds, 60, 600)
                else okDuration(c.seconds, 45, 3600)
                if (!ok || c.song.url in seen) return@forEachIndexed
                if (!music && audioish(c.song)) return@forEachIndexed

                var s = w.toDouble() * (1.0 - rank / 40.0).coerceAtLeast(0.2)
                if (c.song.artist in loved) s += 2.0
                if (!music && c.song.artist in followed) s += 1.8
                score[c.song.url] = (score[c.song.url] ?: 0.0) + s
                songOf[c.song.url] = c.song
            }
        }

        // Max 3 items per artist/channel
        val perArtist = HashMap<String, Int>()
        val out = ArrayList<Song>()
        for (e in score.entries.sortedByDescending { it.value }) {
            val s = songOf[e.key] ?: continue
            val n = perArtist[s.artist] ?: 0
            if (n >= 3) continue
            perArtist[s.artist] = n + 1
            out.add(s)
            if (out.size >= count) break
        }
        return out
    }
}
