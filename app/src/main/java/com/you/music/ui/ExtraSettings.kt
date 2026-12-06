package com.you.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.you.music.data.AppLanguage
import com.you.music.data.DataSaver
import com.you.music.data.Lang
import com.you.music.data.Prefs
import com.you.music.data.UiText
import com.you.music.data.VideoLayout
import com.you.music.data.tr
import com.you.music.playback.SleepTimer
import com.you.music.ui.theme.neon
import kotlinx.coroutines.delay

@Composable
fun ExtraSettings() {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    var volumeShortcut by remember { mutableStateOf(Prefs.volumeShortcut(ctx)) }
    var dataSaver by remember { mutableStateOf(DataSaver.enabled) }

    // Language & Text Style Card
    SettingsGroupCard(
        icon = Icons.Rounded.Translate,
        title = tr("Language & Text Style", "Bhasha / Language")
    ) {
        UiStyleSetting()
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = n.glassBorderSoft)
        Spacer(Modifier.height(14.dp))
        ContentLanguageSetting()
    }

    // Video Layout Card
    SettingsGroupCard(
        icon = Icons.Rounded.GridView,
        title = tr("Video Feed Layout", "Video home layout")
    ) {
        VideoLayoutSetting()
    }

    // Playback & Data Saver Card
    SettingsGroupCard(
        icon = Icons.Rounded.Tune,
        title = tr("Playback & Data", "Playback & Data")
    ) {
        SettingsSwitchRow(
            title = tr("Volume Up shortcut", "Volume button shortcut"),
            subtitle = tr(
                "Double-press Volume Up while app is open to play or pause",
                "App khuli ho tab Volume Up do baar jaldi dabao: gaana chalu ya band"
            ),
            checked = volumeShortcut,
            onCheckedChange = {
                volumeShortcut = it
                Prefs.setVolumeShortcut(ctx, it)
            }
        )

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = n.glassBorderSoft)
        Spacer(Modifier.height(14.dp))

        SettingsSwitchRow(
            title = tr("Data saver", "Data saver"),
            subtitle = tr(
                "Lower audio bitrate & cap video streaming up to 360p",
                "Kam data: gaana aur video chhoti quality me chalenge (video 360p tak)"
            ),
            checked = dataSaver,
            onCheckedChange = {
                dataSaver = it
                DataSaver.set(ctx, it)
            }
        )
    }

    // Sleep Timer Card
    SettingsGroupCard(
        icon = Icons.Rounded.Bedtime,
        title = tr("Sleep Timer", "Sleep timer")
    ) {
        SleepTimerSection()
    }
}

@Composable
private fun UiStyleSetting() {
    val ctx = LocalContext.current
    val isHinglish by UiText.hinglish.collectAsState()

    Text(
        text = tr("App interface text", "App ka text style"),
        style = MaterialTheme.typography.bodyLarge
    )
    Text(
        text = tr(
            "Switch buttons and labels between English and Hinglish instantly",
            "App ke buttons aur text ko English ya Hinglish me turant badlo"
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NeonChip(
            selected = !isHinglish,
            label = "English",
            onClick = { UiText.setHinglish(ctx, false) }
        )
        NeonChip(
            selected = isHinglish,
            label = "Hinglish",
            onClick = { UiText.setHinglish(ctx, true) }
        )
    }
}

@Composable
private fun ContentLanguageSetting() {
    val ctx = LocalContext.current
    val lang by AppLanguage.current.collectAsState()

    Text(
        text = tr("Music & video language", "Gaane aur videos ki bhasha"),
        style = MaterialTheme.typography.bodyLarge
    )
    Text(
        text = tr(
            "Home songs, charts, and artists adapt to this language",
            "Home ke gaane aur artists is bhasha ke hisaab se aate hain"
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Lang.values().forEach { l ->
            NeonChip(
                selected = lang == l,
                label = if (l == Lang.HINDI) "हिन्दी" else "English",
                onClick = { AppLanguage.set(ctx, l) }
            )
        }
    }
}

@Composable
private fun VideoLayoutSetting() {
    val ctx = LocalContext.current
    VideoLayout.init(ctx)
    val big by VideoLayout.bigList.collectAsState()

    Text(
        text = tr(
            "Choose how videos appear in the Video tab",
            "Video tab me videos kaise dikhein"
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NeonChip(
            selected = big,
            label = tr("Large cards", "Bade cards"),
            onClick = { VideoLayout.set(ctx, true) }
        )
        NeonChip(
            selected = !big,
            label = tr("2-Column grid", "Grid (2 column)"),
            onClick = { VideoLayout.set(ctx, false) }
        )
    }
}

@Composable
private fun SleepTimerSection() {
    val end by SleepTimer.endAt.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var picked by remember { mutableIntStateOf(0) }

    LaunchedEffect(end) {
        while (end != 0L) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }

    val effective = if (end == 0L) 0 else picked
    val left = if (end == 0L) 0L else ((end - now) / 60_000L + 1).coerceAtLeast(1L)

    Text(
        text = if (end == 0L) {
            tr("Timer is off", "Band hai")
        } else {
            tr("Music will pause in $left min", "Gaana $left minute me ruk jayega")
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(0, 15, 30, 45, 60).forEach { m ->
            NeonChip(
                selected = effective == m,
                label = if (m == 0) tr("Off", "Off") else "$m min",
                onClick = {
                    picked = m
                    if (m == 0) SleepTimer.cancel() else SleepTimer.start(m)
                }
            )
        }
    }
}
