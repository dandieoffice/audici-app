package com.metrolist.shared.ui.listentogether

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.listentogether.DuoSessionRecap

internal data class DuoRecapLabels(
    val appName: String,
    val title: String,
    val withPartner: String,
    val dateLabel: String,
    val durationValue: String,
    val durationLabel: String,
    val songsValue: String,
    val songsLabel: String,
    val topArtistLabel: String,
    val topArtistCountLabel: (Int) -> String,
    val moreSongsLabel: (Int) -> String,
    val tagline: String,
)

/**
 * Kartu share Recap Duo: persegi 1080x1080 atau story tegak 1080x1920.
 * Logo ADS Audici di kiri atas, info lengkap sesi, daftar lagu dengan
 * thumbnail (dibatasi ruang kartu, sisanya "+N lagu lainnya").
 */
internal enum class DuoRecapBackground { SOLID, BLUR, GRADIENT }

internal data class DuoRecapCardStyle(
    val background: DuoRecapBackground = DuoRecapBackground.GRADIENT,
    val backgroundColor: Color = Color(0xFF14532D),
    val textColor: Color = Color.White,
    val secondaryColor: Color = Color.White.copy(alpha = 0.8f),
    val textScale: Float = 1f,
    val contentScale: Float = 1f,
)

internal fun renderDuoRecapImage(
    recap: DuoSessionRecap,
    labels: DuoRecapLabels,
    thumbnails: List<ImageBitmap?>,
    logo: Painter,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    story: Boolean,
    style: DuoRecapCardStyle = DuoRecapCardStyle(),
    cover: ImageBitmap? = null,
): ImageBitmap {
    val widthUnits = 360f
    val heightUnits = if (story) 640f else 360f
    val scale = 3f
    val bitmap = ImageBitmap((widthUnits * scale).toInt(), (heightUnits * scale).toInt())
    val density = Density(scale, fontScale = 1f)
    val green = Color(0xFF22C55E)
    val pink = Color(0xFFEC4899)
    val pad = (24f / style.contentScale).coerceIn(14f, 36f)
    val ts = style.textScale.coerceIn(0.6f, 1.6f)
    val contentWidth = widthUnits - pad * 2

    CanvasDrawScope().draw(
        density,
        layoutDirection,
        Canvas(bitmap),
        Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
    ) {
        when (style.background) {
            DuoRecapBackground.SOLID -> drawRect(style.backgroundColor)
            DuoRecapBackground.GRADIENT ->
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B120C), style.backgroundColor, pink.copy(alpha = 0.9f)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
            DuoRecapBackground.BLUR -> {
                drawRect(style.backgroundColor)
                cover?.let {
                    drawImage(
                        it,
                        dstSize =
                            androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()),
                    )
                    drawRect(Color.Black.copy(alpha = 0.55f))
                }
            }
        }

        fun label(
            text: String,
            x: Float,
            y: Float,
            fontSize: Float,
            color: Color,
            maxWidth: Float = contentWidth,
            fontWeight: FontWeight = FontWeight.Medium,
            maxLines: Int = 1,
        ): Float {
            if (text.isBlank()) return 0f
            val layout =
                textMeasurer.measure(
                    text,
                    style = TextStyle(color = color, fontSize = (fontSize * ts).sp, fontWeight = fontWeight),
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = (maxWidth * scale).toInt()),
                    density = density,
                    layoutDirection = layoutDirection,
                )
            drawText(layout, topLeft = Offset(x * scale, y * scale))
            return layout.size.height / scale
        }

        fun textWidth(text: String, fontSize: Float): Float =
            textMeasurer
                .measure(
                    text,
                    style = TextStyle(fontSize = (fontSize * ts).sp, fontWeight = FontWeight.Medium),
                    density = density,
                    layoutDirection = layoutDirection,
                ).size.width / scale

        // Header: logo ADS + Audici kiri, chip Recap Duo kanan.
        val logoSize = 34f
        translate(pad * scale, pad * scale) {
            with(logo) { draw(Size(logoSize * scale, logoSize * scale)) }
        }
        label(labels.appName, pad + logoSize + 8f, pad + 4f, 17f, green)
        val chipTextWidth = textWidth(labels.title, 11f)
        val chipWidth = chipTextWidth + 20f
        val chipX = widthUnits - pad - chipWidth
        drawRoundRect(
            Color.White.copy(alpha = 0.16f),
            topLeft = Offset(chipX * scale, pad * scale),
            size = Size(chipWidth * scale, 24f * scale),
            cornerRadius = CornerRadius(12f * scale),
        )
        label(labels.title, chipX + 10f, pad + 5f, 11f, style.textColor, chipWidth - 16f)

        var y = pad + logoSize + 16f
        y += label(labels.withPartner, pad, y, if (story) 30f else 24f, style.textColor, maxLines = 2) + 4f
        y += label(labels.dateLabel, pad, y, 12f, style.secondaryColor) + 14f

        // Statistik: total durasi + total lagu.
        val statGap = 10f
        val statWidth = (contentWidth - statGap) / 2f
        val statHeight = 62f
        listOf(
            labels.durationValue to labels.durationLabel,
            labels.songsValue to labels.songsLabel,
        ).forEachIndexed { index, (value, statLabel) ->
            val x = pad + index * (statWidth + statGap)
            drawRoundRect(
                Color.White.copy(alpha = 0.14f),
                topLeft = Offset(x * scale, y * scale),
                size = Size(statWidth * scale, statHeight * scale),
                cornerRadius = CornerRadius(16f * scale),
            )
            label(value, x + 14f, y + 8f, 22f, style.textColor, statWidth - 24f)
            label(statLabel, x + 14f, y + 38f, 11f, style.secondaryColor, statWidth - 24f)
        }
        y += statHeight + 12f

        // Lima artis teratas, tiap artis jumlah lagunya di sesi.
        if (recap.topArtists.isNotEmpty()) {
            val rowH = 17f
            val boxHeight = 24f + recap.topArtists.size * rowH + 6f
            drawRoundRect(
                Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(pad * scale, y * scale),
                size = Size(contentWidth * scale, boxHeight * scale),
                cornerRadius = CornerRadius(16f * scale),
            )
            label(labels.topArtistLabel, pad + 14f, y + 6f, 11f, green)
            recap.topArtists.forEachIndexed { index, (artist, count) ->
                val rowY = y + 24f + index * rowH
                label("${index + 1}. $artist", pad + 14f, rowY, 12f, style.textColor, contentWidth - 110f)
                val countText = labels.topArtistCountLabel(count)
                val countWidth = textWidth(countText, 11f)
                label(
                    countText,
                    widthUnits - pad - 14f - countWidth,
                    rowY + 1f,
                    11f,
                    style.secondaryColor,
                    countWidth + 4f,
                )
            }
            y += boxHeight + 14f
        }

        // Daftar lagu dengan thumbnail, muat sebanyak ruang kartu.
        val footerHeight = 30f
        val rowHeight = if (story) 46f else 40f
        val available = heightUnits - pad - footerHeight - y
        val maxRows = (available / rowHeight).toInt().coerceAtLeast(0)
        val shown = recap.tracks.take(maxRows)
        shown.forEachIndexed { index, track ->
            val rowY = y + index * rowHeight
            label((index + 1).toString(), pad, rowY + 8f, 12f, green, 20f)
            val thumbSize = rowHeight - 8f
            val thumbX = pad + 22f
            val thumb = thumbnails.getOrNull(index)
            if (thumb != null) {
                val clip =
                    Path().apply {
                        addRoundRect(
                            RoundRect(
                                thumbX * scale,
                                rowY * scale,
                                (thumbX + thumbSize) * scale,
                                (rowY + thumbSize) * scale,
                                CornerRadius(8f * scale),
                            ),
                        )
                    }
                clipPath(clip) {
                    drawImage(
                        thumb,
                        dstOffset = androidx.compose.ui.unit.IntOffset((thumbX * scale).toInt(), (rowY * scale).toInt()),
                        dstSize = androidx.compose.ui.unit.IntSize((thumbSize * scale).toInt(), (thumbSize * scale).toInt()),
                    )
                }
            } else {
                drawRoundRect(
                    Color.White.copy(alpha = 0.14f),
                    topLeft = Offset(thumbX * scale, rowY * scale),
                    size = Size(thumbSize * scale, thumbSize * scale),
                    cornerRadius = CornerRadius(8f * scale),
                )
            }
            val textX = thumbX + thumbSize + 10f
            val textWidth = widthUnits - pad - textX
            label(track.title, textX, rowY + 2f, 13f, style.textColor, textWidth)
            label(track.artist, textX, rowY + 19f, 11f, style.secondaryColor, textWidth)
        }
        val remaining = recap.tracks.size - shown.size
        if (remaining > 0) {
            label(
                labels.moreSongsLabel(remaining),
                pad + 22f,
                y + shown.size * rowHeight + 2f,
                11f,
                style.secondaryColor,
            )
        }

        // Footer: tagline.
        label(
            labels.tagline,
            pad,
            heightUnits - pad - 16f,
            11f,
            style.secondaryColor,
        )
    }
    return bitmap
}
