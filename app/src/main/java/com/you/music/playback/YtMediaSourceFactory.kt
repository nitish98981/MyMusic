package com.you.music.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.you.music.data.AudioTrackPref
import com.you.music.data.Downloads
import com.you.music.data.PlaybackMode
import com.you.music.data.VideoQuality

/**
 * Normal songs / Auto video: single progressive stream.
 * HD video OR custom multi-language audio track: merges video-only + selected audio stream.
 */
class YtMediaSourceFactory(
    private val context: Context,
    dataSourceFactory: DataSource.Factory
) : MediaSource.Factory {

    private val default = DefaultMediaSourceFactory(dataSourceFactory)
    private val progressive = ProgressiveMediaSource.Factory(dataSourceFactory)

    override fun setDrmSessionManagerProvider(
        drmSessionManagerProvider: DrmSessionManagerProvider
    ): MediaSource.Factory {
        default.setDrmSessionManagerProvider(drmSessionManagerProvider)
        progressive.setDrmSessionManagerProvider(drmSessionManagerProvider)
        return this
    }

    override fun setLoadErrorHandlingPolicy(
        loadErrorHandlingPolicy: LoadErrorHandlingPolicy
    ): MediaSource.Factory {
        default.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
        progressive.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
        return this
    }

    override fun getSupportedTypes(): IntArray = default.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val uri = mediaItem.localConfiguration?.uri
        val u = uri?.getQueryParameter("u")
        if (uri != null && uri.scheme == "yt" && uri.getQueryParameter("m") == null && u != null) {
            val encoded = Uri.encode(u)
            val audioTrack = AudioTrackPref.forUrl(u)
            val audioParam = if (audioTrack != null) "&a=${Uri.encode(audioTrack)}" else ""

            if (PlaybackMode.video.value) {
                val downloadedQ = Downloads.videoQualityOf(u)
                val quality = downloadedQ ?: VideoQuality.get(context)
                if (quality > 0 || audioTrack != null) {
                    val targetQ = if (quality > 0) quality else 360
                    val videoItem = mediaItem.buildUpon()
                        .setUri(Uri.parse("yt://resolve?m=vo&q=$targetQ&u=$encoded"))
                        .build()
                    val audioItem = MediaItem.Builder()
                        .setUri(Uri.parse("yt://resolve?m=audio$audioParam&u=$encoded"))
                        .build()

                    return MergingMediaSource(
                        progressive.createMediaSource(videoItem),
                        progressive.createMediaSource(audioItem)
                    )
                }
            } else if (audioTrack != null) {
                val audioItem = mediaItem.buildUpon()
                    .setUri(Uri.parse("yt://resolve?m=audio$audioParam&u=$encoded"))
                    .build()
                return default.createMediaSource(audioItem)
            }
        }
        return default.createMediaSource(mediaItem)
    }
}
