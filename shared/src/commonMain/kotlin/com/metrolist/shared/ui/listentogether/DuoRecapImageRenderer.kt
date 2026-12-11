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
import androidx.compose.ui.text.font.FontFamily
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
    fontFamily: FontFamily? = null,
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
                    style = TextStyle(color = color, fontSize = (fontSize * ts).sp, fontWeight = fontWeight, fontFamily = fontFamily),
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
                    style = TextStyle(fontSize = (fontSize * ts).sp, fontWeight = FontWeight.Medium, fontFamily = fontFamily),
                    density = density,
                    layoutDirection = layoutDirection,
                ).size.width / scale

        // Header: logo ADS + Audici kiri, chip Recap Duo kanan.
        val logoSize = 30f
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

        var y = pad + logoSize + 13f
        y += label(labels.withPartner, pad, y, if (story) 30f else 22f, style.textColor, maxLines = 2) + 3f
        y += label(labels.dateLabel, pad, y, 12f, style.secondaryColor) + 11f

        // Statistik: total durasi + total lagu.
        val statGap = 10f
        val statWidth = (contentWidth - statGap) / 2f
        val statHeight = 54f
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
            label(value, x + 14f, y + 6f, 20f, style.textColor, statWidth - 24f)
            label(statLabel, x + 14f, y + 32f, 11f, style.secondaryColor, statWidth - 24f)
        }
        y += statHeight + 11f

        // Panel bawah bersih: persegi dua kolom (artis | lagu), story
        // bertumpuk dengan daftar lagu lebih panjang. Footer tagline
        // selalu punya ruang sendiri, tidak nempel panel mana pun.
        val footerY = heightUnits - pad - 15f
        fun panel(x: Float, panelY: Float, panelW: Float, panelH: Float) {
            drawRoundRect(
                Color.Black.copy(alpha = 0.28f),
                topLeft = Offset(x * scale, panelY * scale),
                size = Size(panelW * scale, panelH * scale),
                cornerRadius = CornerRadius(16f * scale),
            )
        }
        fun artistRows(x: Float, panelY: Float, panelW: Float) {
            label(labels.topArtistLabel, x + 12f, panelY + 7f, 11f, green, panelW - 24f)
            recap.topArtists.take(5).forEachIndexed { index, (artist, count) ->
                val rowY = panelY + 25f + index * 16f
                label("${index + 1}. $artist", x + 12f, rowY, 11.5f, style.textColor, panelW - 58f)
                val countText = count.toString()
                val countWidth = textWidth(countText, 11f)
                label(countText, x + panelW - 12f - countWidth, rowY, 11f, style.secondaryColor, countWidth + 4f)
            }
        }
        fun trackRows(x: Float, panelY: Float, panelW: Float, maxRows: Int, withThumbs: Boolean) {
            val rowHeight = if (withThumbs) 42f else 19f
            val hasMore = recap.tracks.size > maxRows
            val shownCount = if (hasMore) (maxRows - 1).coerceAtLeast(0) else recap.tracks.size
            recap.tracks.take(shownCount).forEachIndexed { index, track ->
                val rowY = panelY + 8f + index * rowHeight
                if (withThumbs) {
                    val thumbSize = rowHeight - 8f
                    val thumb = thumbnails.getOrNull(index)
                    if (thumb != null) {
                        val clip =
                            Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        (x + 12f) * scale,
                                        rowY * scale,
                                        (x + 12f + thumbSize) * scale,
                                        (rowY + thumbSize) * scale,
                                        CornerRadius(8f * scale),
                                    ),
                                )
                            }
                        clipPath(clip) {
                            drawImage(
                                thumb,
                                dstOffset =
                                    androidx.compose.ui.unit.IntOffset(
                                        ((x + 12f) * scale).toInt(),
                                        (rowY * scale).toInt(),
                                    ),
                                dstSize =
                                    androidx.compose.ui.unit.IntSize(
                                        (thumbSize * scale).toInt(),
                                        (thumbSize * scale).toInt(),
                                    ),
                            )
                        }
                    } else {
                        drawRoundRect(
                            Color.White.copy(alpha = 0.14f),
                            topLeft = Offset((x + 12f) * scale, rowY * scale),
                            size = Size(thumbSize * scale, thumbSize * scale),
                            cornerRadius = CornerRadius(8f * scale),
                        )
                    }
                    val textX = x + 12f + thumbSize + 9f
                    label(track.title, textX, rowY + 1f, 12.5f, style.textColor, x + panelW - 10f - textX)
                    label(track.artist, textX, rowY + 17f, 10.5f, style.secondaryColor, x + panelW - 10f - textX)
                } else {
                    label(
                        "${index + 1}. ${track.title}",
                        x + 12f,
                        rowY,
                        11.5f,
                        style.textColor,
                        panelW - 24f,
                    )
                }
            }
            if (hasMore) {
                label(
                    labels.moreSongsLabel(recap.tracks.size - shownCount),
                    x + 12f,
                    panelY + 8f + shownCount * rowHeight + if (withThumbs) 6f else 0f,
                    10.5f,
                    style.secondaryColor,
                    panelW - 24f,
                )
            }
        }

        if (story) {
            if (recap.topArtists.isNotEmpty()) {
                val panelH = 25f + recap.topArtists.take(5).size * 16f + 8f
                panel(pad, y, contentWidth, panelH)
                artistRows(pad, y, contentWidth)
                y += panelH + 12f
            }
            val panelH = (footerY - 14f - y).coerceAtLeast(60f)
            panel(pad, y, contentWidth, panelH)
            val maxRows = ((panelH - 16f) / 42f).toInt().coerceAtLeast(1)
            trackRows(pad, y, contentWidth, maxRows, withThumbs = true)
        } else {
            val gap = 10f
            val colW = (contentWidth - gap) / 2f
            val panelH = (footerY - 14f - y).coerceAtLeast(80f)
            if (recap.topArtists.isNotEmpty()) {
                panel(pad, y, colW, panelH)
                artistRows(pad, y, colW)
                panel(pad + colW + gap, y, colW, panelH)
                val maxRows = ((panelH - 16f) / 19f).toInt().coerceAtLeast(1)
                trackRows(pad + colW + gap, y, colW, maxRows, withThumbs = false)
            } else {
                panel(pad, y, contentWidth, panelH)
                val maxRows = ((panelH - 16f) / 42f).toInt().coerceAtLeast(1)
                trackRows(pad, y, contentWidth, maxRows, withThumbs = true)
            }
        }

        // Footer: tagline, jarak bersih dari panel di atasnya.
        label(labels.tagline, pad, footerY, 11f, style.secondaryColor)
    }
    return bitmap
}
