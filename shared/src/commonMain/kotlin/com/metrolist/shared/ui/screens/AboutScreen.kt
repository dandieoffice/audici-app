/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about_play_favorite_song
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.audici_supporter
import com.metrolist.shared.generated.resources.audici_supporter_name
import com.metrolist.shared.generated.resources.audici_supporter_ucii
import com.metrolist.shared.generated.resources.audici_stands_with_palestine
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.brand_github
import com.metrolist.shared.generated.resources.brand_instagram
import com.metrolist.shared.generated.resources.build_type_debug
import com.metrolist.shared.generated.resources.build_type_release
import com.metrolist.shared.generated.resources.devmode_already_active
import com.metrolist.shared.generated.resources.devtools_enabled
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.MetrolistIconsBrand
import com.metrolist.shared.ui.utils.toPolygonShape
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.getAppArchitecture
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    logo: Painter,
    modifier: Modifier = Modifier,
    appName: String = "",
    version: String = BuildConfig.APP_VERSION,
    architecture: String = remember { getAppArchitecture().uppercase() },
    isDebug: Boolean = BuildConfig.DEBUG,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    bottomInset: Dp = 0.dp,
    onNavigateBack: (() -> Unit)? = null,
    onOpenCommunityLink: ((AboutCommunityLink) -> Unit)? = null,
    onDevtoolsUnlocked: () -> Unit = {},
    onPlayFavoriteSong: ((videoId: String) -> Unit)? = null,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var logoClickCount by rememberSaveable { mutableIntStateOf(0) }
    var devtoolsUnlocked by remember { mutableStateOf(Settings.shared.devtoolsUnlocked) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val text = rememberAboutScreenText()
    val devtoolsEnabledMessage = stringResource(Res.string.devtools_enabled)
    val devmodeAlreadyActiveMessage = stringResource(Res.string.devmode_already_active)
    val playFavoriteMessage = stringResource(Res.string.about_play_favorite_song)
    val playLabel = stringResource(Res.string.play)
    val uriHandler = LocalUriHandler.current
    var selectedContributor by remember { mutableStateOf<AboutContributor?>(null) }
    val openCommunityLink =
        onOpenCommunityLink ?: { link: AboutCommunityLink ->
            val _ = runCatching { uriHandler.openUri(link.url) }
            Unit
        }

    val onContributorLongClick: ((AboutContributor) -> Unit)? =
        onPlayFavoriteSong?.let { play ->
            { contributor ->
                contributor.favoriteSongVideoId?.let { videoId ->
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        if (snackbarHostState.showSnackbar(playFavoriteMessage, playLabel) == SnackbarResult.ActionPerformed) play(videoId)
                    }
                }
            }
        }

    fun handleLogoClick() {
        if (devtoolsUnlocked) {
            coroutineScope.launch { snackbarHostState.showSnackbar(devmodeAlreadyActiveMessage) }
        } else if (++logoClickCount >= 3) {
            logoClickCount = 0
            devtoolsUnlocked = true
            Settings.shared.devtoolsUnlocked = true
            onDevtoolsUnlocked()
            coroutineScope.launch { snackbarHostState.showSnackbar(devtoolsEnabledMessage) }
        }
    }

    Scaffold(
        modifier =
            if (onNavigateBack != null) {
                modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
            } else {
                modifier
            },
        containerColor = if (onNavigateBack == null) Color.Transparent else colorScheme.surface,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (onNavigateBack != null) {
                TopAppBar(
                    title = { Text(text.title) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                            Icon(
                                MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back),
                            )
                        }
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = colorScheme.surface,
                            scrolledContainerColor = colorScheme.surfaceContainerHigh,
                        ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomInset),
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScrollWithDrag(rememberScrollState())
                    .padding(contentPadding)
                    .padding(bottom = bottomInset),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppHeaderCard(
                logo = logo,
                appName = appName,
                version = version,
                architecture = architecture,
                isDebug = isDebug,
                colorScheme = colorScheme,
                onLogoClick = ::handleLogoClick,
            )

            CollaboratorsList(
                contributors = listOf(AboutContributors.lead),
                text = text,
                title = text.creatorSection,
                avatarSize = 64.dp,
                colorScheme = colorScheme,
                onContributorClick = {
                    val _ = runCatching { uriHandler.openUri("https://www.instagram.com/dandisubhani_/") }
                },
                onContributorLongClick = onContributorLongClick,
                onOpenUrl = { url -> val _ = runCatching { uriHandler.openUri(url) } },
            )

            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(Res.string.audici_supporter),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp).semantics { heading() },
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri("https://www.instagram.com/hlyjyoo/") }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(Res.drawable.audici_supporter_ucii),
                            contentDescription = stringResource(Res.string.audici_supporter_name),
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .size(64.dp)
                                    .clip(CircleShape),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(Res.string.audici_supporter_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(Res.string.audici_supporter),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val _ = runCatching { uriHandler.openUri("https://www.instagram.com/hlyjyoo/") }
                            },
                        ) {
                            Icon(
                                imageVector = MetrolistIconsBrand.Instagram,
                                contentDescription = stringResource(Res.string.brand_instagram),
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            PalestineSupportBanner(colorScheme = colorScheme)

            Text(
                text = text.licenseDescription,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(role = Role.Button, onClickLabel = text.license) { openCommunityLink(aboutLicenseLink) }
                        .padding(16.dp),
            )
        }
    }

    selectedContributor?.let { contributor ->
        AuthorInfoSheet(
            contributor = contributor,
            colorScheme = colorScheme,
            onDismiss = { selectedContributor = null },
            onOpenUrl = { url -> val _ = runCatching { uriHandler.openUri(url) } },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun contributorShape(contributor: AboutContributor): Shape =
    when (contributor.avatarShape) {
        AboutAvatarShape.COOKIE_4_SIDED -> MaterialShapes.Cookie4Sided.toPolygonShape()
        AboutAvatarShape.COOKIE_6_SIDED -> MaterialShapes.Cookie6Sided.toPolygonShape()
        AboutAvatarShape.COOKIE_9_SIDED -> MaterialShapes.Cookie9Sided.toPolygonShape()
        AboutAvatarShape.BURST -> MaterialShapes.Cookie12Sided.toPolygonShape()
        AboutAvatarShape.PUFFY_DIAMOND -> MaterialShapes.Cookie4Sided.toPolygonShape()
        AboutAvatarShape.SUNNY -> MaterialShapes.Cookie9Sided.toPolygonShape()
        AboutAvatarShape.GEM -> MaterialShapes.Cookie12Sided.toPolygonShape()
    }

@Composable
private fun AppHeaderCard(
    logo: Painter,
    appName: String,
    version: String,
    architecture: String,
    isDebug: Boolean,
    colorScheme: ColorScheme,
    onLogoClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Surface(
                onClick = onLogoClick,
                shape = RoundedCornerShape(28.dp),
                color = colorScheme.primaryContainer,
                modifier = Modifier.size(96.dp),
            ) {
                Image(
                    painter = logo,
                    contentDescription = stringResource(Res.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = appName.ifBlank { stringResource(Res.string.app_name) },
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                InfoBadge(
                    version,
                    colorScheme.surfaceContainerHighest,
                    colorScheme.onSurfaceVariant,
                )
                InfoBadge(architecture, colorScheme.surfaceContainerHighest, colorScheme.onSurfaceVariant)
                InfoBadge(
                    stringResource(if (isDebug) Res.string.build_type_debug else Res.string.build_type_release),
                    colorScheme.secondaryContainer,
                    colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

private fun Modifier.logoStripes(
    logo: Painter,
    tint: Color,
): Modifier =
    drawWithCache {
        val iconSize = 20.dp.toPx()
        val columnSpacing = 36.dp.toPx()
        val rowSpacing = 56.dp.toPx()
        val colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn)
        val reach = size.width + size.height
        onDrawBehind {
            clipRect {
                rotate(-45f) {
                    var row = 0
                    var y = center.y - reach
                    while (y < center.y + reach) {
                        var x = center.x - reach + if (row % 2 == 0) 0f else columnSpacing / 2
                        while (x < center.x + reach) {
                            translate(x, y) { with(logo) { draw(Size(iconSize, iconSize), colorFilter = colorFilter) } }
                            x += columnSpacing
                        }
                        y += rowSpacing
                        row++
                    }
                }
            }
        }
    }

@Composable
private fun InfoBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(shape = RoundedCornerShape(20.dp), color = containerColor, contentColor = contentColor) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ContributorAvatar(
    contributor: AboutContributor,
    size: Dp,
    colorScheme: ColorScheme,
) {
    val shape = contributorShape(contributor)
    Surface(
        modifier = Modifier.size(size),
        shape = shape,
        color = colorScheme.surfaceContainerHighest,
        tonalElevation = 4.dp,
    ) {
        AsyncImage(
            url = contributor.avatarUrl,
            contentDescription = null,
            shape = shape,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CollaboratorsList(
    contributors: List<AboutContributor>,
    text: AboutScreenText,
    colorScheme: ColorScheme,
    onContributorClick: (AboutContributor) -> Unit,
    onContributorLongClick: ((AboutContributor) -> Unit)?,
    onOpenUrl: ((String) -> Unit)? = null,
    title: String? = text.collaborators,
    avatarSize: Dp = 48.dp,
) {
    Column(Modifier.fillMaxWidth()) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp).semantics { heading() },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            contributors.forEachIndexed { index, contributor ->
                val shape =
                    RoundedCornerShape(
                        topStart = if (index == 0) 20.dp else 5.dp,
                        topEnd = if (index == 0) 20.dp else 5.dp,
                        bottomStart = if (index == contributors.lastIndex) 20.dp else 5.dp,
                        bottomEnd = if (index == contributors.lastIndex) 20.dp else 5.dp,
                    )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onLongClick =
                                        onContributorLongClick
                                            ?.takeIf { contributor.favoriteSongVideoId != null }
                                            ?.let { { it(contributor) } },
                                    onClick = { onContributorClick(contributor) },
                                ).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ContributorAvatar(
                            contributor = contributor,
                            size = avatarSize,
                            colorScheme = colorScheme,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contributor.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = text.roleLabel(contributor.role),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                        if (onOpenUrl != null) {
                            IconButton(
                                onClick = { onOpenUrl("https://www.instagram.com/dandisubhani_/") },
                            ) {
                                Icon(
                                    imageVector = MetrolistIconsBrand.Instagram,
                                    contentDescription = stringResource(Res.string.brand_instagram),
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(
                                onClick = { onOpenUrl("https://github.com/dandieoffice/audici-app") },
                            ) {
                                Icon(
                                    imageVector = MetrolistIconsBrand.Github,
                                    contentDescription = stringResource(Res.string.brand_github),
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = MetrolistIcons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Pernyataan dukungan Audici untuk Palestina, tepat di bawah kreator.
 * Aksen bendera Palestina digambar kecil (hitam, putih, hijau, segitiga
 * merah) supaya menyatu dengan tema hijau-hitam Audici.
 */
@Composable
private fun PalestineSupportBanner(colorScheme: ColorScheme) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .width(36.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(4.dp)),
            ) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF000000)))
                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFFFFFFFF)))
                    Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF007A3D)))
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val triangle =
                                Path().apply {
                                    moveTo(0f, 0f)
                                    lineTo(size.width * 0.42f, size.height / 2f)
                                    lineTo(0f, size.height)
                                    close()
                                }
                            drawPath(triangle, Color(0xFFCE1126))
                        },
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(Res.string.audici_stands_with_palestine),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}
