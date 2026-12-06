package com.you.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.you.music.data.Accounts
import com.you.music.data.Prefs
import com.you.music.data.tr
import com.you.music.ui.theme.Presets
import com.you.music.ui.theme.ThemeManager
import com.you.music.ui.theme.ThemeMode
import com.you.music.ui.theme.ThemeSettings
import com.you.music.ui.theme.neon
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: ThemeSettings,
    manager: ThemeManager,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    var sponsorBlock by remember { mutableStateOf(Prefs.sponsorBlock(ctx)) }

    NeonBackdrop(intensity = 1.0f) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(onClick = onClose, size = 40.dp) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tr("Settings", "Settings"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Card 1: Appearance & Neon Theme
            SettingsGroupCard(
                icon = Icons.Rounded.ColorLens,
                title = tr("Appearance & Theme", "Theme & Colors")
            ) {
                // Live Neon Theme Preview Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    n.accentStart.copy(alpha = 0.28f),
                                    n.accentEnd.copy(alpha = 0.24f)
                                )
                            )
                        )
                        .border(1.dp, neonGradientBrush(), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EqualizerBars(isPlaying = true)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = tr("Neon Dark Glass", "Neon Dark Glass"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${settings.mode.label} • ${Presets[settings.preset.coerceIn(0, Presets.lastIndex)].name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(neonGradientBrush())
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = tr("Theme mode", "Theme mode"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.values().forEach { m ->
                        NeonChip(
                            selected = settings.mode == m,
                            label = m.label,
                            onClick = { scope.launch { manager.setMode(m) } }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = n.glassBorderSoft)
                Spacer(Modifier.height(12.dp))

                SettingsSwitchRow(
                    title = tr("Dynamic album art colors", "Album art colors"),
                    subtitle = tr(
                        "Adapt app glow & accents to the playing track's artwork",
                        "Gaane ke cover se app ke glow aur colors badlein"
                    ),
                    checked = settings.artColors,
                    onCheckedChange = { scope.launch { manager.setArtColors(it) } }
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = tr("Neon accent preset", "Accent preset"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = tr(
                        "Used when album art colors are off or nothing is playing",
                        "Album art colors band ho, ya koi gaana na chal raha ho tab use hota hai"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Presets.forEachIndexed { index, preset ->
                        val selected = settings.preset == index
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(preset.color), Color(preset.secondary))
                                        )
                                    )
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else n.glassBorderSoft,
                                        shape = CircleShape
                                    )
                                    .clickable { scope.launch { manager.setPreset(index) } },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Text(
                                text = preset.name.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) n.accentEnd else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                    }
                }
            }

            // Card 2 & 3: Languages (English/Hinglish + Content), Layout, Playback, Sleep Timer
            ExtraSettings()

            // Card 4: SponsorBlock
            SettingsGroupCard(
                icon = Icons.Rounded.Block,
                title = "SponsorBlock"
            ) {
                SettingsSwitchRow(
                    title = tr("Auto-skip non-music segments", "SponsorBlock chalu rakho"),
                    subtitle = tr(
                        "Automatically skip sponsors, intros, outros, and off-topic parts",
                        "Sponsor, intro/outro aur music se alag hisse apne aap skip karo"
                    ),
                    checked = sponsorBlock,
                    onCheckedChange = {
                        sponsorBlock = it
                        Prefs.setSponsorBlock(ctx, it)
                    }
                )
            }

            // Card 5: Local Account
            AccountSection()

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun SettingsGroupCard(
    icon: ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val n = MaterialTheme.neon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(corner = 22.dp, strong = false)
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                n.accentStart.copy(alpha = 0.28f),
                                n.accentEnd.copy(alpha = 0.22f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = n.accentEnd,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        content()
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val n = MaterialTheme.neon
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = n.accentStart,
                uncheckedTrackColor = n.glassFill
            )
        )
    }
}

@Composable
private fun AccountSection() {
    val n = MaterialTheme.neon
    val user by Accounts.current.collectAsState()
    var dialog by remember { mutableStateOf<String?>(null) }

    SettingsGroupCard(
        icon = Icons.Rounded.Person,
        title = tr("Local Account", "Local Account")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(neonGradientBrush()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (user ?: "G").take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = neonOnAccent()
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (user == null) tr("Guest mode", "Guest") else "@$user",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = n.accentEnd
                )
                Text(
                    text = tr("Stored locally on your phone only", "Sirf is phone me save hota hai"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (user == null) {
                NeonGradientButton(
                    text = tr("Login", "Login"),
                    onClick = { dialog = "login" }
                )
                NeonChip(
                    selected = false,
                    label = tr("Create account", "Naya account"),
                    onClick = { dialog = "register" }
                )
            } else {
                NeonChip(
                    selected = false,
                    label = tr("Logout", "Logout"),
                    onClick = { Accounts.logout() }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = tr(
                "Each account keeps separate likes, playlists, recent history, and offline downloads. Passwords cannot be recovered if forgotten.",
                "Har account ke liked, playlists, recent aur offline list alag hote hain. Password bhool gaye to recover nahi hota."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val d = dialog
    if (d != null) {
        AuthDialog(
            register = d == "register",
            onDismiss = { dialog = null },
            onDone = { dialog = null }
        )
    }
}

@Composable
private fun AuthDialog(register: Boolean, onDismiss: () -> Unit, onDone: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var password2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (register) tr("Create account", "Naya account banao")
                else tr("Login", "Login")
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    singleLine = true,
                    label = { Text(tr("Username", "Username")) }
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    label = { Text(tr("Password", "Password")) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (register) {
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = password2,
                        onValueChange = { password2 = it },
                        singleLine = true,
                        label = { Text(tr("Confirm password", "Password dobara")) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                }
                val e = error
                if (e != null) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        e,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (register && password != password2) {
                    error = "Passwords do not match"
                } else {
                    val result = if (register) {
                        Accounts.register(username, password)
                    } else {
                        Accounts.login(username, password)
                    }
                    if (result == null) onDone() else error = result
                }
            }) {
                Text(if (register) tr("Create", "Banao") else tr("Login", "Login"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Cancel")) } }
    )
}
