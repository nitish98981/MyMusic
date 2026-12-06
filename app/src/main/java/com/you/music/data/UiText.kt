package com.you.music.data

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Controls app UI copy language: English (default) or Hinglish */
object UiText {
    private val _hinglish = MutableStateFlow(false)
    val hinglish: StateFlow<Boolean> = _hinglish

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        _hinglish.value = Prefs.uiStyle(context) == "hinglish"
    }

    fun setHinglish(context: Context, enabled: Boolean) {
        initialized = true
        Prefs.setUiStyle(context, if (enabled) "hinglish" else "english")
        _hinglish.value = enabled
    }

    /** Non-composable helper (for Toasts / Services / Callbacks) */
    fun pick(en: String, hi: String): String = if (_hinglish.value) hi else en
}

/** Composable helper: live-switches UI text between English and Hinglish */
@Composable
fun tr(en: String, hi: String): String {
    val isHinglish by UiText.hinglish.collectAsState()
    return if (isHinglish) hi else en
}
