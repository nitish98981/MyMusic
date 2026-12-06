package com.you.music.data

import android.content.Context
import android.net.Uri
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.you.music.data.remote.NewPipeDownloader
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException

object AudioCache {

    private lateinit var app: Context

    fun init(context: Context) {
        app = context.applicationContext
        DataSaver.init(app)
    }

    private val db by lazy { StandaloneDatabaseProvider(app) }

    /** Stream cache (512 MB LRU) */
    val streamCache by lazy {
        SimpleCache(
            File(app.cacheDir, "stream"),
            LeastRecentlyUsedCacheEvictor(512L * 1024 * 1024),
            db
        )
    }

    /** Offline downloads cache (never evicted automatically) */
    val downloadCache by lazy {
        SimpleCache(File(app.filesDir, "downloads"), NoOpCacheEvictor(), db)
    }

    private fun wantsVideo(uri: Uri): Boolean {
        val m = uri.getQueryParameter("m")
        return if (m != null) m == "video" else PlaybackMode.video.value
    }

    // Separate keys for audio, custom language audio, progressive video, and HD video-only
    private val keyFactory = CacheKeyFactory { spec ->
        spec.key ?: run {
            val u = spec.uri.getQueryParameter("u")
            val m = spec.uri.getQueryParameter("m")
            val a = spec.uri.getQueryParameter("a")
            when {
                u == null -> spec.uri.toString()
                m == "vo" -> "vo:" + spec.uri.getQueryParameter("q") + ":" + u
                !a.isNullOrBlank() -> "aud:$a:$u"
                wantsVideo(spec.uri) -> "video:$u"
                else -> u
            }
        }
    }

    private fun resolvingHttp(): DataSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(NewPipeDownloader.USER_AGENT)
            .setAllowCrossProtocolRedirects(true)

        return ResolvingDataSource.Factory(
            http,
            ResolvingDataSource.Resolver { spec ->
                val videoUrl = spec.uri.getQueryParameter("u")
                if (spec.uri.scheme == "yt" && videoUrl != null) {
                    try {
                        val m = spec.uri.getQueryParameter("m")
                        val a = spec.uri.getQueryParameter("a")
                        val wantVideo = wantsVideo(spec.uri)
                        val q = spec.uri.getQueryParameter("q")?.toIntOrNull() ?: 480
                        val real = runBlocking {
                            when {
                                m == "vo" -> MusicRepository.videoOnlyUrl(videoUrl, q)
                                wantVideo -> MusicRepository.videoUrl(videoUrl)
                                else -> MusicRepository.audioUrl(videoUrl, a)
                            }
                        }
                        spec.withUri(Uri.parse(real))
                    } catch (e: Exception) {
                        throw IOException(e.message ?: "resolve failed", e)
                    }
                } else {
                    spec
                }
            }
        )
    }

    /** Player source: checks offline downloads -> stream cache -> network */
    fun playbackFactory(): DataSource.Factory {
        val streaming = CacheDataSource.Factory()
            .setCache(streamCache)
            .setCacheKeyFactory(keyFactory)
            .setUpstreamDataSourceFactory(resolvingHttp())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        return CacheDataSource.Factory()
            .setCache(downloadCache)
            .setCacheKeyFactory(keyFactory)
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(streaming)
    }

    /** Download writer source */
    fun downloadSource(): CacheDataSource =
        CacheDataSource.Factory()
            .setCache(downloadCache)
            .setCacheKeyFactory(keyFactory)
            .setUpstreamDataSourceFactory(resolvingHttp())
            .createDataSource()
}
