package com.you.music

import android.app.Application
import android.util.Log
import com.you.music.data.Accounts
import com.you.music.data.AudioCache
import com.you.music.data.CloudSync
import com.you.music.data.Downloads
import com.you.music.data.Follows
import com.you.music.data.History
import com.you.music.data.Likes
import com.you.music.data.Playlists
import com.you.music.data.VideoLibrary
import com.you.music.data.remote.NewPipeDownloader
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.io.File

class MusicApp : Application() {
    override fun onCreate() {
        super.onCreate()

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                File(filesDir, "crash.txt").writeText(Log.getStackTraceString(error))
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }

        AudioCache.init(this)

        // Accounts first, then all stores, then CloudSync auto-sync
        Accounts.init(this)
        Downloads.init(this)
        Likes.init(this)
        Playlists.init(this)
        History.init(this)
        Follows.init(this)
        VideoLibrary.init(this)
        CloudSync.init(this)

        NewPipe.init(
            NewPipeDownloader.create(),
            Localization("en", "IN"),
            ContentCountry("IN")
        )
    }
}
