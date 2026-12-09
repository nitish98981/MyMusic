package com.you.music.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Online Cloud Login & Real-Time Backup powered by Supabase Auth + PostgreSQL RLS.
 * Syncs Liked Songs, Playlists, Following Channels, History, Video Likes/History, and Dislikes.
 */
object CloudSync {

    private const val SUPABASE_URL = "https://ooypoxydrrdkwbvjaheg.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_Gn18E3YMkD4SO-D_XZdRlg_maT2UGN9"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var prefs: SharedPreferences? = null
    private var uploadJob: Job? = null
    private var observing = false

    @Volatile
    private var applyingCloud = false

    private val _email = MutableStateFlow<String?>(null)
    val email: StateFlow<String?> = _email

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("cloud_auth", Context.MODE_PRIVATE)
        prefs = p
        val savedEmail = p.getString("email", null)
        val savedUid = p.getString("user_id", null)
        if (!savedEmail.isNullOrBlank() && !savedUid.isNullOrBlank()) {
            _email.value = savedEmail
            _status.value = formatLastSync(p.getLong("last_sync", 0L))
            scope.launch { syncNowInternal(mergeFirst = true) }
        }
        startAutoObservers()
    }

    private fun startAutoObservers() {
        if (observing) return
        observing = true
        val trigger: () -> Unit = {
            if (!applyingCloud && _email.value != null) {
                schedulePush()
            }
        }
        scope.launch { Likes.liked.drop(1).collect { trigger() } }
        scope.launch { Playlists.all.drop(1).collect { trigger() } }
        scope.launch { Follows.channels.drop(1).collect { trigger() } }
        scope.launch { History.recent.drop(1).collect { trigger() } }
        scope.launch { VideoLibrary.liked.drop(1).collect { trigger() } }
        scope.launch { VideoLibrary.recent.drop(1).collect { trigger() } }
        scope.launch { VideoLibrary.disliked.drop(1).collect { trigger() } }
    }

    private fun schedulePush() {
        uploadJob?.cancel()
        uploadJob = scope.launch {
            delay(2500)
            pushCurrentInternal()
        }
    }

    /** Creates a new online cloud account. Returns error message or null on success. */
    suspend fun signUp(rawEmail: String, password: String): String? = withContext(Dispatchers.IO) {
        val mail = rawEmail.trim().lowercase(Locale.ROOT)
        if (!mail.contains("@") || !mail.contains(".")) {
            return@withContext UiText.pick("Enter a valid email address", "Sahi email address daalo")
        }
        if (password.length < 6) {
            return@withContext UiText.pick(
                "Password must be at least 6 characters",
                "Password kam se kam 6 akshar ka rakho"
            )
        }
        _busy.value = true
        try {
            val payload = JSONObject()
                .put("email", mail)
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/signup")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext parseAuthError(body, res.code)
                }
                val json = JSONObject(body)
                val token = json.optString("access_token")
                if (token.isBlank()) {
                    return@withContext UiText.pick(
                        "Account created! Check your email to verify, then login.",
                        "Account ban gaya! Email verify karke login karo."
                    )
                }
                saveSession(json, mail)
                syncNowInternal(mergeFirst = true)
                null
            }
        } catch (e: Throwable) {
            UiText.pick("Network error: ${e.message}", "Internet error: ${e.message}")
        } finally {
            _busy.value = false
        }
    }

    /** Logs into an existing cloud account and merges cloud + local library. */
    suspend fun signIn(rawEmail: String, password: String): String? = withContext(Dispatchers.IO) {
        val mail = rawEmail.trim().lowercase(Locale.ROOT)
        if (mail.isBlank() || password.isBlank()) {
            return@withContext UiText.pick("Enter email and password", "Email aur password daalo")
        }
        _busy.value = true
        try {
            val payload = JSONObject()
                .put("email", mail)
                .put("password", password)
                .toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=password")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    return@withContext parseAuthError(body, res.code)
                }
                val json = JSONObject(body)
                saveSession(json, mail)
                syncNowInternal(mergeFirst = true)
                null
            }
        } catch (e: Throwable) {
            UiText.pick("Network error: ${e.message}", "Internet error: ${e.message}")
        } finally {
            _busy.value = false
        }
    }

    /** Sends a password reset link to the user's email */
    suspend fun resetPassword(rawEmail: String): String? = withContext(Dispatchers.IO) {
        val mail = rawEmail.trim().lowercase(Locale.ROOT)
        if (!mail.contains("@") || !mail.contains(".")) {
            return@withContext UiText.pick("Enter your registered email first", "Pehle apna email daalo")
        }
        _busy.value = true
        try {
            val payload = JSONObject().put("email", mail).toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/recover")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) parseAuthError(body, res.code) else null
            }
        } catch (e: Throwable) {
            UiText.pick("Network error: ${e.message}", "Internet error: ${e.message}")
        } finally {
            _busy.value = false
        }
    }

    /** Manual sync trigger from Settings */
    fun syncNow() {
        if (_email.value == null) return
        scope.launch {
            _busy.value = true
            try {
                syncNowInternal(mergeFirst = true)
            } finally {
                _busy.value = false
            }
        }
    }

    /** Logs out of cloud sync (keeps local likes/playlists untouched on this phone) */
    fun signOut() {
        uploadJob?.cancel()
        val oldToken = prefs?.getString("access_token", null)
        prefs?.edit()?.clear()?.apply()
        _email.value = null
        _status.value = ""
        if (!oldToken.isNullOrBlank()) {
            scope.launch {
                try {
                    val req = Request.Builder()
                        .url("$SUPABASE_URL/auth/v1/logout")
                        .header("apikey", PUBLISHABLE_KEY)
                        .header("Authorization", "Bearer $oldToken")
                        .post("{}".toRequestBody(JSON_MEDIA))
                        .build()
                    client.newCall(req).execute().close()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun saveSession(json: JSONObject, fallbackEmail: String) {
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val expiresIn = json.optLong("expires_in", 3600L)
        val userObj = json.optJSONObject("user")
        val uid = userObj?.optString("id").orEmpty()
        val mail = userObj?.optString("email")?.takeIf { it.isNotBlank() } ?: fallbackEmail

        prefs?.edit()
            ?.putString("access_token", access)
            ?.putString("refresh_token", refresh)
            ?.putLong("expires_at", System.currentTimeMillis() + expiresIn * 1000L)
            ?.putString("user_id", uid)
            ?.putString("email", mail)
            ?.apply()
        _email.value = mail
    }

    private fun ensureValidToken(): Pair<String, String>? {
        val p = prefs ?: return null
        val uid = p.getString("user_id", null) ?: return null
        val access = p.getString("access_token", null).orEmpty()
        val refresh = p.getString("refresh_token", null).orEmpty()
        val expiresAt = p.getLong("expires_at", 0L)

        if (access.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000L) {
            return uid to access
        }
        if (refresh.isBlank()) return null

        return try {
            val payload = JSONObject().put("refresh_token", refresh).toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    if (res.code == 400 || res.code == 401) {
                        p.edit().clear().apply()
                        _email.value = null
                    }
                    return null
                }
                val json = JSONObject(body)
                val newAccess = json.optString("access_token")
                if (newAccess.isBlank()) return null
                saveSession(json, p.getString("email", "") ?: "")
                val newUid = p.getString("user_id", uid) ?: uid
                newUid to newAccess
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun syncNowInternal(mergeFirst: Boolean) {
        val creds = ensureValidToken() ?: return
        val (uid, token) = creds
        _status.value = UiText.pick("Syncing...", "Sync ho raha hai...")

        if (mergeFirst) {
            val cloudData = pullCloudData(uid, token)
            if (cloudData != null) {
                applyCloudData(cloudData)
            }
        }
        val ok = pushLocalData(uid, token)
        if (ok) {
            val now = System.currentTimeMillis()
            prefs?.edit()?.putLong("last_sync", now)?.apply()
            _status.value = formatLastSync(now)
        } else {
            _status.value = UiText.pick("Sync paused (offline)", "Sync pending (offline)")
        }
    }

    private fun pushCurrentInternal() {
        val creds = ensureValidToken() ?: return
        val (uid, token) = creds
        val ok = pushLocalData(uid, token)
        if (ok) {
            val now = System.currentTimeMillis()
            prefs?.edit()?.putLong("last_sync", now)?.apply()
            _status.value = formatLastSync(now)
        }
    }

    private fun pullCloudData(uid: String, token: String): JSONObject? {
        return try {
            val req = Request.Builder()
                .url("$SUPABASE_URL/rest/v1/user_sync?user_id=eq.$uid&select=data")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val arr = JSONArray(res.body?.string() ?: "[]")
                if (arr.length() == 0) null else arr.getJSONObject(0).optJSONObject("data")
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun pushLocalData(uid: String, token: String): Boolean {
        return try {
            val bodyJson = JSONObject()
                .put("user_id", uid)
                .put("data", buildLocalPayload())
                .put("updated_at", isoUtcNow())
                .toString()

            val req = Request.Builder()
                .url("$SUPABASE_URL/rest/v1/user_sync?on_conflict=user_id")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $token")
                .header("Content-Type", "application/json")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(bodyJson.toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { res -> res.isSuccessful }
        } catch (_: Throwable) {
            false
        }
    }

    private fun buildLocalPayload(): JSONObject {
        val likesArr = JSONArray().apply { Likes.liked.value.forEach { put(it.toJson()) } }
        val historyArr = JSONArray().apply { History.recent.value.take(50).forEach { put(it.toJson()) } }
        val playlistsArr = JSONArray().apply {
            Playlists.all.value.forEach { p ->
                val songsArr = JSONArray().apply { p.songs.forEach { put(it.toJson()) } }
                put(JSONObject().put("id", p.id).put("name", p.name).put("songs", songsArr))
            }
        }
        val followsArr = JSONArray().apply {
            Follows.channels.value.forEach { ch ->
                put(
                    JSONObject()
                        .put("name", ch.name)
                        .put("url", ch.url)
                        .put("avatar", ch.avatar ?: "")
                )
            }
        }
        val vLikedArr = JSONArray().apply { VideoLibrary.liked.value.forEach { put(it.toJson()) } }
        val vRecentArr = JSONArray().apply { VideoLibrary.recent.value.take(60).forEach { put(it.toJson()) } }
        val dislikedArr = JSONArray().apply { VideoLibrary.disliked.value.forEach { put(it) } }

        return JSONObject()
            .put("likes", likesArr)
            .put("playlists", playlistsArr)
            .put("history", historyArr)
            .put("follows", followsArr)
            .put("videoLiked", vLikedArr)
            .put("videoRecent", vRecentArr)
            .put("disliked", dislikedArr)
    }

    private fun applyCloudData(data: JSONObject) {
        applyingCloud = true
        try {
            val likes = parseSongList(data.optJSONArray("likes"))
            if (likes.isNotEmpty()) Likes.mergeFromCloud(likes)

            val playlists = parsePlaylistList(data.optJSONArray("playlists"))
            if (playlists.isNotEmpty()) Playlists.mergeFromCloud(playlists)

            val history = parseSongList(data.optJSONArray("history"))
            if (history.isNotEmpty()) History.mergeFromCloud(history)

            val follows = parseChannelList(data.optJSONArray("follows"))
            if (follows.isNotEmpty()) Follows.mergeFromCloud(follows)

            val vLiked = parseSongList(data.optJSONArray("videoLiked"))
            val vRecent = parseSongList(data.optJSONArray("videoRecent"))
            val disliked = parseStringSet(data.optJSONArray("disliked"))
            if (vLiked.isNotEmpty() || vRecent.isNotEmpty() || disliked.isNotEmpty()) {
                VideoLibrary.mergeFromCloud(vRecent, vLiked, disliked)
            }
        } catch (_: Throwable) {
            // keep local data intact if cloud JSON has unexpected fields
        } finally {
            applyingCloud = false
        }
    }

    private fun parseSongList(arr: JSONArray?): List<Song> {
        if (arr == null) return emptyList()
        val out = ArrayList<Song>(arr.length())
        for (i in 0 until arr.length()) {
            try {
                out.add(arr.getJSONObject(i).toSong())
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun parsePlaylistList(arr: JSONArray?): List<Playlist> {
        if (arr == null) return emptyList()
        val out = ArrayList<Playlist>(arr.length())
        for (i in 0 until arr.length()) {
            try {
                val o = arr.getJSONObject(i)
                out.add(
                    Playlist(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        songs = parseSongList(o.optJSONArray("songs"))
                    )
                )
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun parseChannelList(arr: JSONArray?): List<Channel> {
        if (arr == null) return emptyList()
        val out = ArrayList<Channel>(arr.length())
        for (i in 0 until arr.length()) {
            try {
                val o = arr.getJSONObject(i)
                out.add(
                    Channel(
                        name = o.getString("name"),
                        url = o.getString("url"),
                        avatar = o.optString("avatar").ifEmpty { null }
                    )
                )
            } catch (_: Throwable) {
            }
        }
        return out
    }

    private fun parseStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val out = HashSet<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }

    private fun parseAuthError(body: String, code: Int): String {
        return try {
            val o = JSONObject(body)
            o.optString("msg").ifBlank {
                o.optString("error_description").ifBlank {
                    o.optString("message").ifBlank {
                        o.optString("error").ifBlank { "Error ($code)" }
                    }
                }
            }
        } catch (_: Throwable) {
            "Error ($code)"
        }
    }

    private fun isoUtcNow(): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())

    private fun formatLastSync(ms: Long): String {
        if (ms <= 0L) return UiText.pick("Cloud sync active", "Cloud sync chalu hai")
        val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(ms))
        return UiText.pick("Synced at $time", "Sync hua: $time")
    }
}
