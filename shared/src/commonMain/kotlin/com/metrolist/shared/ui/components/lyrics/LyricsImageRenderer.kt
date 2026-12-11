/*
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import com.metrolist.shared.ui.theme.getGradientColors

internal enum class LyricsImageBackground { SOLID, BLUR, GRADIENT }

internal data class LyricsImageStyle(
    val background: LyricsImageBackground = LyricsImageBackground.SOLID,
    val backgroundColor: Color = Color(0xFF242424),
    val textColor: Color = Color.White,
    val secondaryColor: Color = Color.White.copy(alpha = 0.7f),
    val alignment: TextAlign = TextAlign.Left,
    val textScale: Float = 1f,
    val contentScale: Float = 1f,
)

private fun DrawScope.drawCover(
    image: ImageBitmap,
    topLeft: Offset,
    side: Float,
) {
    val crop = minOf(image.width, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - crop) / 2, (image.height - crop) / 2),
        srcSize = IntSize(crop, crop),
        dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()),
        filterQuality = FilterQuality.High,
    )
}

internal fun prepareLyricsArtwork(image: ImageBitmap): Pair<List<Color>, ImageBitmap> {
    val sample = ImageBitmap(64, 64)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(64f, 64f)) {
        drawRect(Color.Black)
        drawCover(image, Offset.Zero, 64f)
    }
    val pixels = IntArray(64 * 64)
    sample.readPixels(pixels)
    val palette = lyricsArtworkPalette(pixels)
    val blurred = blurLyricsArtwork(pixels, 64, 64, 6)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(64f, 64f)) {
        blurred.forEachIndexed { index, pixel ->
            drawRect(Color(pixel), Offset((index % 64).toFloat(), (index / 64).toFloat()), Size(1f, 1f))
        }
    }
    return palette to sample
}

internal fun renderLyricsImage(
    lyrics: String,
    title: String,
    artist: String,
    appName: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    logo: Painter,
    layoutDirection: LayoutDirection,
    sizePx: Int = 2160,
    shareUrl: String? = null,
    tagline: String = "",
    songCard: Boolean = false,
    nowPlayingLabel: String = "",
): ImageBitmap {
    // Kartu selalu persegi. Persegi bisa dibagikan ke story, tidak ada
    // format story terpisah.
    val bitmap = ImageBitmap(sizePx, sizePx)
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val layout = lyricsImageLayout(style.contentScale)
    val contentScale = layout.contentScale
    val padding = layout.padding * scale
    val width = layout.lyricsWidth * scale
    val lyricsTop = layout.lyricsTop * scale
    val lyricsHeight = layout.lyricsHeight * scale
    val textStyle =
        TextStyle(
            color = style.textColor,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Left,
        )

    fun lyricsText(size: Float) =
        buildAnnotatedString {
            lyrics.lines().forEachIndexed { index, line ->
                if (index > 0) {
                    withStyle(ParagraphStyle(lineHeight = (size * 0.5f).sp)) {
                        withStyle(SpanStyle(fontSize = (size * 0.5f).sp)) { append('\u200B') }
                    }
                }
                withStyle(ParagraphStyle(lineHeight = (size * 1.2f).sp)) { append(line) }
            }
        }

    fun measureLyrics(size: Float) =
        textMeasurer.measure(
            lyricsText(size),
            style = textStyle.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp),
            constraints = Constraints(minWidth = width.toInt(), maxWidth = width.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    val fit =
        fitLyricsImageText(lyricsHeight, style.textScale, maxFontSize = 34f) {
            measureLyrics(it).size.height.toFloat()
        }
    val lyricsLayout = measureLyrics(fit.fontSize)
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        val path =
            Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(20 * scale)))
            }
        clipPath(path) {
            drawRect(style.backgroundColor)
            when (style.background) {
                LyricsImageBackground.SOLID -> {}

                LyricsImageBackground.BLUR -> {
                    blurredArtwork?.let {
                        drawCover(it, Offset.Zero, maxOf(size.width, size.height))
                        drawRect(Color.Black.copy(alpha = 0.45f))
                    }
                }

                LyricsImageBackground.GRADIENT -> {
                    val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                    drawRect(Brush.linearGradient(colors))
                }
            }

            fun label(
                text: String,
                x: Float,
                y: Float,
                fontSize: Float,
                color: Color,
                maxWidth: Float,
                shrinkToFit: Boolean = false,
                maxLines: Int = 1,
                fontWeight: FontWeight = FontWeight.Medium,
                letterSpacing: Float = 0f,
                centerAlign: Boolean = false,
            ) {
                fun measure(fontSize: Float) =
                    textMeasurer.measure(
                        text,
                        style =
                            TextStyle(
                                color = color,
                                fontSize = fontSize.sp,
                                fontWeight = fontWeight,
                                letterSpacing = letterSpacing.em,
                                textAlign = TextAlign.Start,
                            ),
                        maxLines = maxLines,
                        overflow = TextOverflow.Ellipsis,
                        constraints =
                            Constraints(
                                minWidth = 0,
                                maxWidth = (maxWidth * scale).toInt(),
                            ),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                var resolvedFontSize = fontSize
                var textLayout = measure(resolvedFontSize)
                while (shrinkToFit && (textLayout.didOverflowWidth || (textLayout.lineCount > 0 && textLayout.isLineEllipsized(0))) &&
                    resolvedFontSize > 4f
                ) {
                    resolvedFontSize = (resolvedFontSize - 0.25f).coerceAtLeast(4f)
                    textLayout = measure(resolvedFontSize)
                }
                val drawX =
                    if (centerAlign) {
                        x + (maxWidth - textLayout.size.width / scale) / 2f
                    } else {
                        x
                    }
                drawText(textLayout, topLeft = Offset(drawX * scale, y * scale))
            }

            if (songCard) {
                // Kartu Sedang Diputar seimbang: sampul besar di tengah,
                // garis hijau, label, judul, dan artis di tengah bawahnya,
                // tidak dempet kiri dan kanan tidak kosong lebar. Logo
                // statis pojok kiri bawah digambar di footer di bawah.
                // Skala konten dan ukuran teks edit kartu berlaku juga di
                // kartu lagu, dibatasi biar tidak nabrak logo statis bawah.
                val top = 14f
                val side = (196f * contentScale).coerceIn(150f, 196f)
                val left = (340f - side) / 2f
                val textX = 32f
                val textWidth = 340f - 2f * textX
                val songTextScale = style.textScale.coerceIn(0.7f, 1.25f)
                artwork?.let {
                    val clip =
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left * scale,
                                    top * scale,
                                    (left + side) * scale,
                                    (top + side) * scale,
                                    CornerRadius(24f * scale),
                                ),
                            )
                        }
                    clipPath(clip) { drawCover(it, Offset(left * scale, top * scale), side * scale) }
                }
                drawRoundRect(
                    Color(0xFF1DB954),
                    topLeft = Offset((340f - 28f) / 2f * scale, (top + side + 9f) * scale),
                    size = Size(28f * scale, 3f * scale),
                    cornerRadius = CornerRadius(2f * scale),
                )
                if (nowPlayingLabel.isNotBlank()) {
                    label(
                        nowPlayingLabel.uppercase(),
                        textX,
                        top + side + 16f,
                        10f * songTextScale,
                        style.secondaryColor,
                        textWidth,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.12f,
                        centerAlign = true,
                    )
                }
                label(
                    title,
                    textX,
                    top + side + 30f,
                    21f * songTextScale,
                    style.textColor,
                    textWidth,
                    shrinkToFit = true,
                    fontWeight = FontWeight.Bold,
                    centerAlign = true,
                )
                label(
                    artist,
                    textX,
                    top + side + 54f,
                    15f * songTextScale,
                    style.secondaryColor,
                    textWidth,
                    centerAlign = true,
                )
            } else {
                artwork?.let {
                    val topLeft = Offset(layout.artworkX * scale, layout.artworkTop * scale)
                    val clip =
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    topLeft.x,
                                    topLeft.y,
                                    topLeft.x + layout.artworkSize * scale,
                                    topLeft.y + layout.artworkSize * scale,
                                    CornerRadius(14f * scale),
                                ),
                            )
                        }
                    clipPath(clip) { drawCover(it, topLeft, layout.artworkSize * scale) }
                }
                val headerX =
                    if (artwork == null) {
                        layout.padding
                    } else {
                        layout.padding + layout.artworkSize + 14f * contentScale
                    }
                val headerWidth = 340f - layout.padding - headerX
                label(title, headerX, layout.titleTop, 18f * contentScale, style.textColor, headerWidth)
                label(artist, headerX, layout.artistTop, 14f * contentScale, style.secondaryColor, headerWidth)
                val textX =
                    padding +
                        when (style.alignment) {
                            TextAlign.Left -> 0f
                            TextAlign.Right -> width * (1f - fit.drawScale)
                            else -> width * (1f - fit.drawScale) / 2f
                        }
                clipRect(padding, lyricsTop, padding + width, lyricsTop + lyricsHeight) {
                    translate(textX, lyricsTop) {
                        scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) }
                    }
                }
            }

            // Logo statis pojok kiri bawah kartu: posisi tetap untuk kartu
            // lagu dan lirik, tidak ikut bergeser isi kartu, sejajar
            // vertikal dengan blok Audici + tagline, tidak mentok tepi.
            val badgeSide = 34f * scale
            val badgeLeft = 28f * scale
            val badgeTop = layout.footerTop * scale
            val badgeClip =
                Path().apply {
                    addRoundRect(
                        RoundRect(badgeLeft, badgeTop, badgeLeft + badgeSide, badgeTop + badgeSide, CornerRadius(10f * scale)),
                    )
                }
            clipPath(badgeClip) {
                translate(badgeLeft, badgeTop) {
                    with(logo) { draw(Size(badgeSide, badgeSide)) }
                }
            }
            label(appName, 70f, layout.footerTop + 3f, 14f, style.textColor, layout.lyricsWidth - 42f, fontWeight = FontWeight.Bold)
            if (tagline.isNotBlank()) {
                label(
                    tagline,
                    70f,
                    layout.footerTop + 20f,
                    9f,
                    style.secondaryColor,
                    layout.lyricsWidth - 42f,
                    shrinkToFit = true,
                )
            }
        }
    }
    return bitmap
}
