package com.you.music.ui.theme

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeStore by preferencesDataStore(name = "theme")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

data class Preset(
    val name: String,
    val color: Int,
    val secondary: Int = color
)

val Presets = listOf(
    Preset("Royal Gold", 0xFFE6BA60.toInt(), 0xFFB8862D.toInt()),
    Preset("Neon Pulse", 0xFF9D4EDD.toInt(), 0xFFFF2E93.toInt()),
    Preset("Cyber Pink", 0xFFFF2E93.toInt(), 0xFFFF7A00.toInt()),
    Preset("Electric Cyan", 0xFF00C2FF.toInt(), 0xFF7B2FF7.toInt()),
    Preset("Emerald Glow", 0xFF00E676.toInt(), 0xFF00BFA5.toInt()),
    Preset("Solar Flare", 0xFFFF6D00.toInt(), 0xFFFF2E63.toInt()),
    Preset("Aurora Mint", 0xFF00E5C3.toInt(), 0xFF3D5AFE.toInt()),
    Preset("Silver Mono", 0xFFD0D5E0.toInt(), 0xFF7E8799.toInt())
)

data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.DARK,
    val artColors: Boolean = true,
    val preset: Int = 0
)

class ThemeManager(context: Context) {

    private val store = context.applicationContext.themeStore

    private val modeKey = stringPreferencesKey("mode")
    private val artKey = booleanPreferencesKey("art")
    private val presetKey = intPreferencesKey("preset")

    val settings: Flow<ThemeSettings> = store.data.map { p ->
        ThemeSettings(
            mode = runCatching { ThemeMode.valueOf(p[modeKey] ?: "DARK") }
                .getOrDefault(ThemeMode.DARK),
            artColors = p[artKey] ?: true,
            preset = (p[presetKey] ?: 0).coerceIn(0, Presets.lastIndex)
        )
    }

    suspend fun setMode(mode: ThemeMode) {
        store.edit { it[modeKey] = mode.name }
    }

    suspend fun setArtColors(enabled: Boolean) {
        store.edit { it[artKey] = enabled }
    }

    suspend fun setPreset(index: Int) {
        store.edit { it[presetKey] = index.coerceIn(0, Presets.lastIndex) }
    }
}
