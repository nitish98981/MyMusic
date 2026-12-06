package com.you.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.you.music.R
import com.you.music.data.AppLanguage
import com.you.music.data.Lang
import com.you.music.ui.theme.neon

/** First-launch language picker; renders the main app immediately once chosen */
@Composable
fun LanguageGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    remember {
        AppLanguage.ensureInit(ctx)
        true
    }
    val lang by AppLanguage.current.collectAsState()

    if (lang == null) {
        LanguagePickerScreen(onPick = { AppLanguage.set(ctx, it) })
    } else {
        content()
    }
}

@Composable
private fun LanguagePickerScreen(onPick: (Lang) -> Unit) {
    val n = MaterialTheme.neon

    NeonBackdrop(intensity = 1.45f) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Glowing Logo Showcase
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = (size.minDimension / 2f).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                n.accentStart.copy(alpha = 0.50f),
                                n.accentEnd.copy(alpha = 0.25f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = r
                        ),
                        radius = r
                    )
                }
                Image(
                    painter = painterResource(R.drawable.ic_launcher_art),
                    contentDescription = "MyMusic Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(2.dp, neonGradientBrush(), RoundedCornerShape(28.dp))
                )
            }

            Spacer(Modifier.height(10.dp))
            NeonBrandTitle(fontSize = 34.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Ad-free music & videos • Pure vibe",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(36.dp))
            Text(
                text = "Choose your music language",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "अपनी भाषा चुनें",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            LanguageOptionCard(
                badge = "अ",
                title = "हिन्दी  •  Hindi",
                subtitle = "Bollywood, Punjabi, 90s & Indian hits",
                onClick = { onPick(Lang.HINDI) }
            )
            Spacer(Modifier.height(14.dp))
            LanguageOptionCard(
                badge = "Aa",
                title = "English",
                subtitle = "Global Pop, Hip-Hop, Rock & Lo-fi",
                onClick = { onPick(Lang.ENGLISH) }
            )

            Spacer(Modifier.height(28.dp))
            Text(
                text = "You can switch this anytime in Settings\nइसे बाद में Settings में बदल सकते हैं",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LanguageOptionCard(
    badge: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(corner = 20.dp, strong = false, accentBorder = true)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(neonGradientBrush()),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = neonOnAccent()
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.neon.accentEnd
        )
    }
}
