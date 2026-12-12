/*
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("FunctionName")

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.material3.dynamicColorScheme
import com.materialkolor.score.Score
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.ThemePaletteStyle
import com.metrolist.shared.ui.haptics.MetrolistHapticsProvider
import com.metrolist.shared.ui.settings.IosAppearanceProvider
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.artworkColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Audici identity seed: fresh green on near-black (see audiciDark below).
val DefaultThemeColor = Color(0xFF22C55E)

val LocalPlayerDarkThemeColorScheme = staticCompositionLocalOf<ColorScheme?> { null }

/**
 * Aksen warna lagu yang sedang diputar, diambil dari sampul album.
 * Hijau Audici tetap warna merek aplikasi; aksen ini hanya untuk permukaan
 * pemutar (mini player, tombol play, bar karaoke, lirik aktif) dan kembali
 * ke hijau Audici bila sampul tidak punya warna dominan yang aman.
 */
data class SongAccent(
    val accent: Color,
    val onAccent: Color,
)

val AudiciSongAccent = SongAccent(accent = DefaultThemeColor, onAccent = Color.Black)

val LocalSongAccent = compositionLocalOf { AudiciSongAccent }

/**
 * Normalisasi warna sampul jadi aksen yang terbaca di atas hitam pekat:
 * rona dipertahankan, kejenuhan dijaga cukup hidup, terang dikunci di zona
 * aman. Sampul nyaris abu, terlalu gelap, atau gagal dimuat memakai hijau
 * Audici.
 */
fun normalizeSongAccent(seed: Color?): SongAccent {
    if (seed == null || seed == ArtworkFallbackSeedColor) return AudiciSongAccent
    val hct = Hct.fromInt(seed.toArgb())
    if (hct.chroma < 14.0) return AudiciSongAccent
    val accent =
        Color(
            Hct
                .from(hct.hue, hct.chroma.coerceIn(38.0, 74.0), 64.0)
                .toInt(),
        )
    return SongAccent(accent = accent, onAccent = Color.Black)
}

/** Aksen lagu yang berganti halus saat lagu berganti, hormati kurangi animasi. */
@Composable
fun rememberSongAccent(seed: Color?): SongAccent {
    val target = remember(seed) { normalizeSongAccent(seed) }
    val reducedMotion = rememberReducedMotion()
    val accent by animateColorAsState(
        targetValue = target.accent,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 700),
        label = "songAccent",
    )
    return SongAccent(accent = accent, onAccent = target.onAccent)
}

// Official material-color-utilities Score fallback (Google Blue), used when the artwork has no usable colour.
val ArtworkFallbackSeedColor = Color(0xFF4285F4)

fun parseThemeSeedColor(value: Long): Color {
    if (value == 0L) return DefaultThemeColor
    val ulong = value.toULong()
    return try {
        val color =
            if (value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() || ulong <= 0xFFFFFFFFUL) {
                Color(color = 0xFF000000L or (value and 0xFFFFFFL))
            } else {
                val c = Color(value = ulong)
                if (c.red.isNaN() || c.green.isNaN() || c.blue.isNaN()) {
                    Color(color = 0xFF000000L or (value and 0xFFFFFFL))
                } else {
                    c
                }
            }
        if (color.red.isNaN() || color.green.isNaN() || color.blue.isNaN()) {
            DefaultThemeColor
        } else {
            color
        }
    } catch (_: Exception) {
        DefaultThemeColor
    }
}

