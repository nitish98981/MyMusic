package com.you.music.ui.theme

import android.app.Activity
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private const val THEME_CACHE = "theme_cache"
private const val SEED_KEY = "seed"
private const val SEED2_KEY = "seed2"

/** Signature Neon Dark Glass token set synced to either album art or active preset */
data class NeonPalette(
    val accentStart: Color = Color(0xFF9D4EDD),
    val accentEnd: Color = Color(0xFFFF2E93),
    val ambientTop: Color = Color(0xFF3E1868),
    val ambientBottom: Color = Color(0xFF420D2D),
    val glassFill: Color = Color(0x16FFFFFF),
    val glassFillStrong: Color = Color(0xCC12121D),
    val glassBorder: Color = Color(0x33FFFFFF),
    val glassBorderSoft: Color = Color(0x14FFFFFF),
    val surfaceDeep: Color = Color(0xFF07070E),
    val isDark: Boolean = true,
    val isAmoled: Boolean = false
)

val LocalNeonColors = compositionLocalOf { NeonPalette() }

val MaterialTheme.neon: NeonPalette
    @Composable get() = LocalNeonColors.current

/** Cached primary album-art color (0 = none) for instant startup tint */
fun cachedSeed(context: Context): Int =
    context.getSharedPreferences(THEME_CACHE, Context.MODE_PRIVATE).getInt(SEED_KEY, 0)

fun cachedSecondarySeed(context: Context): Int =
    context.getSharedPreferences(THEME_CACHE, Context.MODE_PRIVATE).getInt(SEED2_KEY, 0)

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun AppTheme(
    settings: ThemeSettings,
    artworkUrl: String?,
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        else -> true
    }
    val amoled = settings.mode == ThemeMode.AMOLED
    val preset = Presets[settings.preset.coerceIn(0, Presets.lastIndex)]

    var artSeed by remember {
        mutableStateOf(
            if (settings.artColors) cachedSeed(ctx).takeIf { it != 0 } else null
        )
    }
    var artSeed2 by remember {
        mutableStateOf(
            if (settings.artColors) cachedSecondarySeed(ctx).takeIf { it != 0 } else null
        )
    }

    LaunchedEffect(artworkUrl, settings.artColors) {
        if (!settings.artColors) {
            artSeed = null
            artSeed2 = null
        } else {
            if (artSeed == null) {
                cachedSeed(ctx).takeIf { it != 0 }?.let { artSeed = it }
                cachedSecondarySeed(ctx).takeIf { it != 0 }?.let { artSeed2 = it }
            }
            if (artworkUrl != null) {
                extractSeeds(ctx, artworkUrl)?.let { (primary, secondary) ->
                    artSeed = primary
                    artSeed2 = secondary
                    ctx.getSharedPreferences(THEME_CACHE, Context.MODE_PRIVATE)
                        .edit()
                        .putInt(SEED_KEY, primary)
                        .putInt(SEED2_KEY, secondary)
                        .apply()
                }
            }
        }
    }

    val primarySeed = artSeed ?: preset.color
    val secondarySeed = artSeed2 ?: if (artSeed != null) shiftHue(primarySeed, 44f) else preset.secondary

    val scheme = animatedScheme(schemeFromSeed(primarySeed, dark, amoled))
    val neon = animatedNeon(neonFromSeeds(primarySeed, secondarySeed, dark, amoled))

    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalNeonColors provides neon) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            content = content
        )
    }
}

private suspend fun extractSeeds(ctx: Context, url: String): Pair<Int, Int>? =
    withContext(Dispatchers.Default) {
        try {
            val request = ImageRequest.Builder(ctx)
                .data(url)
                .allowHardware(false)
                .size(128)
                .build()
            val result = ctx.imageLoader.execute(request)
            val bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                ?: return@withContext null

            val palette = Palette.from(bitmap).maximumColorCount(16).generate()
            val candidates = listOfNotNull(
                palette.vibrantSwatch?.rgb,
                palette.lightVibrantSwatch?.rgb,
                palette.dominantSwatch?.rgb,
                palette.darkVibrantSwatch?.rgb,
                palette.mutedSwatch?.rgb
            )
            val primary = candidates.firstOrNull { it != 0 } ?: return@withContext null
            val secondary = candidates.firstOrNull { candidate ->
                candidate != 0 && hueDistance(primary, candidate) >= 22f
            } ?: shiftHue(primary, 44f)
            primary to secondary
        } catch (_: Throwable) {
            null
        }
    }

