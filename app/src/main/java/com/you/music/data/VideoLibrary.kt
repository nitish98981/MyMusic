package com.you.music.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray

/** Tracks whether the current playback session started from the Video section or Music section */
object PlaybackSource {
    @Volatile
    var inVideoSection: Boolean = false
}

/**
 * Isolated Video-section history & likes (separate from Music history/likes so
 * Music playback never leaks into Video recommendations) + global Disliked URLs.
 */
object VideoLibrary {

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private var currentStoreName: String = ""

    private val _recent = MutableStateFlow<List<Song>>(emptyList())
    val recent: StateFlow<List<Song>> = _recent

    private val _liked = MutableStateFlow<List<Song>>(emptyList())
    val liked: StateFlow<List<Song>> = _liked

    private val _disliked = MutableStateFlow<Set<String>>(emptySet())
    val disliked: StateFlow<Set<String>> = _disliked

    fun init(context: Context) {
        appContext = context.applicationContext
        syncStore()
    }

    private fun syncStore() {
        val ctx = appContext ?: return
        val wanted = Accounts.storeName("video_library")
        if (prefs != null && currentStoreName == wanted) return
        currentStoreName = wanted
        val p = ctx.getSharedPreferences(wanted, Context.MODE_PRIVATE)
        prefs = p
        _recent.value = loadSongs(p, "recent")
        _liked.value = loadSongs(p, "liked")
        _disliked.value = loadStrings(p, "disliked")
    }

    fun addRecent(song: Song) {
        syncStore()
        _recent.value = (listOf(song) + _recent.value.filter { it.url != song.url }).take(60)
        saveSongs("recent", _recent.value)
    }

    fun toggleLike(song: Song) {
        syncStore()
        val already = _liked.value.any { it.url == song.url }
        _liked.value = if (already) {
            _liked.value.filter { it.url != song.url }
        } else {
            undislike(song.url)
            listOf(song) + _liked.value
        }
        saveSongs("liked", _liked.value)
    }

    fun isLiked(url: String): Boolean {
        syncStore()
        return _liked.value.any { it.url == url }
    }

    fun dislike(url: String) {
        if (url.isEmpty()) return
        syncStore()
        if (url !in _disliked.value) {
            _disliked.value = _disliked.value + url
            saveStrings("disliked", _disliked.value)
        }
    }

    fun undislike(url: String) {
        if (url.isEmpty()) return
        syncStore()
        if (url in _disliked.value) {
            _disliked.value = _disliked.value - url
            saveStrings("disliked", _disliked.value)
        }
    }

    fun isDisliked(url: String): Boolean {
        syncStore()
        return url in _disliked.value
    }

    fun mergeFromCloud(
        cloudRecent: List<Song>,
        cloudLiked: List<Song>,
        cloudDisliked: Set<String>
    ) {
        syncStore()
        val mRecent = (_recent.value + cloudRecent).distinctBy { it.url }.take(60)
        if (mRecent != _recent.value) {
            _recent.value = mRecent
            saveSongs("recent", mRecent)
        }
        val mLiked = (_liked.value + cloudLiked).distinctBy { it.url }
        if (mLiked != _liked.value) {
            _liked.value = mLiked
            saveSongs("liked", mLiked)
        }
        val mDisliked = _disliked.value + cloudDisliked
        if (mDisliked != _disliked.value) {
            _disliked.value = mDisliked
            saveStrings("disliked", mDisliked)
        }
    }

    private fun saveSongs(key: String, list: List<Song>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs?.edit()?.putString(key, arr.toString())?.apply()
    }

    private fun loadSongs(p: SharedPreferences, key: String): List<Song> = try {
        val arr = JSONArray(p.getString(key, "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it).toSong() }
    } catch (_: Throwable) {
        emptyList()
    }

    private fun saveStrings(key: String, set: Set<String>) {
        val arr = JSONArray()
        set.forEach { arr.put(it) }
        prefs?.edit()?.putString(key, arr.toString())?.apply()
    }

    private fun loadStrings(p: SharedPreferences, key: String): Set<String> = try {
        val arr = JSONArray(p.getString(key, "[]"))
        (0 until arr.length()).map { arr.getString(it) }.toSet()
    } catch (_: Throwable) {
        emptySet()
    }
}
