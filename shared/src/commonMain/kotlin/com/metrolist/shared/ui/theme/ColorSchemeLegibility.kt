package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

// Allow rounding and contrast-level variation around WCAG text and control thresholds.
private const val MIN_TEXT_CONTRAST = 4.5
private const val MIN_CONTROL_CONTRAST = 2.5

fun ColorScheme.isLegible(isDark: Boolean): Boolean {
    val roles =
        listOf(
            primary,
            onPrimary,
            primaryContainer,
            onPrimaryContainer,
            secondaryContainer,
            onSecondaryContainer,
            background,
            onBackground,
            surface,
            onSurface,
            onSurfaceVariant,
            surfaceContainerHighest,
        )
    if (roles.any { !it.isOpaqueAndFinite() }) return false
    return (surface.luminance() < onSurface.luminance()) == isDark &&
        contrastRatio(onSurface, surface) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onBackground, background) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSurface, surfaceContainerHighest) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onPrimary, primary) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onPrimaryContainer, primaryContainer) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSecondaryContainer, secondaryContainer) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSurfaceVariant, surface) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSurfaceVariant, surfaceContainer) >= MIN_TEXT_CONTRAST &&
        contrastRatio(onSurfaceVariant, surfaceContainerHighest) >= MIN_TEXT_CONTRAST &&
        contrastRatio(primary, surface) >= MIN_CONTROL_CONTRAST
}

inline fun ColorScheme.orIfIllegible(
    isDark: Boolean,
    fallback: () -> ColorScheme,
): ColorScheme = if (isLegible(isDark)) this else fallback()

internal fun contrastRatio(
    first: Color,
    second: Color,
): Double {
    val a = first.luminance().toDouble()
    val b = second.luminance().toDouble()
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}

internal fun Color.isOpaqueAndFinite(): Boolean = alpha >= 1f && red.isFinite() && green.isFinite() && blue.isFinite()

/** Subjudul Pengaturan/Tentang wajib terbaca di semua tema, termasuk pink pucat. */
fun ColorScheme.ensureReadableSubtitles(): ColorScheme {
    val backgrounds = listOf(surface, background, surfaceContainer, surfaceContainerHighest)
    var candidate = onSurfaceVariant
    var step = 0
    while (backgrounds.any { contrastRatio(candidate, it) < MIN_TEXT_CONTRAST } && step < 20) {
        candidate = lerp(candidate, onSurface, 0.18f)
        step++
    }
    return if (candidate == onSurfaceVariant) this else copy(onSurfaceVariant = candidate)
}