private fun hueDistance(a: Int, b: Int): Float {
    val ha = FloatArray(3).also { ColorUtils.colorToHSL(a, it) }[0]
    val hb = FloatArray(3).also { ColorUtils.colorToHSL(b, it) }[0]
    val diff = abs(ha - hb)
    return minOf(diff, 360f - diff)
}

private fun shiftHue(colorInt: Int, degrees: Float): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(colorInt, hsl)
    hsl[0] = (hsl[0] + degrees) % 360f
    if (hsl[1] > 0.08f) hsl[1] = hsl[1].coerceIn(0.65f, 0.95f)
    hsl[2] = hsl[2].coerceIn(0.50f, 0.65f)
    return ColorUtils.HSLToColor(hsl)
}

private fun neonTone(seed: Int, dark: Boolean, targetLightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    val h = hsl[0]
    val s = if (hsl[1] < 0.09f) 0.04f else hsl[1].coerceIn(0.68f, 0.96f)
    val l = if (dark) targetLightness else (targetLightness - 0.16f).coerceIn(0.36f, 0.54f)
    return Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))
}

private fun neonFromSeeds(primary: Int, secondary: Int, dark: Boolean, amoled: Boolean): NeonPalette {
    val accent1 = neonTone(primary, dark, 0.66f)
    val accent2 = neonTone(secondary, dark, 0.62f)
    val hsl1 = FloatArray(3).also { ColorUtils.colorToHSL(primary, it) }
    val hsl2 = FloatArray(3).also { ColorUtils.colorToHSL(secondary, it) }
    val s1 = if (hsl1[1] < 0.09f) 0.08f else hsl1[1].coerceIn(0.55f, 0.90f)
    val s2 = if (hsl2[1] < 0.09f) 0.08f else hsl2[1].coerceIn(0.55f, 0.90f)

    return if (dark) {
        val deep = if (amoled) Color.Black else Color(0xFF07070E)
        NeonPalette(
            accentStart = accent1,
            accentEnd = accent2,
            ambientTop = Color(ColorUtils.HSLToColor(floatArrayOf(hsl1[0], s1, if (amoled) 0.18f else 0.24f))),
            ambientBottom = Color(ColorUtils.HSLToColor(floatArrayOf(hsl2[0], s2, if (amoled) 0.14f else 0.19f))),
            glassFill = if (amoled) Color(0x16FFFFFF) else Color(0x1AFFFFFF),
            glassFillStrong = if (amoled) Color(0xE00A0A10) else Color(0xDB11111D),
            glassBorder = Color(0x36FFFFFF),
            glassBorderSoft = Color(0x14FFFFFF),
            surfaceDeep = deep,
            isDark = true,
            isAmoled = amoled
        )
    } else {
        NeonPalette(
            accentStart = accent1,
            accentEnd = accent2,
            ambientTop = Color(ColorUtils.HSLToColor(floatArrayOf(hsl1[0], s1 * 0.7f, 0.86f))),
            ambientBottom = Color(ColorUtils.HSLToColor(floatArrayOf(hsl2[0], s2 * 0.7f, 0.88f))),
            glassFill = Color(0xB8FFFFFF),
            glassFillStrong = Color(0xEBFFFFFF),
            glassBorder = Color(0x28000000),
            glassBorderSoft = Color(0x10000000),
            surfaceDeep = Color(0xFFF6F5FC),
            isDark = false,
            isAmoled = false
        )
    }
}

