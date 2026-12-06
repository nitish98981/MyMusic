package com.you.music.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap

data class Pending(
    val song: Song,
    val video: Boolean,
    val paused: Boolean,
    val progress: Float,
    val quality: Int = 0
)

object Downloads {

    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _downloads = MutableStateFlow<List<Song>>(emptyList())
    val downloads: StateFlow<List<Song>> = _downloads

    private val _videos = MutableStateFlow<List<Song>>(emptyList())
    val videos: StateFlow<List<Song>> = _videos

    private val _pending = MutableStateFlow<List<Pending>>(emptyList())
    val pending: StateFlow<List<Pending>> = _pending

    // Active downloads tracked for DownloadService notification
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val writers = HashMap<String, CacheWriter>()
    private val running = HashSet<String>()

    // Downloaded video quality: 0 = Auto (360p), else 480/720/1080
    private val videoQ = ConcurrentHashMap<String, Int>()

    fun videoQualityOf(url: String): Int? = videoQ[url]

    private fun keyOf(song: Song, video: Boolean) = if (video) "v:" + song.url else song.url
    private fun keyOf(p: Pending) = keyOf(p.song, p.video)
    private fun findPending(key: String) = _pending.value.firstOrNull { keyOf(it) == key }

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences(
            Accounts.storeName("downloads"),
            Context.MODE_PRIVATE
        )
        _downloads.value = loadSongs("list")
        _videos.value = loadSongs("videos")
        _pending.value = loadPending()
        loadVideoQ()
    }

    fun toggle(song: Song) {
        if (_downloads.value.any { it.url == song.url }) remove(song) else download(song)
    }

    fun download(song: Song) {
        if (Privacy.isActive()) {
            _error.value = UiText.pick(
                "Downloads are disabled in Privacy mode",
                "Privacy mode me download abhi band hai"
            )
            return
        }
        if (_downloads.value.any { it.url == song.url }) return
        _error.value = null
        launchDownload(song, false, 0)
    }

    /** quality: 0 = Auto (single 360p file), else HD height such as 480, 720, 1080 */
    fun downloadVideo(song: Song, quality: Int = 0) {
        if (Privacy.isActive()) {
            _error.value = UiText.pick(
                "Downloads are disabled in Privacy mode",
                "Privacy mode me download abhi band hai"
            )
            return
        }
        if (_videos.value.any { it.url == song.url }) return
        _error.value = null
        launchDownload(song, true, quality)
    }

    fun pause(p: Pending) {
        val key = keyOf(p)
        setPending(p.song, p.video, paused = true, progress = null, save = true)
        synchronized(writers) { writers[key]?.cancel() }
    }

    fun resume(p: Pending) {
        _error.value = null
        launchDownload(p.song, p.video, p.quality)
    }

    fun cancel(p: Pending) {
        val key = keyOf(p)
        _pending.update { l -> l.filter { keyOf(it) != key } }
        savePending()
        synchronized(writers) { writers[key]?.cancel() }
        scope.launch {
            var n = 0
            while (n < 15 && synchronized(running) { running.contains(key) }) {
                delay(200)
                n++
            }
            if (!p.video) {
                removeCache(p.song.url)
            } else if (p.quality > 0) {
                removeCache("vo:${p.quality}:${p.song.url}")
                if (_downloads.value.none { it.url == p.song.url }) removeCache(p.song.url)
            } else {
                removeCache("video:" + p.song.url)
            }
        }
    }

    fun remove(song: Song) {
        scope.launch {
            val needsAudio = (videoQ[song.url] ?: 0) > 0 &&
                _videos.value.any { it.url == song.url }
            if (!needsAudio) removeCache(song.url)
            _downloads.value = _downloads.value.filter { it.url != song.url }
            save()
        }
    }

    fun removeVideo(song: Song) {
        scope.launch {
            val q = videoQ[song.url] ?: 0
            if (q > 0) {
                removeCache("vo:$q:${song.url}")
                if (_downloads.value.none { it.url == song.url }) removeCache(song.url)
            } else {
                removeCache("video:" + song.url)
            }
            videoQ.remove(song.url)
            _videos.value = _videos.value.filter { it.url != song.url }
            save()
        }
    }

    private fun removeCache(key: String) {
        try {
            AudioCache.downloadCache.removeResource(key)
        } catch (_: Throwable) {
            // ignore
        }
    }

    private fun launchDownload(song: Song, video: Boolean, quality: Int) {
        val key = keyOf(song, video)
        synchronized(running) { if (!running.add(key)) return }

        val startP = findPending(key)?.progress ?: 0f
        setPending(song, video, paused = false, progress = startP, save = true, quality = quality)
        _progress.update { it + (key to startP) }
        startService()

        scope.launch {
            var finished = false
            try {
                val enc = Uri.encode(song.url)
                val stages = when {
                    !video -> listOf("yt://resolve?m=audio&u=$enc")
                    quality > 0 -> listOf(
                        "yt://resolve?m=vo&q=$quality&u=$enc",
                        "yt://resolve?m=audio&u=$enc"
                    )
                    else -> listOf("yt://resolve?m=video&u=$enc")
                }

                for ((i, s) in stages.withIndex()) {
                    val st = findPending(key)
                    if (st == null || st.paused) throw InterruptedIOException()

                    val start = if (i == 0) 0f else 0.92f
                    val span = if (stages.size == 1) 1f else if (i == 0) 0.92f else 0.08f

                    val writer = CacheWriter(
                        AudioCache.downloadSource(),
                        DataSpec.Builder().setUri(Uri.parse(s)).build(),
                        null,
                        CacheWriter.ProgressListener { requestLength, bytesCached, _ ->
                            if (requestLength > 0) {
                                val p = (start + span * (bytesCached.toFloat() / requestLength))
                                    .coerceIn(0f, 1f)
                                _progress.update { it + (key to p) }
                                updateProgress(key, p)
                            }
                        }
                    )
                    synchronized(writers) { writers[key] = writer }
                    writer.cache()
                }
                finished = true
            } catch (e: Throwable) {
                val st = findPending(key)
                val quiet = st == null || st.paused
                if (!quiet) {
                    _error.value = "Download error: ${e.javaClass.simpleName}: ${e.message}"
                    setPending(song, video, paused = true, progress = null, save = true)
                }
            } finally {
                synchronized(writers) { writers.remove(key) }
                synchronized(running) { running.remove(key) }
                _progress.update { it - key }
            }

            if (finished) {
                if (video) {
                    videoQ[song.url] = quality
                    _videos.value = _videos.value.filter { it.url != song.url } + song
                } else {
                    _downloads.value = _downloads.value.filter { it.url != song.url } + song
                }
                _pending.update { l -> l.filter { keyOf(it) != key } }
                save()
                savePending()
            }
        }
    }

    private fun setPending(
        song: Song,
        video: Boolean,
        paused: Boolean,
        progress: Float?,
        save: Boolean,
        quality: Int? = null
    ) {
        val key = keyOf(song, video)
        _pending.update { list ->
            val old = list.firstOrNull { keyOf(it) == key }
            val item = Pending(
                song,
                video,
                paused,
                progress ?: old?.progress ?: 0f,
                quality ?: old?.quality ?: 0
            )
            if (old == null) list + item
            else list.map { if (keyOf(it) == key) item else it }
        }
        if (save) savePending()
    }

    private fun updateProgress(key: String, p: Float) {
        _pending.update { list ->
            list.map { if (keyOf(it) == key) it.copy(progress = p) else it }
        }
    }

    private fun startService() {
        try {
            ContextCompat.startForegroundService(
                appContext,
                Intent(appContext, DownloadService::class.java)
            )
        } catch (_: Throwable) {
            // download still runs while app stays open
        }
    }

    private fun songJson(s: Song): JSONObject =
        JSONObject()
            .put("title", s.title)
            .put("artist", s.artist)
            .put("url", s.url)
            .put("thumb", s.thumb ?: "")

    private fun songFrom(o: JSONObject): Song =
        Song(
            title = o.getString("title"),
            artist = o.getString("artist"),
            url = o.getString("url"),
            thumb = o.optString("thumb").ifEmpty { null }
        )

    private fun save() {
        val a = JSONArray()
        _downloads.value.forEach { a.put(songJson(it)) }
        val v = JSONArray()
        _videos.value.forEach { v.put(songJson(it)) }
        val q = JSONObject()
        videoQ.forEach { (k, value) -> q.put(k, value) }
        prefs.edit()
            .putString("list", a.toString())
            .putString("videos", v.toString())
            .putString("videoq", q.toString())
            .apply()
    }

    private fun savePending() {
        val arr = JSONArray()
        _pending.value.forEach {
            arr.put(songJson(it.song).put("video", it.video).put("q", it.quality))
        }
        prefs.edit().putString("pending", arr.toString()).apply()
    }

    private fun loadSongs(name: String): List<Song> {
        return try {
            val arr = JSONArray(prefs.getString(name, "[]"))
            (0 until arr.length()).map { songFrom(arr.getJSONObject(it)) }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun loadVideoQ() {
        videoQ.clear()
        try {
            val o = JSONObject(prefs.getString("videoq", "{}"))
            o.keys().forEach { k -> videoQ[k] = o.getInt(k) }
        } catch (_: Throwable) {
            // ignore
        }
    }

    private fun loadPending(): List<Pending> {
        return try {
            val arr = JSONArray(prefs.getString("pending", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Pending(songFrom(o), o.optBoolean("video", false), true, 0f, o.optInt("q", 0))
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
