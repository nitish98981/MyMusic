package com.you.music.data

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.Locale

data class Song(
    val title: String,
    val artist: String,
    val url: String,
    val thumb: String? = null
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val isOriginal: Boolean
)

enum class SearchMode { ALL, SONGS, VIDEOS }

/** Queue item; real stream URL is resolved lazily on playback */
fun Song.toMediaItem(): MediaItem {
    val masked = Privacy.isActive()
    if (masked) Privacy.remember(this)
    return MediaItem.Builder()
        .setMediaId(url)
        .setUri(Uri.parse("yt://resolve?u=" + Uri.encode(url)))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(if (masked) "Privacy mode" else title)
                .setArtist(if (masked) null else artist)
                .setArtworkUri(if (masked) null else thumb?.let { Uri.parse(it) })
                .build()
        )
        .build()
}

object MusicRepository {

    suspend fun search(
        query: String,
        mode: SearchMode = SearchMode.SONGS
    ): List<Song> = withContext(Dispatchers.IO) {
        when (mode) {
            SearchMode.SONGS ->
                searchWith(query, YoutubeSearchQueryHandlerFactory.MUSIC_SONGS)

            SearchMode.VIDEOS ->
                searchWith(query, YoutubeSearchQueryHandlerFactory.VIDEOS)

            SearchMode.ALL -> {
                var error: Throwable? = null
                val videos = try {
                    searchWith(query, YoutubeSearchQueryHandlerFactory.VIDEOS)
                } catch (e: Throwable) {
                    error = e
                    emptyList()
                }
                val songs = try {
                    searchWith(query, YoutubeSearchQueryHandlerFactory.MUSIC_SONGS)
                } catch (e: Throwable) {
                    error = e
                    emptyList()
                }
                val err = error
                if (videos.isEmpty() && songs.isEmpty() && err != null) throw err

                val merged = ArrayList<Song>()
                val seen = HashSet<String>()
                var i = 0
                while (i < videos.size || i < songs.size) {
                    if (i < videos.size && seen.add(videos[i].url)) merged.add(videos[i])
                    if (i < songs.size && seen.add(songs[i].url)) merged.add(songs[i])
                    i++
                }
                merged
            }
        }
    }

    private fun bestThumb(item: StreamInfoItem): String? {
        val byWidth = item.thumbnails.filter { it.width > 0 }.maxByOrNull { it.width }?.url
        if (byWidth != null) return byWidth
        val url = item.thumbnails.lastOrNull()?.url ?: return null
        return url
            .replace("/default.jpg", "/hqdefault.jpg")
            .replace("/mqdefault.jpg", "/hqdefault.jpg")
    }

    private fun searchWith(query: String, filter: String): List<Song> {
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(query, listOf(filter), "")
        val info = SearchInfo.getInfo(service, handler)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter {
                it.streamType != StreamType.LIVE_STREAM &&
                    it.streamType != StreamType.AUDIO_LIVE_STREAM
            }
            .map {
                Song(
                    title = it.name,
                    artist = it.uploaderName ?: "Unknown",
                    url = it.url,
                    thumb = bestThumb(it)
                )
            }
    }

    private fun streamTrackKey(s: AudioStream): String? =
        s.audioTrackId?.takeIf { it.isNotBlank() }
            ?: s.audioTrackName?.takeIf { it.isNotBlank() }
            ?: s.audioLocale?.toLanguageTag()?.takeIf { it.isNotBlank() }

