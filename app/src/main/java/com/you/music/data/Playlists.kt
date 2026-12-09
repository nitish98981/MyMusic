package com.you.music.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

data class Playlist(val id: String, val name: String, val songs: List<Song>)

object Playlists {

    private lateinit var prefs: SharedPreferences

    private val _all = MutableStateFlow<List<Playlist>>(emptyList())
    val all: StateFlow<List<Playlist>> = _all

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(
            Accounts.storeName("playlists"),
            Context.MODE_PRIVATE
        )
        _all.value = load()
    }

    fun create(name: String): String {
        val id = System.currentTimeMillis().toString()
        _all.value = _all.value + Playlist(id, name, emptyList())
        save()
        return id
    }

    fun createWith(name: String, songs: List<Song>): String {
        val id = System.currentTimeMillis().toString()
        _all.value = _all.value + Playlist(id, name, songs.distinctBy { it.url })
        save()
        return id
    }

    fun delete(id: String) {
        _all.value = _all.value.filter { it.id != id }
        save()
    }

    fun addSong(id: String, song: Song) {
        _all.value = _all.value.map { p ->
            if (p.id == id && p.songs.none { it.url == song.url }) {
                p.copy(songs = p.songs + song)
            } else p
        }
        save()
    }

    fun removeSong(id: String, url: String) {
        _all.value = _all.value.map { p ->
            if (p.id == id) p.copy(songs = p.songs.filter { it.url != url }) else p
        }
        save()
    }

    fun mergeFromCloud(cloud: List<Playlist>) {
        val byKey = LinkedHashMap<String, Playlist>()
        _all.value.forEach { p -> byKey[p.id] = p }
        cloud.forEach { cp ->
            val existing = byKey[cp.id]
                ?: byKey.values.firstOrNull { it.name.equals(cp.name, ignoreCase = true) }
            if (existing != null) {
                val mergedSongs = (existing.songs + cp.songs).distinctBy { it.url }
                byKey[existing.id] = existing.copy(songs = mergedSongs)
            } else {
                byKey[cp.id] = cp.copy(songs = cp.songs.distinctBy { it.url })
            }
        }
        val merged = byKey.values.toList()
        if (merged != _all.value) {
            _all.value = merged
            save()
        }
    }

    private fun save() {
        val arr = JSONArray()
        _all.value.forEach { p ->
            val songs = JSONArray()
            p.songs.forEach { songs.put(it.toJson()) }
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("songs", songs)
            )
        }
        prefs.edit().putString("list", arr.toString()).apply()
    }

    private fun load(): List<Playlist> = try {
        val arr = JSONArray(prefs.getString("list", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val songsArr = o.getJSONArray("songs")
            Playlist(
                id = o.getString("id"),
                name = o.getString("name"),
                songs = (0 until songsArr.length()).map { songsArr.getJSONObject(it).toSong() }
            )
        }
    } catch (_: Throwable) {
        emptyList()
    }
}