fun resolveThemeSeedColor(
    materialYouEnabled: Boolean,
    songArtworkColorsEnabled: Boolean,
    selectedThemeColor: Long,
    artworkSeedColor: Color?,
): Color =
    when {
        // Warna sampul lagu diatur sakelar tema dinamis sendiri, bukan
        // Material You: Material You hanya sumber warna sistem saat tidak
        // ada lagu/sampul. Sebelumnya cabang !materialYouEnabled menelan
        // seed sampul, jadi Beranda tetap hitam-hijau walau aksen pemutar
        // (LocalSongAccent) sudah mengikuti sampul.
        songArtworkColorsEnabled &&
            artworkSeedColor != null &&
            artworkSeedColor != ArtworkFallbackSeedColor -> artworkSeedColor

        !materialYouEnabled -> parseThemeSeedColor(selectedThemeColor)
        else -> DefaultThemeColor
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    seedColor: Color = DefaultThemeColor,
    darkTheme: Boolean = false,
    pureBlack: Boolean = false,
    seedFromArtwork: Boolean = false,
    colorScheme: ColorScheme? = null,
    playerDarkColorScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    val baseColorScheme = colorScheme ?: rememberDynamicColorScheme(seedColor, darkTheme, seedFromArtwork)
    val generatedPlayerDarkColorScheme = playerDarkColorScheme ?: rememberDynamicColorScheme(seedColor, true, seedFromArtwork)
    val artworkSeed = seedColor.takeIf { seedFromArtwork }
    val darkPlayerColorScheme =
        remember(generatedPlayerDarkColorScheme, pureBlack, artworkSeed) {
            (if (pureBlack) generatedPlayerDarkColorScheme.pureBlack(artworkSeed) else generatedPlayerDarkColorScheme.audiciDark(artworkSeed)).ensureReadableSubtitles()
        }

    val colorScheme =
        remember(baseColorScheme, pureBlack, darkTheme, artworkSeed) {
            when {
                darkTheme && pureBlack -> baseColorScheme.pureBlack(artworkSeed)
                darkTheme -> baseColorScheme.audiciDark(artworkSeed)
                else -> baseColorScheme
            }.ensureReadableSubtitles()
        }

    val motionScheme = remember { MotionScheme.expressive() }
    val animatedColorScheme = animateColorScheme(colorScheme, motionScheme)

    val songAccent = rememberSongAccent(artworkSeed)
    CompositionLocalProvider(
        LocalPlayerDarkThemeColorScheme provides darkPlayerColorScheme,
        LocalSongAccent provides songAccent,
    ) {
        IosAppearanceProvider {
            MaterialExpressiveTheme(
                colorScheme = animatedColorScheme,
                typography = MetrolistTypography(),
                shapes = MetrolistShapes,
                motionScheme = motionScheme,
                content = { MetrolistHapticsProvider(content) },
            )
        }
    }
}

@Composable
fun rememberDynamicColorScheme(
    seedColor: Color,
    isDark: Boolean,
    seedFromArtwork: Boolean = false,
): ColorScheme {
    val paletteStyle = Settings.shared.themePaletteStyle
    return remember(seedColor, isDark, paletteStyle, seedFromArtwork) {
        themeColorScheme(seedColor, isDark, paletteStyle, seedFromArtwork = seedFromArtwork)
    }
}

fun themeColorScheme(
    seedColor: Color,
    isDark: Boolean,
    paletteStyle: ThemePaletteStyle,
    contrastLevel: Double = 0.0,
    seedFromArtwork: Boolean = false,
): ColorScheme {
    val seed = if (seedColor.isOpaqueAndFinite()) seedColor else seedColor.copy(alpha = 1f).takeIf { it.isOpaqueAndFinite() }
    val contrast = contrastLevel.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0
    val style = resolvePaletteStyle(paletteStyle, seed ?: DefaultThemeColor, seedFromArtwork)
    val scheme = generatedColorScheme(seed ?: DefaultThemeColor, isDark, style, contrast)
    if (seed == DefaultThemeColor || scheme.isLegible(isDark)) return scheme
    Logger.w("Theme", "Generated $paletteStyle palette is illegible; using the default seed")
    return generatedColorScheme(DefaultThemeColor, isDark, style, contrast)
}

