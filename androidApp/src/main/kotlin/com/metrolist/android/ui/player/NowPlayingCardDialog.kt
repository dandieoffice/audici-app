/*
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.player

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.android.utils.saveImage
import com.metrolist.android.utils.shareImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.audici_tagline
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.now_playing_card
import com.metrolist.shared.generated.resources.now_playing_card_failed
import com.metrolist.shared.generated.resources.now_playing_card_save_failed
import com.metrolist.shared.generated.resources.now_playing_card_saved
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.Dialog
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.max
import kotlin.math.min

/**
 * Kartu status lagi dengerin: gambar sampul, judul, artis, logo ADS, Audici,
 * dan tagline, dengan warna mengikuti sampul. Polanya mengikuti kartu bagikan
 * lirik (LyricsShareDialog): pratinjau dirender dari bitmap yang sama dengan
 * yang dibagikan/disimpan.
 */
@Composable
fun NowPlayingCardDialog(
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val platformContext = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val logo = painterResource(Res.drawable.logo)
    val appName = stringResource(Res.string.app_name)
    val tagline = stringResource(Res.string.audici_tagline)
    val nowPlayingLabel = stringResource(Res.string.now_playing)
    val cardTitle = stringResource(Res.string.now_playing_card)
    val savedMessage = stringResource(Res.string.now_playing_card_saved)
    val saveFailedMessage = stringResource(Res.string.now_playing_card_save_failed)
    val direction = LocalLayoutDirection.current

    var artwork by remember(songId) { mutableStateOf<ImageBitmap?>(null) }
    var loadingArtwork by remember(songId) { mutableStateOf(artworkUrl != null) }
    var preview by remember(songId) { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(artworkUrl) {
        try {
            if (artworkUrl != null) {
                val result =
                    SingletonImageLoader.get(platformContext).execute(
                        ImageRequest
                            .Builder(platformContext)
                            .data(artworkUrl)
                            .size(1024)
                            .build(),
                    )
                artwork = result.image?.toImageBitmap()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            artwork = null
        } finally {
            loadingArtwork = false
        }
    }

    LaunchedEffect(artwork, loadingArtwork, title, artist) {
        if (loadingArtwork) return@LaunchedEffect
        try {
            preview =
                withContext(Dispatchers.Default) {
                    renderNowPlayingCard(
                        title = title,
                        artist = artist,
                        appName = appName,
                        tagline = tagline,
                        nowPlayingLabel = nowPlayingLabel,
                        artwork = artwork,
                        logo = logo,
                        textMeasurer = measurer,
                        layoutDirection = direction,
                        widthPx = 540,
                    )
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    suspend fun renderFull(): ImageBitmap =
        withContext(Dispatchers.Default) {
            renderNowPlayingCard(
                title = title,
                artist = artist,
                appName = appName,
                tagline = tagline,
                nowPlayingLabel = nowPlayingLabel,
                artwork = artwork,
                logo = logo,
                textMeasurer = measurer,
                layoutDirection = direction,
                widthPx = 1080,
            )
        }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
    ) {
        Surface(
            modifier =
                Modifier
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .heightIn(max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(cardTitle, style = MaterialTheme.typography.headlineSmall)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(4f / 5f),
                        contentAlignment = Alignment.Center,
                    ) {
                        preview?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxWidth()) }
                        if (preview == null && !failed) ContainedLoadingIndicator()
                    }
                }
                if (failed) {
                    Text(stringResource(Res.string.now_playing_card_failed), color = MaterialTheme.colorScheme.error)
                }
                if (busy) LoadingIndicator(Modifier.size(24.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        enabled = !busy,
                        onClick = onDismiss,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.cancel)) }
                    Button(
                        enabled = preview != null && !busy,
                        onClick = {
                            busy = true
                            failed = false
                            scope.launch {
                                try {
                                    val saved = saveImage(context, renderFull(), "audici-$songId.png")
                                    Toast
                                        .makeText(
                                            context,
                                            if (saved) savedMessage else saveFailedMessage,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    if (saved) onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    Toast.makeText(context, saveFailedMessage, Toast.LENGTH_SHORT).show()
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.save)) }
                    Button(
                        enabled = preview != null && !busy,
                        onClick = {
                            busy = true
                            failed = false
                            scope.launch {
                                try {
                                    if (shareImage(context, renderFull(), cardTitle)) onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    failed = true
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.share)) }
                }
            }
        }
    }
}

private fun renderNowPlayingCard(
    title: String,
    artist: String,
    appName: String,
    tagline: String,
    nowPlayingLabel: String,
    artwork: ImageBitmap?,
    logo: Painter,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    widthPx: Int,
): ImageBitmap {
    val heightPx = widthPx * 5 / 4
    val bitmap = ImageBitmap(widthPx, heightPx)
    val scale = widthPx / 1080f
    val density = Density(scale, fontScale = 1f)
    val accent = artwork?.let(::dominantArtworkColor) ?: DefaultThemeColor
    // Warna mengikuti sampul, tapi tetap hitam pekat khas Audici di bawah.
    val backgroundTop = lerp(accent, Color(0xFF050505), 0.55f)
    val backgroundBottom = Color(0xFF050505)
    val textColor = Color.White
    val secondaryColor = Color.White.copy(alpha = 0.72f)

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(widthPx.toFloat(), heightPx.toFloat())) {
        drawRect(Brush.verticalGradient(listOf(backgroundTop, backgroundBottom)))

        fun label(
            text: String,
            x: Float,
            y: Float,
            fontSize: Float,
            color: Color,
            maxWidth: Float,
            fontWeight: FontWeight = FontWeight.Bold,
            maxLines: Int = 1,
            letterSpacing: Float = 0f,
        ): Float {
            val layout =
                textMeasurer.measure(
                    text,
                    style =
                        TextStyle(
                            color = color,
                            fontSize = fontSize.sp,
                            fontWeight = fontWeight,
                            letterSpacing = letterSpacing.sp,
                            lineHeight = (fontSize * 1.18f).sp,
                        ),
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(minWidth = 0, maxWidth = (maxWidth * scale).toInt()),
                    density = density,
                    layoutDirection = layoutDirection,
                )
            drawText(layout, topLeft = Offset(x * scale, y * scale))
            return layout.size.height / scale
        }

        val padding = 96f
        val contentWidth = 1080f - padding * 2
        val artworkSide = 760f
        val artworkLeft = (1080f - artworkSide) / 2f
        val artworkTop = 88f
        val artworkPath =
            Path().apply {
                addRoundRect(
                    RoundRect(
                        artworkLeft * scale,
                        artworkTop * scale,
                        (artworkLeft + artworkSide) * scale,
                        (artworkTop + artworkSide) * scale,
                        CornerRadius(48f * scale),
                    ),
                )
            }
        clipPath(artworkPath) {
            if (artwork != null) {
                drawCover(artwork, Offset(artworkLeft * scale, artworkTop * scale), artworkSide * scale)
            } else {
                drawRect(
                    lerp(accent, Color.Black, 0.35f),
                    Offset(artworkLeft * scale, artworkTop * scale),
                    Size(artworkSide * scale, artworkSide * scale),
                )
                translate((artworkLeft + artworkSide / 4f) * scale, (artworkTop + artworkSide / 4f) * scale) {
                    with(logo) { draw(Size(artworkSide / 2f * scale, artworkSide / 2f * scale)) }
                }
            }
        }

        var y = artworkTop + artworkSide + 56f
        // Garis aksen hijau Audici di atas label.
        drawRoundRect(
            DefaultThemeColor,
            topLeft = Offset(padding * scale, y * scale),
            size = Size(72f * scale, 10f * scale),
            cornerRadius = CornerRadius(5f * scale),
        )
        y += 30f
        y += label(nowPlayingLabel.uppercase(), padding, y, 32f, accent, contentWidth, letterSpacing = 4f) + 14f
        y += label(title, padding, y, 66f, textColor, contentWidth, maxLines = 2) + 10f
        label(artist, padding, y, 42f, secondaryColor, contentWidth, fontWeight = FontWeight.Medium)

        val footerTop = 1350f - 96f - 76f
        translate(padding * scale, footerTop * scale) {
            with(logo) { draw(Size(76f * scale, 76f * scale)) }
        }
        val footerTextX = padding + 96f
        val footerTextWidth = contentWidth - 96f
        label(appName, footerTextX, footerTop + 2f, 40f, textColor, footerTextWidth)
        label(tagline, footerTextX, footerTop + 50f, 30f, secondaryColor, footerTextWidth, fontWeight = FontWeight.Medium)
    }
    return bitmap
}

