package com.you.music.data

import android.net.Uri
import androidx.media3.session.MediaController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Tracks user-selected multi-language audio track per video URL (null = default track) */
object AudioTrackPref {

    private val _selected = MutableStateFlow<Pair<String, String>?>(null)
    val selected: StateFlow<Pair<String, String>?> = _selected

    fun forUrl(url: String): String? =
        _selected.value?.takeIf { it.first == url }?.second

    fun set(controller: MediaController?, url: String, trackId: String?) {
        val next = if (trackId.isNullOrBlank()) null else (url to trackId)
        if (_selected.value == next) return
        _selected.value = next
        PlaybackMode.reload(controller)
    }

    fun clear() {
        _selected.value = null
    }
}

/** Song (audio-only) or Video mode. Starts in Song mode on fresh launch. */
object PlaybackMode {

    private val _video = MutableStateFlow(false)
    val video: StateFlow<Boolean> = _video

    /**
     * Switches playback mode.
     * Pass reload = false when replacing the queue immediately afterward or stopping playback.
     */
    fun set(controller: MediaController?, video: Boolean, reload: Boolean = true) {
        if (_video.value == video) return
        _video.value = video
        if (reload) reload(controller)
    }

    /** Rebuilds the active queue with the current mode, video quality, and audio track at the same position */
    fun reload(controller: MediaController?) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return

        val items = (0 until c.mediaItemCount).map { i ->
            val item = c.getMediaItemAt(i)
            item.buildUpon()
                .setUri(Uri.parse("yt://resolve?u=" + Uri.encode(item.mediaId)))
                .build()
        }
        val index = c.currentMediaItemIndex.coerceIn(0, items.lastIndex)
        val position = c.currentPosition.coerceAtLeast(0L)
        val shouldPlay = c.playWhenReady
        c.setMediaItems(items, index, position)
        c.prepare()
        c.playWhenReady = shouldPlay
    }
}