fun resolvePaletteStyle(
    paletteStyle: ThemePaletteStyle,
    seedColor: Color,
    seedFromArtwork: Boolean,
): PaletteStyle =
    when (paletteStyle) {
        ThemePaletteStyle.TONAL_SPOT -> {
            PaletteStyle.TonalSpot
        }

        ThemePaletteStyle.VIBRANT -> {
            PaletteStyle.Vibrant
        }

        ThemePaletteStyle.EXPRESSIVE -> {
            PaletteStyle.Expressive
        }

        ThemePaletteStyle.RAINBOW -> {
            PaletteStyle.Rainbow
        }

        ThemePaletteStyle.FRUIT_SALAD -> {
            PaletteStyle.FruitSalad
        }

        ThemePaletteStyle.MONOCHROME -> {
            PaletteStyle.Monochrome
        }

        ThemePaletteStyle.NEUTRAL -> {
            PaletteStyle.Neutral
        }

        ThemePaletteStyle.CONTENT -> {
            PaletteStyle.Content
        }

        ThemePaletteStyle.DYNAMIC -> {
            if (seedFromArtwork) dynamicArtworkPaletteStyle(seedColor) else PaletteStyle.TonalSpot
        }
    }

private fun dynamicArtworkPaletteStyle(seedColor: Color): PaletteStyle {
    if (seedColor == ArtworkFallbackSeedColor) return PaletteStyle.Monochrome
    val chroma = Hct.fromInt(seedColor.toArgb()).chroma
    return when {
        chroma < 24.0 -> PaletteStyle.Neutral
        chroma < 48.0 -> PaletteStyle.TonalSpot
        else -> PaletteStyle.Vibrant
    }
}

fun shouldUseSystemDynamicColors(
    paletteStyle: ThemePaletteStyle,
    seedColor: Color,
): Boolean = resolvePaletteStyle(paletteStyle, seedColor, seedFromArtwork = false) == PaletteStyle.TonalSpot

private fun generatedColorScheme(
    seedColor: Color,
    isDark: Boolean,
    style: PaletteStyle,
    contrastLevel: Double,
): ColorScheme =
    dynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = style,
        contrastLevel = contrastLevel,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
    )

/**
 * Rona sampul untuk latar gelap, memakai normalisasi yang sama dengan
 * aksen lagu supaya latar dan aksen satu rona. Sampul nyaris abu atau
 * fallback tidak memberi rona: latar tetap hitam Audici.
 */
private fun artworkTintColor(seed: Color?): Color? {
    if (seed == null || seed == ArtworkFallbackSeedColor) return null
    if (Hct.fromInt(seed.toArgb()).chroma < 14.0) return null
    return normalizeSongAccent(seed).accent
}

fun ColorScheme.pureBlack(artworkSeed: Color? = null): ColorScheme {
    // Hitam pekat tetap dominan dan semua kontainer tetap hitam murni,
    // tapi permukaan utama membawa rona sampul tipis supaya Beranda tidak
    // datar hitam saat lagu diputar. Tanpa sampul hasilnya hitam persis.
    val tint = artworkTintColor(artworkSeed)
    return copy(
        surface = tint?.let { lerp(Color.Black, it, 0.16f) } ?: Color.Black,
        background = tint?.let { lerp(Color.Black, it, 0.13f) } ?: Color.Black,
        surfaceDim = tint?.let { lerp(Color.Black, it, 0.10f) } ?: Color.Black,
        surfaceBright = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerHigh = Color.Black,
        surfaceContainerHighest = Color.Black,
        surfaceVariant = Color.Black,
    )
}

// Audici dark identity: near-black base, but background and surface carry
// the hue of the playing song's artwork so Beranda and the other main
// pages follow the song like the player does. The mix is taken from the
// normalized accent (tone 64), not from surfaceContainer: that neutral
// container is so dark and desaturated that the old 0.38 mix toward it
// landed within a few RGB steps of black and the hue was invisible.
// At 0.26-0.30 the surface stays black-dominant (tone roughly 15-20)
// while the hue reads clearly, and onSurface/onSurfaceVariant keep
// contrast well above 7:1. animateColorScheme interpolates every one
// of these roles, so the tint cross-fades when the song changes.
fun ColorScheme.audiciDark(artworkSeed: Color? = null): ColorScheme {
    val tint = artworkTintColor(artworkSeed)
    return if (tint == null) {
        copy(
            background = lerp(Color(0xFF050505), surfaceContainer, 0.38f),
            surface = lerp(Color(0xFF0A0A0A), surfaceContainer, 0.48f),
            surfaceDim = lerp(Color(0xFF050505), surfaceDim, 0.35f),
            surfaceContainerLowest = lerp(Color(0xFF050505), surfaceContainerLowest, 0.4f),
        )
    } else {
        copy(
            background = lerp(Color(0xFF050505), tint, 0.26f),
            surface = lerp(Color(0xFF070707), tint, 0.30f),
            surfaceDim = lerp(Color(0xFF050505), tint, 0.20f),
            surfaceBright = lerp(surfaceBright, tint, 0.15f),
            surfaceContainerLowest = lerp(Color(0xFF050505), tint, 0.16f),
            surfaceContainerLow = lerp(surfaceContainerLow, tint, 0.18f),
            surfaceContainer = lerp(surfaceContainer, tint, 0.20f),
            surfaceContainerHigh = lerp(surfaceContainerHigh, tint, 0.18f),
            surfaceContainerHighest = lerp(surfaceContainerHighest, tint, 0.16f),
            surfaceVariant = lerp(surfaceVariant, tint, 0.18f),
        )
    }
}

