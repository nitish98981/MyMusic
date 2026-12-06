package com.you.music.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.session.MediaController
import coil.compose.AsyncImage
import com.you.music.data.Privacy
import com.you.music.data.PrivateEntry
import com.you.music.data.Song
import com.you.music.data.UiText
import com.you.music.data.tr
import com.you.music.ui.theme.neon
import kotlinx.coroutines.delay

@Composable
fun PrivacyScreen(
    controller: MediaController?,
    onClose: () -> Unit,
    onBrowser: () -> Unit,
    onPlay: (Song, Boolean) -> Unit
) {
    val ctx = LocalContext.current
    Privacy.init(ctx)
    val method by Privacy.method.collectAsState()
    val active by Privacy.active.collectAsState()
    val log by Privacy.log.collectAsState()
    var unlocked by remember { mutableStateOf(false) }

    // Re-lock automatically when app goes to background or screen turns off
    DisposableEffect(ctx) {
        val owner = ctx.findLifecycleOwner()
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_STOP) unlocked = false
        }
        owner?.lifecycle?.addObserver(obs)
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }

    NeonBackdrop(intensity = 1.1f) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(onClick = onClose, size = 40.dp) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tr("Privacy Vault", "Privacy mode"),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                if (active) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(neonGradientBrush())
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "ON",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = neonOnAccent()
                        )
                    }
                }
            }

            when {
                method == "none" -> SetupPart(onDone = {
                    unlocked = true
                    Privacy.enter()
                })
                !unlocked -> UnlockPart(
                    method = method,
                    controller = controller,
                    onUnlocked = {
                        unlocked = true
                        Privacy.enter()
                    }
                )
                else -> HomePart(
                    active = active,
                    log = log,
                    controller = controller,
                    onBrowser = onBrowser,
                    onPlay = onPlay
                )
            }
        }
    }
}

