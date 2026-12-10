package com.metrolist.shared.ui.player

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import com.metrolist.shared.api.artwork.CanvasContentSource
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.viewmodels.PlayerViewModel
import com.metrolist.shared.youtube.playback.PlaybackResource

data class PlayerArtworkCrossfade(
    val nextArtworkUrl: String? = null,
    val progressProvider: () -> Float = { 0f },
) {
    val progress: Float get() = progressProvider()
}

@Stable
interface PlayerPlatform {
    val supportsPictureInPicture: Boolean
    val supportsVideoPlayback: Boolean
    val supportsCasting: Boolean

    fun canvasCacheKey(
        songId: String,
        source: CanvasContentSource,
        quality: String,
    ): String? = null

    @Composable
    fun isListenTogetherGuest(): Boolean

    /**
     * True only while inside an AuDuo room with at least one other member.
     * Karaoke turn colors and the turn pattern picker key off this, so solo
     * listening never shows a partner who is not there.
     */
    @Composable
    fun hasKaraokePartner(): Boolean = false

    /**
     * True while inside an AuDuo room, even alone. The portrait player
     * reserves extra bottom-sheet peek height for the mic pill then, so
     * the pill never pushes the icon row (including the overflow menu
     * button) out of the collapsed sheet.
     */
    @Composable
    fun isInAuDuoRoom(): Boolean = false

    /**
     * Kontrol mic suara berdua AuDuo, tampil hanya di dalam room.
     * Satu keadaan dengan halaman Ruangan dan kartu karaoke.
     */
    @Composable
    fun AuDuoVoiceMicControl(modifier: Modifier = Modifier) = Unit

    @Composable
    fun KaraokeMonitorControl(modifier: Modifier = Modifier) = Unit

    @Composable
    fun isDeviceConnectActive(): Boolean

    @Composable
    fun isTouchExplorationEnabled(): Boolean

    @Composable
    fun artworkCrossfade(currentSongId: String?): PlayerArtworkCrossfade

    @Composable
    fun rememberCastDialogLauncher(onShowCastDialog: () -> Unit): () -> Unit

    @Composable
    fun PlayerWindowEffects(
        hideSystemBars: Boolean,
        lockLandscape: Boolean,
        lightStatusBars: Boolean?,
    )

    fun enterPictureInPicture(
        isPlaying: Boolean,
        hasVideo: Boolean,
    )

    @Composable
    fun MusicVideoSurface(
        modifier: Modifier,
        cornerRadius: Dp,
        fillContainer: Boolean,
        showControls: Boolean,
        useSurfaceView: Boolean,
        onFullscreenClick: (() -> Unit)?,
        onPiPClick: (() -> Unit)?,
        showPlaceholder: Boolean = true,
    )

    @Composable
    fun AnimatedCoverVideo(
        url: String,
        headers: Map<String, String>,
        playbackResource: PlaybackResource?,
        cacheKey: String?,
        videoBytes: ByteArray?,
        clips: List<YouTubeCanvasClip>,
        playing: Boolean,
        onError: (() -> Unit)?,
        onReadyChanged: ((Boolean) -> Unit)?,
        onFrame: ((ImageBitmap?) -> Unit)?,
        modifier: Modifier,
    )

    @Composable
    fun PlayerMenu(
        viewModel: PlayerViewModel,
        onDismiss: () -> Unit,
        onNavigateToAlbum: (String) -> Unit,
        onNavigateToArtist: (String) -> Unit,
        onNavigateToListenTogether: () -> Unit,
        onShowSongDetails: () -> Unit,
        extraActions: List<PlayerMenuAction>,
    )

    @Composable
    fun SongDetailsSheet(
        viewModel: PlayerViewModel,
        onDismiss: () -> Unit,
    )

    @Composable
    fun lyricsShareAction(viewModel: PlayerViewModel): ((String) -> Unit)? = null

    @Composable
    fun ArtistFollowButton(
        artistId: String,
        artistName: String,
        modifier: Modifier = Modifier,
    ) = Unit

    @Composable
    fun LyricsMenu(
        viewModel: PlayerViewModel,
        onDismiss: () -> Unit,
        onShowLyricsOffset: () -> Unit,
    )

    @Composable
    fun DeviceConnectSheet(
        onDismiss: () -> Unit,
        onNavigateToIntegrations: () -> Unit,
    )

    @Composable
    fun ModalSheet(
        onDismissRequest: () -> Unit,
        sheetMaxWidth: Dp,
        dragHandle: @Composable () -> Unit,
        content: @Composable ColumnScope.() -> Unit,
    )

    @Composable
    fun downloadedSongIds(): Set<String>

    @Composable
    fun rememberSongDownloader(): (List<SongItem>) -> Unit

    @Composable
    fun rememberPlaylistAdder(): (List<SongItem>) -> Unit

    @Composable
    fun QueueMenu(
        song: SongItem,
        durationText: String?,
        isLiked: Boolean,
        onDismiss: () -> Unit,
        onRemoveFromQueue: (() -> Unit)?,
        onPlayNext: () -> Unit,
        onStartRadio: () -> Unit,
        onAddToQueue: () -> Unit,
        onLike: () -> Unit,
        onGoToAlbum: (() -> Unit)?,
        onGoToArtist: (String) -> Unit,
        onShare: () -> Unit,
        onAltShare: (() -> Unit)? = null,
        onDownload: () -> Unit,
        onNavigateToListenTogether: () -> Unit,
    )

    fun prepareListenTogetherQueueImport(
        title: String,
        songs: List<SongItem>,
    )
}

val LocalPlayerPlatform = staticCompositionLocalOf<PlayerPlatform> { error("No PlayerPlatform provided") }

@Composable
internal fun AnimatedCoverVideo(
    url: String,
    modifier: Modifier = Modifier,
    headers: Map<String, String> = emptyMap(),
    playbackResource: PlaybackResource? = null,
    cacheKey: String? = null,
    videoBytes: ByteArray? = null,
    clips: List<YouTubeCanvasClip> = emptyList(),
    playing: Boolean = true,
    onError: (() -> Unit)? = null,
    onReadyChanged: ((Boolean) -> Unit)? = null,
    onFrame: ((ImageBitmap?) -> Unit)? = null,
) {
    LocalPlayerPlatform.current.AnimatedCoverVideo(
        url = url,
        headers = headers,
        playbackResource = playbackResource,
        cacheKey = cacheKey,
        videoBytes = videoBytes,
        clips = clips,
        playing = playing && LocalPlayerContentActive.current,
        onError = onError,
        onReadyChanged = onReadyChanged,
        onFrame = onFrame,
        modifier = modifier,
    )
}