expect class ThemeColorExtractor() {
    fun extractSeedColor(image: Any): Color

    fun isArtworkBright(image: Any): Boolean
}

fun Color.toHsv(): FloatArray {
    val r = red
    val g = green
    val b = blue
    val max = maxOf(r, maxOf(g, b))
    val min = minOf(r, minOf(g, b))
    val d = max - min
    val h =
        when (max) {
            min -> 0f
            r -> (g - b) / d + (if (g < b) 6 else 0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        }
    val s = if (max == 0f) 0f else d / max

    val normalizedH = (h * 60f + 360f) % 360f
    return floatArrayOf(normalizedH, s, max)
}

fun selectArtworkSeedColor(
    width: Int,
    height: Int,
    pixelAt: (x: Int, y: Int) -> Int,
): Color {
    if (width <= 0 || height <= 0) return DefaultThemeColor
    val sampleWidth = minOf(width, 128)
    val sampleHeight = minOf(height, 128)
    val pixels =
        IntArray(sampleWidth * sampleHeight) { index ->
            pixelAt((index % sampleWidth) * width / sampleWidth, (index / sampleWidth) * height / sampleHeight)
        }.filter { it ushr 24 >= 128 }
    if (pixels.isEmpty()) return ArtworkFallbackSeedColor
    // The sample is bounded; keep its exact colors so sparse accents are not merged into neutrals.
    val colors = pixels.groupingBy { it or 0xFF000000.toInt() }.eachCount()
    return Color(Score.score(colors, fallbackColorArgb = ArtworkFallbackSeedColor.toArgb()).first())
}

internal fun isArtworkBright(argbPixels: List<Int>): Boolean {
    if (argbPixels.isEmpty()) return false
    val opaque = argbPixels.filter { it ushr 24 and 0xFF >= 128 }
    if (opaque.isEmpty()) return false
    return opaque
        .map { pixel ->
            val red = pixel ushr 16 and 0xFF
            val green = pixel ushr 8 and 0xFF
            val blue = pixel and 0xFF
            (red * 299 + green * 587 + blue * 114) / 1_000
        }.average() >= 160.0
}

fun getGradientColors(accentColor: Color): List<Color> {
    val hsv = accentColor.toHsv()
    val c1 = Color.hsv(hsv[0], hsv[1].coerceAtLeast(0.7f), 0.4f)
    val c2 = Color.hsv((hsv[0] + 30f) % 360f, hsv[1].coerceIn(0.4f, 0.6f), 0.2f)
    val c3 = Color.hsv((hsv[0] - 30f + 360f) % 360f, hsv[1].coerceIn(0.3f, 0.5f), 0.1f)
    return listOf(c1, c2, c3, Color.Black)
}

@Composable
fun rememberArtworkSeedColor(url: String?): Color? {
    val context = LocalPlatformContext.current
    var color by remember(url) { mutableStateOf<Color?>(null) }
    LaunchedEffect(url) {
        color =
            url?.let {
                runCatching {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .artworkColors(it)
                            .build()
                    val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
                    val bitmap = (result?.image as? BitmapImage)?.bitmap
                    withContext(Dispatchers.Default) { bitmap?.let(ThemeColorExtractor()::extractSeedColor) }
                }.getOrNull()
            }
    }
    return color
}