@Composable
private fun SetupPart(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    val km = remember { ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    val secure = km.isDeviceSecure
    var creating by remember { mutableStateOf(false) }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            Privacy.setDevice()
            onDone()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(n.accentStart.copy(alpha = 0.28f), n.accentEnd.copy(alpha = 0.22f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Security,
                contentDescription = null,
                tint = n.accentEnd,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(corner = 22.dp, accentBorder = true)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                tr("Set up vault lock", "Privacy mode ka lock chuno"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                tr(
                    "This lock will be required every time you open Privacy Vault.",
                    "Har baar privacy mode kholne par yahi lock poocha jayega."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!creating) {
                @Suppress("DEPRECATION")
                NeonGradientButton(
                    text = tr("Use phone screen lock", "Phone ka lock screen use karo"),
                    icon = Icons.Rounded.Lock,
                    enabled = secure,
                    onClick = {
                        val i = km.createConfirmDeviceCredentialIntent(
                            "Privacy Vault",
                            UiText.pick("Confirm your device lock", "Phone ka lock confirm karo")
                        )
                        if (i != null) launcher.launch(i)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (!secure) {
                    Text(
                        tr(
                            "No screen lock (PIN / pattern / password) is set on this device.",
                            "Phone me lock screen (PIN / pattern / password) nahi hai, isliye ye option band hai."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                NeonChip(
                    selected = false,
                    label = tr("Create custom app password", "Apna naya password banao"),
                    onClick = { creating = true },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = p1,
                    onValueChange = { p1 = it },
                    label = { Text(tr("New password (4+ chars)", "Naya password (kam se kam 4 akshar)")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p2,
                    onValueChange = { p2 = it },
                    label = { Text(tr("Confirm password", "Dobara likho")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                if (err.isNotEmpty()) {
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                NeonGradientButton(
                    text = tr("Set password", "Password set karo"),
                    onClick = {
                        if (p1.length < 4) {
                            err = UiText.pick("At least 4 characters required", "Kam se kam 4 akshar chahiye")
                        } else if (p1 != p2) {
                            err = UiText.pick("Passwords do not match", "Dono password alag hain")
                        } else {
                            Privacy.setPassword(p1)
                            onDone()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = {
                    creating = false
                    p1 = ""
                    p2 = ""
                    err = ""
                }) { Text(tr("Back", "Wapas")) }
            }
        }
    }
}

@Composable
private fun UnlockPart(
    method: String,
    controller: MediaController?,
    onUnlocked: () -> Unit
) {
    val ctx = LocalContext.current
    val n = MaterialTheme.neon
    val km = remember { ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    var pw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var fails by remember { mutableIntStateOf(0) }
    var lockedUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmReset by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { r ->
        if (r.resultCode == Activity.RESULT_OK) onUnlocked()
    }

    val launchDevice: () -> Unit = {
        @Suppress("DEPRECATION")
        val i = km.createConfirmDeviceCredentialIntent(
            "Privacy Vault",
            UiText.pick("Authenticate to unlock Privacy Vault", "Privacy mode kholne ke liye confirm karo")
        )
        if (i != null) launcher.launch(i)
        else error = UiText.pick(
            "Device screen lock unavailable. Reset below.",
            "Phone me lock screen nahi mila. Neeche Reset karo."
        )
    }

    LaunchedEffect(method) {
        if (method == "device") launchDevice()
    }

    LaunchedEffect(lockedUntil) {
        while (System.currentTimeMillis() < lockedUntil) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
    }

    val waitSec = ((lockedUntil - now) / 1000).coerceAtLeast(0)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(neonGradientBrush()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = neonOnAccent(),
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(corner = 22.dp, accentBorder = true)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                tr("Vault is locked", "Privacy mode locked hai"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            if (method == "device") {
                NeonGradientButton(
                    text = tr("Unlock with phone lock", "Phone ke lock se kholo"),
                    icon = Icons.Rounded.LockOpen,
                    onClick = launchDevice,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = { Text(tr("Password", "Password")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                NeonGradientButton(
                    text = if (waitSec > 0) tr("Wait ${waitSec}s", "Ruko: $waitSec second")
                    else tr("Unlock", "Kholo"),
                    enabled = pw.isNotEmpty() && waitSec == 0L,
                    onClick = {
                        if (Privacy.check(pw)) {
                            fails = 0
                            error = ""
                            onUnlocked()
                        } else {
                            fails++
                            pw = ""
                            error = UiText.pick("Wrong password", "Galat password")
                            if (fails >= 5) {
                                lockedUntil = System.currentTimeMillis() + 30_000L
                                fails = 0
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (error.isNotEmpty()) {
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            TextButton(onClick = { confirmReset = true }) {
                Text(
                    tr("Forgot password? Reset vault", "Password bhool gaye? Reset"),
                    color = n.accentEnd
                )
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(tr("Reset Privacy Vault?", "Reset karein?")) },
            text = {
                Text(
                    tr(
                        "This removes the vault lock and permanently deletes private history.",
                        "Lock hat jayega aur private history delete ho jayegi. Ye wapas nahi aayegi."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    controller?.let {
                        it.stop()
                        it.clearMediaItems()
                    }
                    Privacy.resetAll()
                    confirmReset = false
                }) { Text(tr("Reset", "Reset")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(tr("Cancel", "Cancel")) }
            }
        )
    }
}

@Composable
private fun HomePart(
    active: Boolean,
    log: List<PrivateEntry>,
    controller: MediaController?,
    onBrowser: () -> Unit,
    onPlay: (Song, Boolean) -> Unit
) {
    val n = MaterialTheme.neon
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(corner = 22.dp, accentBorder = active)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (active) tr("Privacy Vault is ACTIVE", "Privacy mode ON")
                    else tr("Privacy Vault is OFF", "Privacy mode OFF"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (active) n.accentEnd else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tr(
                        "When ON, playback won't appear in Recent or affect recommendations. Notifications show \"Privacy mode\", while real history stays hidden here.",
                        "ON me jo dekhoge ya sunoge wo Recent me nahi aayega aur recommendation par asar nahi dalega. Notification me naam \"Privacy mode\" dikhega, asli naam yahin niche milega."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = tr(
                        "Location is blocked in private browser. Downloads are disabled while Privacy Vault is ON.",
                        "Browser me phone ki location block rehti hai. Privacy mode me download abhi band hai."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (active) {
                    NeonGradientButton(
                        text = tr("Turn OFF Privacy Vault", "Privacy mode band karo"),
                        icon = Icons.Rounded.LockOpen,
                        onClick = {
                            controller?.let {
                                it.stop()
                                it.clearMediaItems()
                            }
                            Privacy.exit()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    NeonGradientButton(
                        text = tr("Turn ON Privacy Vault", "Privacy mode chalu karo"),
                        icon = Icons.Rounded.Lock,
                        onClick = { Privacy.enter() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                NeonChip(
                    selected = false,
                    label = tr("DuckDuckGo private browser", "DuckDuckGo private search"),
                    icon = Icons.Rounded.Public,
                    onClick = onBrowser,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${tr("Private history", "Private history")} (${log.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (log.isNotEmpty()) {
                    TextButton(onClick = { Privacy.clearLog() }) {
                        Text(tr("Clear all", "Sab saaf karo"), color = n.accentEnd)
                    }
                }
            }
        }

        items(log) { e ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(corner = 16.dp)
                    .clickable { onPlay(e.song, e.video) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = e.song.thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(110.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp)
                ) {
                    Text(
                        e.song.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        e.song.artist + if (e.video) "  •  Video" else "  •  Audio",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
