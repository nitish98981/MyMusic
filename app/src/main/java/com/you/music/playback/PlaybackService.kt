package com.you.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.you.music.MainActivity
import com.you.music.R
import com.you.music.data.AudioCache
import com.you.music.data.Likes
import com.you.music.data.PlaybackSource
import com.you.music.data.Privacy
import com.you.music.data.Song
import com.you.music.data.VideoLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var skipper: SponsorSkipper? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val cmdLike = SessionCommand(ACTION_LIKE, Bundle.EMPTY)
    private val cmdDislike = SessionCommand(ACTION_DISLIKE, Bundle.EMPTY)

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            refreshCustomLayout()
        }
    }

    override fun onCreate() {
        super.onCreate()
        VideoLibrary.init(this)

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(
                YtMediaSourceFactory(applicationContext, AudioCache.playbackFactory())
            )
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(playerListener)
        PlaybackHolder.player = player

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openAppIntent)
            .setCallback(SessionCallback())
            .setCustomLayout(buildCustomButtons(liked = false))
            .build()

        skipper = SponsorSkipper(applicationContext, player, scope)

        // Keep notification & lock-screen Like button synced whenever Likes change inside the app
        scope.launch {
            Likes.liked.collect { refreshCustomLayout() }
        }
        scope.launch {
            VideoLibrary.liked.collect { refreshCustomLayout() }
        }
    }

    private fun currentSong(): Song? {
        val item = session?.player?.currentMediaItem ?: return null
        val id = item.mediaId
        if (id.isEmpty()) return null
        Privacy.realOf(id)?.let { return it }
        return Song(
            title = item.mediaMetadata.title?.toString() ?: "",
            artist = item.mediaMetadata.artist?.toString() ?: "",
            url = id,
            thumb = item.mediaMetadata.artworkUri?.toString()
        )
    }

    private fun isCurrentLiked(): Boolean {
        val url = session?.player?.currentMediaItem?.mediaId ?: return false
        if (url.isEmpty()) return false
        return if (PlaybackSource.inVideoSection) {
            VideoLibrary.isLiked(url)
        } else {
            Likes.liked.value.any { it.url == url }
        }
    }

    private fun buildCustomButtons(liked: Boolean): ImmutableList<CommandButton> {
        val likeButton = CommandButton.Builder()
            .setDisplayName(if (liked) "Unlike" else "Like")
            .setIconResId(if (liked) R.drawable.ic_notif_like_filled else R.drawable.ic_notif_like_outline)
            .setSessionCommand(cmdLike)
            .setEnabled(true)
            .build()

        val dislikeButton = CommandButton.Builder()
            .setDisplayName("Dislike")
            .setIconResId(R.drawable.ic_notif_dislike)
            .setSessionCommand(cmdDislike)
            .setEnabled(true)
            .build()

        return ImmutableList.of(likeButton, dislikeButton)
    }

    private fun refreshCustomLayout() {
        val s = session ?: return
        s.setCustomLayout(buildCustomButtons(isCurrentLiked()))
    }

    private inner class SessionCallback : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val base = super.onConnect(session, controller)
            val sessionCommands = base.availableSessionCommands.buildUpon()
                .add(cmdLike)
                .add(cmdDislike)
                .build()
            return MediaSession.ConnectionResult.accept(
                sessionCommands,
                base.availablePlayerCommands
            )
        }

        override fun onPostConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ) {
            super.onPostConnect(session, controller)
            session.setCustomLayout(controller, buildCustomButtons(isCurrentLiked()))
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACTION_LIKE -> {
                    val song = currentSong()
                    if (song != null) {
                        if (PlaybackSource.inVideoSection) {
                            VideoLibrary.toggleLike(song)
                        } else {
                            val wasLiked = Likes.liked.value.any { it.url == song.url }
                            if (!wasLiked) VideoLibrary.undislike(song.url)
                            Likes.toggle(song)
                        }
                        refreshCustomLayout()
                    }
                }

                ACTION_DISLIKE -> {
                    val song = currentSong()
                    val player = session.player
                    if (song != null) {
                        VideoLibrary.dislike(song.url)
                        if (Likes.liked.value.any { it.url == song.url }) {
                            Likes.toggle(song)
                        }
                        if (VideoLibrary.isLiked(song.url)) {
                            VideoLibrary.toggleLike(song)
                        }
                        if (player.hasNextMediaItem()) {
                            player.seekToNextMediaItem()
                        } else {
                            player.pause()
                        }
                        refreshCustomLayout()
                    }
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo
    ): MediaSession? = session

    override fun onDestroy() {
        SleepTimer.cancel()
        PlaybackHolder.player?.removeListener(playerListener)
        PlaybackHolder.player = null
        skipper?.release()
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_LIKE = "com.you.music.ACTION_LIKE"
        private const val ACTION_DISLIKE = "com.you.music.ACTION_DISLIKE"
    }
}
