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
    story: Boolean = false,
    storyBackgroundColor: Color = style.backgroundColor,
    storyCardColor: Color = style.backgroundColor,
    storyTextColor: Color = style.textColor,
    storySecondaryColor: Color = style.secondaryColor,
    shareUrl: String? = null,
    tagline: String = "",
    songCard: Boolean = false,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, if (story) sizePx * 16 / 9 else sizePx)
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val layout = lyricsImageLayout(style.contentScale, story)
    val contentScale = layout.contentScale
    val padding = layout.padding * scale
    val width = layout.lyricsWidth * scale
    val lyricsTop = layout.lyricsTop * scale
    val lyricsHeight = layout.lyricsHeight * scale
    val backgroundColor = if (story) storyBackgroundColor else style.backgroundColor
    val cardColor = if (story) storyCardColor else style.backgroundColor
    val textColor = if (story) storyTextColor else style.textColor
    val secondaryColor = if (story) storySecondaryColor else style.secondaryColor
    val lyricsInsetX = if (story) 18f * contentScale * scale else 0f
    val lyricsInsetY = if (story) 12f * contentScale * scale else 0f
    val textWidth = width - 2 * lyricsInsetX
    val textHeight = lyricsHeight - 2 * lyricsInsetY
    val textLeft = padding + lyricsInsetX
    val textStyle =
        TextStyle(
            color = textColor,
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
            constraints = Constraints(minWidth = textWidth.toInt(), maxWidth = textWidth.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    val fit =
        fitLyricsImageText(textHeight, style.textScale, maxFontSize = if (story) 30f else 34f) {
            measureLyrics(it).size.height.toFloat()
        }
    val lyricsLayout = measureLyrics(fit.fontSize)
    val renderedLyricsHeight = lyricsLayout.size.height * fit.drawScale
    val footerTop =
        if (story) {
            minOf(layout.footerTop, layout.lyricsTop + 12f * contentScale + renderedLyricsHeight / scale + 18f * contentScale)
        } else {
            layout.footerTop
        }
    val cardBottom = if (story) footerTop + layout.footerHeight else 0f
    val cardHeight = if (story) cardBottom - layout.cardTop else 0f
    val verticalOffset =
        if (story) {
            maxOf(0f, ((layout.canvasHeight - cardHeight) / 2f) - layout.cardTop)
        } else {
            0f
        }
    val verticalOffsetPx = verticalOffset * scale
    val textTop =
        lyricsTop + lyricsInsetY + verticalOffsetPx +
            0f
    val textClipHeight = if (story) renderedLyricsHeight else textHeight
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        val path =
            Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(if (story) 0f else 20 * scale)))
            }
        clipPath(path) {
            drawRect(backgroundColor)
            run {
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
            }
            if (story) {
                val cardTop = (layout.cardTop + verticalOffset) * scale
                val cardHeightPx = cardHeight * scale
                drawRoundRect(
                    cardColor,
                    topLeft = Offset(padding, cardTop),
                    size = Size(width, cardHeightPx),
                    cornerRadius = CornerRadius(28f * scale),
                )
            }
            if (!songCard) artwork?.let {
                val topLeft = Offset(layout.artworkX * scale, (layout.artworkTop + verticalOffset) * scale)
                val artworkSide = layout.artworkSize * scale
                if (story) {
                    val artworkClip =
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    topLeft.x,
                                    topLeft.y,
                                    topLeft.x + artworkSide,
                                    topLeft.y + artworkSide,
                                    CornerRadius(18 * scale),
                                ),
                            )
                        }
                    clipPath(artworkClip) { drawCover(it, topLeft, artworkSide) }
                } else {
                    drawCover(it, topLeft, artworkSide)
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
            ) {
                fun measure(fontSize: Float) =
                    textMeasurer.measure(
                        text,
                        style =
                            TextStyle(
                                color = color,
                                fontSize = fontSize.sp,
                                fontWeight = FontWeight.Medium,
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
                drawText(textLayout, topLeft = Offset(x * scale, y * scale))
            }
            val headerX =
                if (story && artwork != null) {
                    layout.artworkX + layout.artworkSize + 14f * contentScale
                } else if (story) {
                    layout.padding + 18f * contentScale
                } else if (artwork == null) {
                    layout.padding
                } else {
                    layout.padding + layout.artworkSize + 14f * contentScale
                }
            val headerWidth =
                if (story && artwork != null) {
                    layout.lyricsWidth - (headerX - layout.padding) - 18f * contentScale
                } else if (story) {
                    layout.lyricsWidth - 36f * contentScale
                } else {
                    340f - layout.padding - headerX
                }
            if (!songCard) label(
                title,
                headerX,
                layout.titleTop + verticalOffset,
                (if (story) 20f else 18f) * contentScale,
                textColor,
                headerWidth,
            )
            if (!songCard) label(
                artist,
                headerX,
                layout.artistTop + verticalOffset,
                (if (story) 16f else 14f) * contentScale,
                secondaryColor,
                headerWidth,
            )
            val textX =
                textLeft +
                    when (style.alignment) {
                        TextAlign.Left -> 0f
                        TextAlign.Right -> textWidth * (1f - fit.drawScale)
                        else -> textWidth * (1f - fit.drawScale) / 2f
                    }
            if (songCard) {
                artwork?.let {
                    val side = minOf(textWidth, textHeight * 0.78f)
                    val left = textLeft
                    val top = lyricsTop + lyricsInsetY + verticalOffsetPx - 34f * scale
                    val clip =
                        Path().apply {
                            addRoundRect(RoundRect(left, top, left + side, top + side, CornerRadius(24f * scale)))
                        }
                    clipPath(clip) { drawCover(it, Offset(left, top), side) }
                    drawRoundRect(Color(0xFF1DB954), topLeft = Offset(left, top + side + 12f * scale), size = Size(28f * scale, 3f * scale), cornerRadius = CornerRadius(2f * scale))
                    label("SEDANG DIPUTAR", layout.padding + if (story) 18f * contentScale else 0f, (top + side) / scale + 20f, 10f * contentScale, secondaryColor, layout.lyricsWidth)
                    label(title, layout.padding + if (story) 18f * contentScale else 0f, (top + side) / scale + 36f, 20f * contentScale, textColor, layout.lyricsWidth - if (story) 36f * contentScale else 0f, shrinkToFit = true, maxLines = 2)
                    label(artist, layout.padding + if (story) 18f * contentScale else 0f, (top + side) / scale + 62f, 15f * contentScale, secondaryColor, layout.lyricsWidth - if (story) 36f * contentScale else 0f)
                }
            } else {
                clipRect(textLeft, textTop, textLeft + textWidth, textTop + textClipHeight) {
                    translate(textX, textTop) {
                        scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) }
                    }
                }
            }
            // Logo dan blok teks Audici + tagline satu garis rata kiri dengan
            // thumbnail dan lirik, dan sejajar vertikal di tengah: tinggi logo
            // 34, blok teks dua baris dipusatkan pada tinggi yang sama.
            val footerScale = scale * contentScale
            val badgeSide = 34f * footerScale
            val badgeLeft = padding + (if (story) 18f else 0f) * footerScale
            val badgeTop = (footerTop + verticalOffset) * scale
            val badgeClip =
                Path().apply {
                    addRoundRect(
                        RoundRect(badgeLeft, badgeTop, badgeLeft + badgeSide, badgeTop + badgeSide, CornerRadius(10f * footerScale)),
                    )
                }
            clipPath(badgeClip) {
                translate(badgeLeft, badgeTop) {
                    with(logo) { draw(Size(badgeSide, badgeSide)) }
                }
            }
            val footerTextX = layout.padding + (if (story) 62f else 42f) * contentScale
            val footerTextWidth = layout.lyricsWidth - (if (story) 80f else 54f) * contentScale
            label(
                appName,
                footerTextX,
                footerTop + verticalOffset + (if (story) 5f else 3f) * contentScale,
                (if (story) 12f else 14f) * contentScale,
                textColor,
                footerTextWidth,
            )
            if (tagline.isNotBlank()) {
                label(
                    tagline,
                    footerTextX,
                    footerTop + verticalOffset + (if (story) 20f else 20f) * contentScale,
                    (if (story) 8f else 9f) * contentScale,
                    secondaryColor,
                    footerTextWidth,
                    shrinkToFit = true,
                )
            }
        }
    }
    return bitmap
}
