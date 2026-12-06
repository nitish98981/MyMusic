package com.you.music.ui

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.you.music.data.Privacy
import com.you.music.data.tr
import com.you.music.ui.theme.neon
import java.net.URLEncoder

private val domainRegex = Regex("^[\\w-]+(\\.[\\w-]+)+(:\\d+)?(/\\S*)?$")

private class BrowserTab(val id: Int, val web: WebView) {
    var url by mutableStateOf("")
    var title by mutableStateOf("")
    var progress by mutableIntStateOf(0)
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

private fun homeUrl(google: Boolean, priv: Boolean): String = when {
    priv -> "https://duckduckgo.com/?kl=wt-wt"
    google -> "https://www.google.com/"
    else -> "https://duckduckgo.com/"
}

private fun searchUrl(q: String, google: Boolean, priv: Boolean): String = when {
    priv -> "https://duckduckgo.com/?q=${enc(q)}&kl=wt-wt&ia=web"
    google -> "https://www.google.com/search?q=${enc(q)}"
    else -> "https://duckduckgo.com/?q=${enc(q)}&ia=web"
}

private fun targetUrl(input: String, google: Boolean, priv: Boolean): String {
    val q = input.trim()
    if (q.startsWith("http://") || q.startsWith("https://")) return q
    if (domainRegex.matches(q)) return "https://$q"
    return searchUrl(q, google, priv)
}

private fun queryOf(url: String): String? = try {
    val u = Uri.parse(url)
    val host = u.host ?: ""
    if (host.contains("duckduckgo.com") || host.contains("google.")) u.getQueryParameter("q")
    else null
} catch (_: Throwable) {
    null
}

private fun displayOf(url: String): String {
    if (url.isBlank()) return ""
    val q = queryOf(url)
    if (!q.isNullOrBlank()) return q
    val u = try {
        Uri.parse(url)
    } catch (_: Throwable) {
        return url
    }
    val host = u.host ?: return url
    val path = u.path ?: ""
    if ((host.contains("duckduckgo.com") || host.contains("google.")) &&
        (path.isEmpty() || path == "/")
    ) return ""
    return url.removePrefix("https://").removePrefix("http://").removeSuffix("/")
}

private fun destroyTab(t: BrowserTab) {
    try {
        t.web.stopLoading()
        (t.web.parent as? ViewGroup)?.removeView(t.web)
        t.web.clearHistory()
        t.web.clearCache(true)
        t.web.destroy()
    } catch (_: Throwable) {
        // ignore
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(initialQuery: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    val focus = LocalFocusManager.current
    val priv by Privacy.active.collectAsState()

    var google by remember { mutableStateOf(false) }
    var nextId by remember { mutableIntStateOf(1) }
    val tabs = remember { mutableStateListOf<BrowserTab>() }
    var cur by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }

    val makeTab: (String) -> BrowserTab = { startUrl ->
        val wv = WebView(ctx)
        val tab = BrowserTab(nextId, wv)
        nextId += 1

        val s = wv.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.setGeolocationEnabled(false)
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.setSupportMultipleWindows(false)
        s.cacheMode = if (priv) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(!priv)
        cm.setAcceptThirdPartyCookies(wv, false)

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val sch = request.url.scheme
                return sch != "http" && sch != "https"
            }

            override fun doUpdateVisitedHistory(view: WebView, u: String?, isReload: Boolean) {
                if (u != null) tab.url = u
            }

            override fun onPageFinished(view: WebView, u: String?) {
                if (u != null) tab.url = u
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                tab.progress = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) tab.title = title
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback
            ) {
                callback.invoke(origin, false, false)
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                request.deny()
            }
        }