    private fun streamTrackLabel(s: AudioStream, fallbackKey: String): String {
        val rawName = s.audioTrackName?.takeIf { it.isNotBlank() }
        if (rawName != null) return rawName
        val localeName = s.audioLocale?.getDisplayLanguage(Locale.ENGLISH)
            ?.takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercase() }
        if (localeName != null) {
            return if (s.audioTrackType == AudioTrackType.ORIGINAL) "$localeName (Original)" else localeName
        }
        return fallbackKey
    }

    /**
     * Lists available dubbed/multi-language audio tracks for a video.
     * Returns emptyList() for regular single-language videos.
     */
    suspend fun audioTracks(videoUrl: String): List<AudioTrackOption> = withContext(Dispatchers.IO) {
        try {
            val info = StreamCache.info(videoUrl)
            val progressive = info.audioStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }

            val byKey = LinkedHashMap<String, AudioTrackOption>()
            val seenLabels = HashSet<String>()

            // Prefer non-descriptive audio streams first
            val ordered = progressive.sortedBy {
                if (it.audioTrackType == AudioTrackType.DESCRIPTIVE) 1 else 0
            }
            for (s in ordered) {
                val key = streamTrackKey(s) ?: continue
                if (byKey.containsKey(key)) continue
                val label = streamTrackLabel(s, key)
                val normLabel = label.lowercase(Locale.ROOT).trim()
                if (!seenLabels.add(normLabel)) continue
                val isOrig = s.audioTrackType == AudioTrackType.ORIGINAL ||
                    normLabel.contains("original")
                byKey[key] = AudioTrackOption(key, label, isOrig)
            }

            if (byKey.size <= 1) {
                emptyList()
            } else {
                byKey.values.sortedWith(
                    compareByDescending<AudioTrackOption> { it.isOriginal }
                        .thenBy { it.label.lowercase(Locale.ROOT) }
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun audioUrl(videoUrl: String, trackId: String? = null): String =
        withContext(Dispatchers.IO) {
            val info = StreamCache.info(videoUrl)
            val allAudios = info.audioStreams
                .filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }

            val pool = when {
                !trackId.isNullOrBlank() -> {
                    val matched = allAudios.filter { streamTrackKey(it) == trackId }
                    matched.ifEmpty { allAudios }
                }
                else -> {
                    val nonDesc = allAudios.filter { it.audioTrackType != AudioTrackType.DESCRIPTIVE }
                    nonDesc.ifEmpty { allAudios }
                }
            }

            val pick = if (DataSaver.enabled) {
                pool.minByOrNull { if (it.averageBitrate > 0) it.averageBitrate else Int.MAX_VALUE }
            } else {
                pool.maxByOrNull { it.averageBitrate }
            }
            pick?.content ?: error("Audio stream nahi mila")
        }

    /** Progressive video+audio stream (Auto quality) */
    suspend fun videoUrl(videoUrl: String): String = withContext(Dispatchers.IO) {
        val info = StreamCache.info(videoUrl)
        val candidates = info.videoStreams.filter {
            !it.isVideoOnly && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
        }
        val cap = if (DataSaver.enabled) 360 else 720
        val pick = candidates.filter { it.height in 1..cap }.maxByOrNull { it.height }
            ?: candidates.minByOrNull { it.height }
        pick?.content ?: error("Video stream nahi mila")
    }

    /** H.264 (avc1) mp4 video-only streams for broad device hardware decoding */
    private fun h264VideoOnly(streams: List<VideoStream>): List<VideoStream> =
        streams.filter {
            it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
                it.format == MediaFormat.MPEG_4 &&
                it.codec?.startsWith("avc1") == true
        }

    /** Video-only stream capped at maxHeight (merged with chosen audio stream) */
    suspend fun videoOnlyUrl(videoUrl: String, maxHeight: Int): String =
        withContext(Dispatchers.IO) {
            val info = StreamCache.info(videoUrl)
            val pool = h264VideoOnly(info.videoOnlyStreams)
            val limit = if (DataSaver.enabled) minOf(maxHeight, 360) else maxHeight
            val pick = pool
                .filter { it.height in 1..limit }
                .maxWithOrNull(compareBy<VideoStream>({ it.height }, { it.bitrate }))
                ?: pool.minByOrNull { it.height }
            pick?.content ?: error("HD video stream nahi mila")
        }

    /** Available video heights from highest to lowest */
    suspend fun videoHeights(videoUrl: String): List<Int> = withContext(Dispatchers.IO) {
        val info = StreamCache.info(videoUrl)
        (h264VideoOnly(info.videoOnlyStreams).map { it.height } + listOf(144, 240))
            .filter { it >= 144 }
            .distinct()
            .sortedDescending()
    }
}
