package com.you.music.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

data class ChannelDetails(
    val channel: Channel,
    val banner: String?,
    val subscriberCount: Long,
    val description: String,
    val videos: List<Song>
)

/** Channel summary for a video URL */
suspend fun MusicRepository.channelOf(videoUrl: String): Channel? =
    withContext(Dispatchers.IO) {
        try {
            val info = StreamCache.info(videoUrl)
            val name = info.uploaderName
            val url = info.uploaderUrl
            if (name.isNullOrEmpty() || url.isNullOrEmpty()) {
                null
            } else {
                val avatar = info.uploaderAvatars.maxByOrNull { it.height }?.url
                    ?: info.uploaderAvatars.firstOrNull()?.url
                Channel(name, url, avatar)
            }
        } catch (_: Throwable) {
            null
        }
    }

/** Loads full Channel page info (banner, subscriber count, and latest videos) */
suspend fun MusicRepository.loadChannel(channel: Channel): ChannelDetails =
    withContext(Dispatchers.IO) {
        val service = ServiceList.YouTube
        val info = ChannelInfo.getInfo(service, channel.url)

        val avatar = info.avatars.maxByOrNull { it.height }?.url
            ?: info.avatars.firstOrNull()?.url
            ?: channel.avatar
        val banner = info.banners.maxByOrNull { it.width }?.url
            ?: info.banners.firstOrNull()?.url

        val videosTab = info.tabs.firstOrNull { tab ->
            tab.contentFilters.any { it.equals(ChannelTabs.VIDEOS, ignoreCase = true) }
        } ?: info.tabs.firstOrNull()

        val videos = if (videosTab != null) {
            try {
                val tabInfo = ChannelTabInfo.getInfo(service, videosTab)
                tabInfo.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filter {
                        it.streamType != StreamType.LIVE_STREAM &&
                            it.streamType != StreamType.AUDIO_LIVE_STREAM
                    }
                    .take(40)
                    .map { item ->
                        val thumb = item.thumbnails.maxByOrNull { it.width }?.url
                            ?: item.thumbnails.lastOrNull()?.url
                        Song(
                            title = item.name,
                            artist = info.name.ifBlank { channel.name },
                            url = item.url,
                            thumb = thumb
                        )
                    }
            } catch (_: Throwable) {
                emptyList()
            }
        } else {
            emptyList()
        }

        ChannelDetails(
            channel = Channel(
                name = info.name.ifBlank { channel.name },
                url = info.url.ifBlank { channel.url },
                avatar = avatar
            ),
            banner = banner,
            subscriberCount = info.subscriberCount,
            description = info.description ?: "",
            videos = videos
        )
    }