fun schemeFromSeed(seed: Int, dark: Boolean, amoled: Boolean): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    val h = hsl[0]
    val s = if (hsl[1] < 0.09f) 0.04f else hsl[1].coerceIn(0.55f, 0.92f)

    fun c(sat: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(h, sat, l)))

    return if (dark) {
        val bg = if (amoled) Color.Black else Color(0xFF07070E)
        darkColorScheme(
            primary = c(s, 0.68f),
            onPrimary = Color(0xFF0B0614),
            primaryContainer = c(s, 0.24f),
            onPrimaryContainer = c(s, 0.94f),
            secondary = c(s * 0.75f, 0.66f),
            onSecondary = Color(0xFF0B0614),
            secondaryContainer = c(s * 0.55f, 0.20f),
            onSecondaryContainer = c(s * 0.40f, 0.92f),
            background = bg,
            surface = bg,
            onBackground = Color(0xFFF5F5FA),
            onSurface = Color(0xFFF5F5FA),
            surfaceVariant = if (amoled) Color(0xFF14141C) else c(0.18f, 0.13f),
            onSurfaceVariant = Color(0xFFB4B4C7),
            outline = Color(0xFF44445A),
            outlineVariant = Color(0xFF232334),
            surfaceContainer = if (amoled) Color(0xFF0C0C12) else c(0.16f, 0.09f),
            surfaceContainerHigh = if (amoled) Color(0xFF14141D) else c(0.18f, 0.14f)
        )
    } else {
        val bg = Color(0xFFF6F5FC)
        lightColorScheme(
            primary = c(s, 0.44f),
            onPrimary = Color.White,
            primaryContainer = c(s, 0.90f),
            onPrimaryContainer = c(s, 0.14f),
            secondary = c(s * 0.65f, 0.46f),
            onSecondary = Color.White,
            secondaryContainer = c(s * 0.50f, 0.90f),
            onSecondaryContainer = c(s * 0.50f, 0.16f),
            background = bg,
            surface = bg,
            onBackground = Color(0xFF12121C),
            onSurface = Color(0xFF12121C),
            surfaceVariant = c(0.18f, 0.91f),
            onSurfaceVariant = Color(0xFF56566E),
            outline = Color(0xFF9C9CB2),
            outlineVariant = Color(0xFFDCDCE8),
            surfaceContainer = Color(0xFFEEEBF8),
            surfaceContainerHigh = Color(0xFFE7E3F5)
        )
    }
}

@Composable
private fun anim(color: Color): Color =
    animateColorAsState(color, tween(650), label = "themeColor").value

@Composable
private fun animatedScheme(s: ColorScheme): ColorScheme = s.copy(
    primary = anim(s.primary),
    onPrimary = anim(s.onPrimary),
    primaryContainer = anim(s.primaryContainer),
    onPrimaryContainer = anim(s.onPrimaryContainer),
    secondary = anim(s.secondary),
    onSecondary = anim(s.onSecondary),
    secondaryContainer = anim(s.secondaryContainer),
    onSecondaryContainer = anim(s.onSecondaryContainer),
    background = anim(s.background),
    surface = anim(s.surface),
    onBackground = anim(s.onBackground),
    onSurface = anim(s.onSurface),
    surfaceVariant = anim(s.surfaceVariant),
    onSurfaceVariant = anim(s.onSurfaceVariant),
    outline = anim(s.outline),
    outlineVariant = anim(s.outlineVariant),
    surfaceContainer = anim(s.surfaceContainer),
    surfaceContainerHigh = anim(s.surfaceContainerHigh)
)

@Composable
private fun animatedNeon(n: NeonPalette): NeonPalette = n.copy(
    accentStart = anim(n.accentStart),
    accentEnd = anim(n.accentEnd),
    ambientTop = anim(n.ambientTop),
    ambientBottom = anim(n.ambientBottom),
    glassFill = anim(n.glassFill),
    glassFillStrong = anim(n.glassFillStrong),
    glassBorder = anim(n.glassBorder),
    glassBorderSoft = anim(n.glassBorderSoft),
    surfaceDeep = anim(n.surfaceDeep)
)
