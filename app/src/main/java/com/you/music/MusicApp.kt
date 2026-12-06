package com.you.music

import android.app.Application
import android.util.Log
import com.you.music.data.Accounts
import com.you.music.data.AudioCache
import com.you.music.data.Downloads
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

        // Accounts first so every store loads the active account's data
        Accounts.init(this)
        Downloads.init(this)
        Likes.init(this)
        Playlists.init(this)
        History.init(this)
        VideoLibrary.init(this)

        NewPipe.init(
            NewPipeDownloader.create(),
            Localization("en", "IN"),
            ContentCountry("IN")
        )
    }
}