private fun DrawScope.drawCover(
    image: ImageBitmap,
    topLeft: Offset,
    side: Float,
) {
    val crop = min(image.width, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - crop) / 2, (image.height - crop) / 2),
        srcSize = IntSize(crop, crop),
        dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()),
        filterQuality = FilterQuality.High,
    )
}

/** Warna dominan sampul dari sampel kecil; hijau Audici bila sampul netral. */
private fun dominantArtworkColor(image: ImageBitmap): Color {
    val sample = ImageBitmap(48, 48)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(48f, 48f)) {
        drawRect(Color.Black)
        drawCover(image, Offset.Zero, 48f)
    }
    val pixels = IntArray(48 * 48)
    sample.readPixels(pixels)
    val buckets = mutableMapOf<Int, LongArray>()
    pixels.forEach { pixel ->
        val red = pixel shr 16 and 0xFF
        val green = pixel shr 8 and 0xFF
        val blue = pixel and 0xFF
        val saturation = max(max(red, green), blue) - min(min(red, green), blue)
        // Piksel nyaris abu/hitam/putih tidak menentukan warna kartu.
        if (saturation < 28) return@forEach
        val key = (red shr 5 shl 6) or (green shr 5 shl 3) or (blue shr 5)
        val bucket = buckets.getOrPut(key) { LongArray(4) }
        bucket[0] += red
        bucket[1] += green
        bucket[2] += blue
        bucket[3]++
    }
    val best = buckets.values.maxByOrNull { it[3] } ?: return DefaultThemeColor
    val count = best[3].coerceAtLeast(1)
    return Color(
        red = (best[0] / count).toInt(),
        green = (best[1] / count).toInt(),
        blue = (best[2] / count).toInt(),
    )
}
