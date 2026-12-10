/*
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.audici_edit_lyrics
import com.metrolist.shared.generated.resources.audici_song_by
import com.metrolist.shared.generated.resources.audici_tagline
import com.metrolist.shared.generated.resources.background_color
import com.metrolist.shared.generated.resources.blurred_artwork
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.customize_colors
import com.metrolist.shared.generated.resources.gradient
import com.metrolist.shared.generated.resources.logo_transparent
import com.metrolist.shared.generated.resources.lyrics_share_artwork_failed
import com.metrolist.shared.generated.resources.lyrics_share_auto_fit
import com.metrolist.shared.generated.resources.lyrics_share_color
import com.metrolist.shared.generated.resources.lyrics_share_content_scale
import com.metrolist.shared.generated.resources.lyrics_share_failed
import com.metrolist.shared.generated.resources.lyrics_share_scroll_options
import com.metrolist.shared.generated.resources.lyrics_share_square_image
import com.metrolist.shared.generated.resources.lyrics_share_story_image
import com.metrolist.shared.generated.resources.lyrics_share_story_style
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_share_text
import com.metrolist.shared.generated.resources.lyrics_share_text_size
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.player_background_style
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.secondary_text_color
import com.metrolist.shared.generated.resources.settings_solid
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.share_as_text
import com.metrolist.shared.generated.resources.text_color
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.Dialog
import com.metrolist.shared.ui.components.ExpressiveFilterChip
import com.metrolist.shared.ui.components.LazyListScrollbar
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.toImageBitmap
import com.metrolist.shared.utils.ShareUrls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun LyricsShareDialog(
    text: String,
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    exportLabel: String,
    storyMode: Boolean = false,
    isLocal: Boolean = false,
    onExport: suspend (ImageBitmap) -> Boolean,
    onShareText: (String) -> Unit,
    onDismiss: () -> Unit,
    onEditLyrics: (() -> Unit)? = null,
) {
    var songCard by remember(songId) { mutableStateOf(false) }
    var useStoryLayout by remember(songId) { mutableStateOf(storyMode) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val shareUrl = ShareUrls.song(songId).takeUnless { isLocal }
    val artistLabel = stringResource(Res.string.audici_song_by, artist)
    val shareText = stringResource(Res.string.lyrics_share_text, text, title, artist, shareUrl.orEmpty())
    var style by remember {
        mutableStateOf(
            decodeLyricsImageStyle(
                Settings.shared.lyricsShareImageStyle,
                alignment =
TextAlign.Left,
            ),
        )
    }
    val latestStyle by rememberUpdatedState(style)
    DisposableEffect(Unit) { onDispose { Settings.shared.lyricsShareImageStyle = latestStyle.encodeForStorage() } }
    val context = LocalPlatformContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var blurredArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf(emptyList<Color>()) }
    var loadingArtwork by remember { mutableStateOf(artworkUrl != null) }
    var artworkFailed by remember { mutableStateOf(false) }
    LaunchedEffect(artworkUrl) {
        try {
            if (artworkUrl != null) {
                val result =
                    SingletonImageLoader.get(context).execute(
                        ImageRequest
                            .Builder(context)
                            .data(artworkUrl)
                            .size(1024)
                            .build(),
                    )
                val image = result.image?.toImageBitmap()
                if (image != null) {
                    val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(image) }
                    artwork = image
                    palette = prepared.first
                    blurredArtwork = prepared.second
                } else {
                    artworkFailed = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            artworkFailed = true
        } finally {
            loadingArtwork = false
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val logo = painterResource(Res.drawable.logo_transparent)
    val appName = stringResource(Res.string.app_name)
    val tagline = stringResource(Res.string.audici_tagline)
    val direction = LocalLayoutDirection.current
    val storyBackgroundColor = style.backgroundColor
    val storyCardColor = lerp(style.backgroundColor, Color.Black, 0.35f)
    val storyTextColor = style.textColor
    val storySecondaryColor = style.secondaryColor
    var bitmap by remember(
        text,
        style,
        artwork,
        useStoryLayout,
        songCard,
        storyBackgroundColor,
        storyCardColor,
    ) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(
        text,
        title,
        artist,
        appName,
        style,
        artwork,
        blurredArtwork,
        palette,
        loadingArtwork,
        direction,
        useStoryLayout,
        songCard,
        storyBackgroundColor,
        storyCardColor,
        storyTextColor,
        storySecondaryColor,
        shareUrl,
    ) {
        if (!loadingArtwork) {
            delay(80)
            failed = false
            try {
                bitmap =
                    withContext(Dispatchers.Default) {
                        renderMutex.withLock {
                            renderLyricsImage(
                                text,
                                title,
                                artistLabel,
                                appName,
                                artwork,
                                blurredArtwork,
                                palette,
                                style,
                                measurer,
                                logo,
                                direction,
                                sizePx = 540,
                                story = useStoryLayout,
                                storyBackgroundColor = storyBackgroundColor,
                                storyCardColor = storyCardColor,
                                storyTextColor = storyTextColor,
                                storySecondaryColor = storySecondaryColor,
                                shareUrl = shareUrl,
                                tagline = tagline,
                                songCard = songCard,
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    val scrollState = rememberLazyListState()
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
    ) {
        Surface(
            modifier =
                Modifier
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 880.dp)
                    .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            color = if (useStoryLayout) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    DragScrollableColumn(
                        state = scrollState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().padding(end = 16.dp),
                    ) {
                        item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(if (useStoryLayout) 9f / 16f else 1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    bitmap?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxWidth()) }
                                    if (bitmap == null && !failed) ContainedLoadingIndicator()
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveFilterChip(
                                    modifier = Modifier.weight(1f),
                                    selected = !useStoryLayout,
                                    enabled = !busy,
                                    onClick = { useStoryLayout = false },
                                    label = { Text(stringResource(Res.string.lyrics_share_square_image)) },
                                )
                                ExpressiveFilterChip(
                                    modifier = Modifier.weight(1f),
                                    selected = useStoryLayout,
                                    enabled = !busy,
                                    onClick = { useStoryLayout = true },
                                    label = { Text(stringResource(Res.string.lyrics_share_story_image)) },
                                )
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ExpressiveFilterChip(
                                    modifier = Modifier.weight(1f),
                                    selected = songCard,
                                    enabled = !busy,
                                    onClick = { songCard = true },
                                    label = { Text(stringResource(Res.string.song)) },
                                )
                                ExpressiveFilterChip(
                                    modifier = Modifier.weight(1f),
                                    selected = !songCard,
                                    enabled = !busy,
                                    onClick = { songCard = false },
                                    label = { Text(stringResource(Res.string.lyrics)) },
                                )
                                if (onEditLyrics != null && !songCard) {
                                    ExpressiveFilterChip(
                                        modifier = Modifier.weight(1f),
                                        selected = false,
                                        enabled = !busy,
                                        onClick = onEditLyrics,
                                        label = { Text(stringResource(Res.string.audici_edit_lyrics)) },
                                    )
                                }
                            }
                        }
                        if (artworkFailed) item { Text(stringResource(Res.string.lyrics_share_artwork_failed)) }
                        item {
                            Text(stringResource(Res.string.lyrics_share_text_size, (style.textScale * 100).roundToInt()))
                            val textScaleState = rememberSliderState(value = style.textScale, trackRange = 0.5f..2f)
                            textScaleState.value = style.textScale
                            Slider(
                                modifier = Modifier.retainPlaybackKeyFocus().height(28.dp),
                                state = textScaleState,
                                onValueChange = { style = style.copy(textScale = it) },
                                enabled = !busy,
                            )
                            Text(stringResource(Res.string.lyrics_share_content_scale, (style.contentScale * 100).roundToInt()))
                            val contentScaleState = rememberSliderState(value = style.contentScale, trackRange = 0.6f..1.35f)
                            contentScaleState.value = style.contentScale
                            Slider(
                                modifier = Modifier.retainPlaybackKeyFocus().height(28.dp),
                                state = contentScaleState,
                                onValueChange = { style = style.copy(contentScale = it) },
                                enabled = !busy,
                            )
                            TextButton(
                                enabled = !busy,
                                onClick = { style = style.copy(textScale = 1f, contentScale = 1f) },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(stringResource(Res.string.lyrics_share_auto_fit))
                            }
                        }
                        if (true) {
                            item {
                                Text(stringResource(Res.string.player_background_style))
                                val backgroundScrollState = rememberScrollState()
                                Row(
                                    Modifier.fillMaxWidth().carouselScroll(backgroundScrollState).horizontalScroll(backgroundScrollState),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LyricsImageBackground.entries.forEach { background ->
                                        ExpressiveFilterChip(
                                            selected = style.background == background,
                                            enabled = !busy && (background == LyricsImageBackground.SOLID || artwork != null),
                                            onClick = { style = style.copy(background = background) },
                                            label = {
                                                Text(
                                                    stringResource(
                                                        when (background) {
                                                            LyricsImageBackground.SOLID -> Res.string.settings_solid
                                                            LyricsImageBackground.BLUR -> Res.string.blurred_artwork
                                                            LyricsImageBackground.GRADIENT -> Res.string.gradient
                                                        },
                                                    ),
                                                    maxLines = 1,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (true) {
                            item {
                                LyricsColorSwatches(
                                    stringResource(Res.string.background_color),
                                    (
                                        palette +
                                            listOf(
                                                Color(0xFF242424),
                                                Color(0xFF121212),
                                                Color.White,
                                                Color.Black,
                                                Color(0xFFF5F5F5),
                                            )
                                    ).distinct(),
                                    style.backgroundColor,
                                    !busy,
                                ) { style = style.copy(backgroundColor = it) }
                            }
                        }
                        if (!useStoryLayout) {
                            item {
                                LyricsColorSwatches(
                                    stringResource(Res.string.text_color),
                                    (palette + listOf(Color.White, Color.Black, Color(0xFF1DB954))).distinct(),
                                    style.textColor,
                                    !busy,
                                ) { style = style.copy(textColor = it) }
                            }
                        }
                        if (!useStoryLayout) {
                            item {
                                LyricsColorSwatches(
                                    stringResource(Res.string.secondary_text_color),
                                    (
                                        palette.map { it.copy(alpha = 0.7f) } +
                                            listOf(Color.White.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.7f), Color(0xFF1DB954))
                                    ).distinct(),
                                    style.secondaryColor,
                                    !busy,
                                ) { style = style.copy(secondaryColor = it) }
                            }
                        }
                    }
                    LazyListScrollbar(scrollState, Modifier.align(Alignment.CenterEnd))
                }
                if (failed) Text(stringResource(Res.string.lyrics_share_failed), color = MaterialTheme.colorScheme.error)
                if (busy) LoadingIndicator(Modifier.size(24.dp))
                // Tombol bawah sejajar rapi ukuran seragam: Batal dan Bagikan
                // sebagai teks sebaris sama lebar, tombol utama penuh di bawah.
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                        modifier = Modifier.weight(1f),
                            enabled = !busy,
                            onClick = onDismiss,
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.cancel)) }
                        Button(
                        modifier = Modifier.weight(1f),
                            enabled = !busy,
                            onClick = {
                                onShareText(shareText)
                                onDismiss()
                            },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.share_as_text)) }
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = bitmap != null && !busy,
                        onClick = {
                            busy = true
                            failed = false
                            scope.launch {
                                try {
                                    val image =
                                        withContext(Dispatchers.Default) {
                                            renderMutex.withLock {
                                                renderLyricsImage(
                                                    text,
                                                    title,
                                                    artistLabel,
                                                    appName,
                                                    artwork,
                                                    blurredArtwork,
                                                    palette,
                                                    style,
                                                    measurer,
                                                    logo,
                                                    direction,
                                                    story = useStoryLayout,
                                                    storyBackgroundColor = storyBackgroundColor,
                                                    storyCardColor = storyCardColor,
                                                    storyTextColor = storyTextColor,
                                                    storySecondaryColor = storySecondaryColor,
                                                    shareUrl = shareUrl,
                                                    tagline = tagline,
                                                    songCard = songCard,
                                                )
                                            }
                                        }
                                    if (onExport(image)) onDismiss()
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
                    ) { Text(if (storyMode && !useStoryLayout) stringResource(Res.string.share) else exportLabel) }
                }
            }
        }
    }
}

@Composable
private fun LyricsColorSwatches(
    label: String,
    colors: List<Color>,
    selected: Color,
    enabled: Boolean,
    onSelect: (Color) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.titleSmall)
    val scrollState = rememberScrollState()
    Row(Modifier.fillMaxWidth().carouselScroll(scrollState).horizontalScroll(scrollState)) {
        colors.forEach { color ->
            val description = stringResource(Res.string.lyrics_share_color, label, color.toArgb().toUInt().toString(16))
            Box(
                Modifier
                    .size(56.dp)
                    .semantics { contentDescription = description }
                    .selectable(selected = color == selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(color) })
                    .padding(3.dp)
                    .background(color, RoundedCornerShape(8.dp))
                    .border(
                        2.dp,
                        if (color ==
                            selected
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        RoundedCornerShape(8.dp),
                    ),
            )
        }
    }
}