        wv.loadUrl(startUrl)
        tab
    }

    LaunchedEffect(Unit) {
        if (tabs.isEmpty()) {
            val start = if (initialQuery.isNotBlank()) targetUrl(initialQuery, false, priv)
            else homeUrl(false, priv)
            tabs.add(makeTab(start))
        }
    }

    val tab = tabs.getOrNull(cur)

    LaunchedEffect(tab?.id, tab?.url, editing) {
        if (!editing) text = displayOf(tab?.url ?: "")
    }

    LaunchedEffect(tab?.url) {
        val u = tab?.url ?: ""
        if (!priv) {
            if (u.contains("google.")) google = true
            else if (u.contains("duckduckgo.com")) google = false
        }
    }

    val go: (String) -> Unit = { input ->
        val t = tabs.getOrNull(cur)
        if (t != null && input.isNotBlank()) {
            t.web.loadUrl(targetUrl(input, google, priv))
            focus.clearFocus()
        }
    }

    val switchEngine: (Boolean) -> Unit = { g ->
        google = g
        val t = tabs.getOrNull(cur)
        if (t != null) {
            val q = queryOf(t.url)
            t.web.loadUrl(
                if (!q.isNullOrBlank()) searchUrl(q, g, priv) else homeUrl(g, priv)
            )
        }
    }

    val addTab: () -> Unit = {
        if (tabs.size < 5) {
            tabs.add(makeTab(homeUrl(google, priv)))
            cur = tabs.lastIndex
        }
    }

    val closeTab: (Int) -> Unit = { i ->
        if (i in tabs.indices) {
            val t = tabs.removeAt(i)
            destroyTab(t)
            if (tabs.isEmpty()) {
                onClose()
            } else {
                if (i < cur) cur -= 1
                cur = cur.coerceIn(0, tabs.lastIndex)
            }
        }
    }

    BackHandler {
        val t = tabs.getOrNull(cur)
        if (t != null && t.web.canGoBack()) t.web.goBack()
        else if (tabs.size > 1) closeTab(cur)
        else onClose()
    }

    // Wipe history, cookies, and web storage immediately on close
    DisposableEffect(Unit) {
        onDispose {
            tabs.forEach { destroyTab(it) }
            tabs.clear()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
    }

    NeonBackdrop(intensity = 0.7f) {
        Column(Modifier.fillMaxSize()) {
            // Neon Glass Address Bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassIconButton(onClick = onClose, size = 40.dp) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .glassSurface(corner = 24.dp, strong = editing, accentBorder = editing)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (priv) Icons.Rounded.Lock else Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (priv || editing) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) {
                            Text(
                                text = tr("Search or enter URL", "Search ya website"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(n.accentEnd),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { go(text) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { editing = it.isFocused }
                        )
                    }
                    if (text.isNotEmpty()) {
                        IconButton(
                            onClick = { text = "" },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                GlassIconButton(onClick = { tab?.web?.reload() }, size = 40.dp) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Neon Tab Strip
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { i, t ->
                    val selected = i == cur
                    val fg = if (selected) neonOnAccent() else MaterialTheme.colorScheme.onSurfaceVariant
                    val pillShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .then(
                                if (selected) Modifier.background(neonGradientBrush(), pillShape)
                                else Modifier
                                    .background(n.glassFill, pillShape)
                                    .border(1.dp, n.glassBorderSoft, pillShape)
                            )
                            .clickable { cur = i }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = t.title.ifBlank { "Tab ${i + 1}" }.take(14),
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = fg
                        )
                        if (tabs.size > 1) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close tab",
                                tint = fg,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { closeTab(i) }
                            )
                        }
                    }
                }
                if (tabs.size < 5) {
                    GlassIconButton(onClick = addTab, size = 32.dp) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "New tab",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (priv) {
                Text(
                    tr(
                        "Private browsing: DuckDuckGo only • Location blocked • Auto-wiped on close",
                        "Private browsing: sirf DuckDuckGo, location block, band hote hi sab saaf"
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = n.accentEnd
                )
            } else {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonChip(
                        selected = !google,
                        label = "DuckDuckGo",
                        onClick = { switchEngine(false) }
                    )
                    NeonChip(
                        selected = google,
                        label = "Google",
                        onClick = { switchEngine(true) }
                    )
                }
            }

            if (tab != null) {
                if (tab.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { tab.progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = n.accentEnd,
                        trackColor = Color.Transparent
                    )
                }
                key(tab.id) {
                    AndroidView(
                        factory = {
                            (tab.web.parent as? ViewGroup)?.removeView(tab.web)
                            tab.web
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}
