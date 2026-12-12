@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account_login_with_token
import com.metrolist.shared.generated.resources.account_login_with_token_hint
import com.metrolist.shared.generated.resources.account_logout_confirm
import com.metrolist.shared.generated.resources.account_logout_message
import com.metrolist.shared.generated.resources.account_menu_title
import com.metrolist.shared.generated.resources.account_sign_in
import com.metrolist.shared.generated.resources.account_sign_in_hint
import com.metrolist.shared.generated.resources.account_sign_in_title
import com.metrolist.shared.generated.resources.audici_stands_with_palestine
import com.metrolist.shared.generated.resources.account_menu_license
import com.metrolist.shared.generated.resources.recap
import com.metrolist.shared.generated.resources.account_user_icon
import com.metrolist.shared.generated.resources.action_logout
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.integrations
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.switch_youtube_channel
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.icons.AudiciIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.utils.rememberCopyAppDiagnostics
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.window.Popup as PlatformPopup

@Composable
fun AccountMenu(
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onDismiss: () -> Unit,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToStatistics: (() -> Unit)? = null,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: (onSuccess: () -> Unit) -> Unit,
    onNavigateToHistory: (() -> Unit)? = null,
    onNavigateToRecap: (() -> Unit)? = null,
    isLoggingOut: Boolean = false,
    showStatistics: Boolean = true,
    showIntegrations: Boolean = true,
    alignToAnchorEnd: Boolean = false,
    menuMaxWidth: Dp = 360.dp,
    initialFocusRequester: FocusRequester? = null,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.((() -> Unit) -> Unit) -> Unit)? = null,
) {
    val dismissal = remember { AccountMenuDismissal() }
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    val popupSpacing = with(density) { 4.dp.roundToPx() }
    val windowWidth = with(density) { windowSize.width.toDp() }
    val windowHeight = with(density) { windowSize.height.toDp() }
    val menuWidth = (windowWidth - 16.dp).coerceAtMost(menuMaxWidth)
    val maxMenuHeight = (windowHeight - 64.dp).coerceIn(240.dp, 640.dp)
    val popupPositionProvider =
        remember(popupSpacing, alignToAnchorEnd) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    val anchorToRight =
                        if (alignToAnchorEnd) {
                            layoutDirection == LayoutDirection.Ltr
                        } else {
                            layoutDirection == LayoutDirection.Rtl
                        }
                    val desiredX =
                        if (anchorToRight) {
                            anchorBounds.right - popupContentSize.width
                        } else {
                            anchorBounds.left
                        }
                    val belowAnchor = anchorBounds.bottom + popupSpacing
                    val aboveAnchor = anchorBounds.top - popupSpacing - popupContentSize.height
                    val desiredY =
                        if (belowAnchor + popupContentSize.height <= windowSize.height) {
                            belowAnchor
                        } else {
                            aboveAnchor
                        }
                    return IntOffset(
                        desiredX.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                        desiredY.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
                    )
                }
            }
        }

    val animateDismiss = { dismissal.dismiss() }
    val menuContent: @Composable () -> Unit = {
        AccountMenuContainer(
            modifier =
                Modifier
                    .width(menuWidth)
                    .heightIn(max = maxMenuHeight),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            AccountMenuContent(
                isSignedIn = isSignedIn,
                accountName = accountName,
                accountSubtitle = accountSubtitle,
                accountImageUrl = accountImageUrl,
                onDismiss = dismissal::dismiss,
                onSignIn = onSignIn,
                onTokenLogin = onTokenLogin,
                onSwitchChannel = onSwitchChannel,
                onNavigateToStatistics = onNavigateToStatistics,
                onNavigateToIntegrations = onNavigateToIntegrations,
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToHistory = onNavigateToHistory,
                onNavigateToRecap = onNavigateToRecap,
                onLogout = { onLogout(animateDismiss) },
                isLoggingOut = isLoggingOut,
                showStatistics = showStatistics,
                showIntegrations = showIntegrations,
                modifier = Modifier.padding(14.dp),
                initialFocusRequester = initialFocusRequester,
                focusModifier = focusModifier,
                afterMenuContent = afterMenuContent,
            )
        }
    }
    PopupVisibility(dismissal.visible, onHidden = { dismissal.finish(onDismiss) }) {
        val interactive = checkNotNull(LocalPopupSession.current).state.acceptsInput
        val dismissRequest = { if (interactive && !isLoggingOut) animateDismiss() }
        AccountMenuScrim(visible = dismissal.visible, onClick = dismissRequest)
        Popup(
            popupPositionProvider = popupPositionProvider,
            onDismissRequest = dismissRequest,
            properties = PopupProperties(focusable = true),
            content = menuContent,
        )
    }
}

@Composable
internal fun AccountMenuContent(
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onDismiss: (() -> Unit) -> Unit,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToStatistics: (() -> Unit)? = null,
    onNavigateToIntegrations: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToHistory: (() -> Unit)? = null,
    onNavigateToRecap: (() -> Unit)? = null,
    isLoggingOut: Boolean = false,
    showStatistics: Boolean = true,
    showIntegrations: Boolean = true,
    modifier: Modifier = Modifier,
    initialFocusRequester: FocusRequester? = null,
    focusModifier: @Composable (Shape) -> Modifier = { Modifier },
    afterMenuContent: (@Composable ColumnScope.((() -> Unit) -> Unit) -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showLogoutDialog by remember { mutableStateOf(false) }
    val showHistory = onNavigateToHistory != null
    val statisticsVisible = showStatistics && onNavigateToStatistics != null
    val copyDiagnostics = rememberCopyAppDiagnostics(isSignedIn = isSignedIn)

    Column(
        modifier = Modifier.verticalScrollWithDrag(rememberScrollState()).then(modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Kepala ringkas: avatar, nama, status masuk. Tanpa kartu gradasi besar.
        AccountMenuHero(
            isSignedIn = isSignedIn,
            accountName = accountName,
            accountSubtitle = accountSubtitle,
            accountImageUrl = accountImageUrl,
            onClick = {
                onDismiss(if (isSignedIn) onNavigateToSettings else onSignIn)
            },
            onAvatarClick = {
                onDismiss(if (isSignedIn) onSwitchChannel else onSignIn)
            },
            onLogout = { showLogoutDialog = true },
            isLoggingOut = isLoggingOut,
            initialFocusRequester = initialFocusRequester,
            focusModifier = focusModifier,
            modifier = Modifier.expressiveEntrance(0),
        )

        // Satu kartu daftar ramping. Rekap paling atas: keluar dari navbar,
        // tempatnya di sini.
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(1)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colorScheme.surfaceContainer)
                    .padding(vertical = 4.dp),
        ) {
            if (onNavigateToRecap != null) {
                AccountMenuRow(
                    title = stringResource(Res.string.recap),
                    icon = AudiciIcons.Recap,
                    focusModifier = focusModifier,
                    onClick = { onDismiss(onNavigateToRecap) },
                )
            }
            if (showHistory) {
                AccountMenuRow(
                    title = stringResource(Res.string.menu_history),
                    icon = AudiciIcons.History,
                    focusModifier = focusModifier,
                    onClick = { onDismiss(onNavigateToHistory) },
                )
            }
            if (statisticsVisible) {
                AccountMenuRow(
                    title = stringResource(Res.string.statistics),
                    icon = AudiciIcons.Chart,
                    focusModifier = focusModifier,
                    onClick = { onDismiss(onNavigateToStatistics) },
                )
            }
            if (showIntegrations) {
                AccountMenuRow(
                    title = stringResource(Res.string.integrations),
                    icon = AudiciIcons.Plug,
                    focusModifier = focusModifier,
                    onClick = { onDismiss(onNavigateToIntegrations) },
                )
            }
            AccountMenuRow(
                title = stringResource(Res.string.settings),
                icon = AudiciIcons.Settings,
                focusModifier = focusModifier,
                onClick = { onDismiss(onNavigateToSettings) },
            )
        }

        // Masuk dengan token: kartu terpisah, tetap ramping.
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(2)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colorScheme.surfaceContainer)
                    .padding(vertical = 4.dp),
        ) {
            AccountMenuRow(
                title =
                    stringResource(
                        if (isSignedIn) Res.string.account_login_with_token_hint else Res.string.account_login_with_token,
                    ),
                icon = AudiciIcons.Key,
                focusModifier = focusModifier,
                onClick = { onDismiss(onTokenLogin) },
            )
        }

        afterMenuContent?.invoke(this, onDismiss)

        Column(
            modifier = Modifier.fillMaxWidth().expressiveEntrance(3).padding(top = 2.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                stringResource(Res.string.account_menu_title, BuildConfig.APP_VERSION),
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = copyDiagnostics)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(Res.string.account_menu_license),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(Res.string.audici_stands_with_palestine),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    PopupVisibility(visible = showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(Res.string.account_logout_confirm)) },
            text = { Text(stringResource(Res.string.account_logout_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.action_logout), color = colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun AccountMenuScrim(
    visible: Boolean,
    onClick: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) { shown = visible }
    val alpha by animateFloatAsState(
        if (shown) 0.32f else 0f,
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "accountMenuScrim",
    )
    val color = MaterialTheme.colorScheme.scrim
    PlatformPopup(popupPositionProvider = FullWindowPosition, properties = PopupProperties(focusable = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(color.copy(alpha = alpha)) }
                .focusProperties { canFocus = false }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        )
    }
}

private object FullWindowPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset.Zero
}

@Composable
private fun AccountMenuChevron() {
    Icon(
        AudiciIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

/** Baris menu akun ramping: ubin ikon kecil, judul, chevron. */
@Composable
private fun AccountMenuRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    focusModifier: @Composable (Shape) -> Modifier,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 6.dp)
                .then(focusModifier(shape))
                .clip(shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        AccountMenuChevron()
    }
}

@Composable
private fun AccountMenuGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun AccountMenuHero(
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onLogout: () -> Unit,
    isLoggingOut: Boolean,
    initialFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
    focusModifier: @Composable (Shape) -> Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val heroShape = RoundedCornerShape(18.dp)
    val avatarShape = CircleShape
    val reveal = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { reveal.animateTo(1f, spatial) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "accountHeroPress",
    )
    val title =
        if (isSignedIn) {
            accountName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.account_user_icon)
        } else {
            stringResource(Res.string.account_sign_in_title)
        }
    // Belum masuk: ajakan masuk yang jelas manfaatnya, bukan sekadar label.
    val subtitle =
        if (isSignedIn) {
            accountSubtitle?.takeIf { it.isNotBlank() }
        } else {
            stringResource(Res.string.account_sign_in_hint)
        }
    val avatarAction = stringResource(if (isSignedIn) Res.string.switch_youtube_channel else Res.string.account_sign_in)
    val avatarDescription = stringResource(Res.string.account_user_icon)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(focusModifier(heroShape))
                .clip(heroShape)
                .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
                .padding(start = 6.dp, top = 6.dp, bottom = 6.dp, end = if (isSignedIn) 0.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(52.dp)
                    .then(initialFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                    .then(focusModifier(avatarShape))
                    .clip(avatarShape)
                    .clickable(role = Role.Button, onClickLabel = avatarAction, onClick = onAvatarClick)
                    .semantics { contentDescription = avatarDescription }
                    .graphicsLayer {
                        val value = reveal.value
                        val scale = (0.6f + 0.4f * value) * pressScale
                        scaleX = scale
                        scaleY = scale
                        rotationZ = (1f - value) * -45f
                    },
            contentAlignment = Alignment.Center,
        ) {
            // Foto akun bila sudah masuk; selain itu inisial atau ikon orang.
            AudiciAvatar(
                imageUrl = accountImageUrl.takeIf { isSignedIn },
                name = accountName.takeIf { isSignedIn },
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    // Ajakan masuk boleh dua baris supaya utuh; handle akun tetap satu baris.
                    maxLines = if (isSignedIn) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!isSignedIn) {
            AccountMenuChevron()
        }
        if (isSignedIn) {
            IconButton(
                onClick = onLogout,
                enabled = !isLoggingOut,
                modifier = Modifier.size(48.dp).then(focusModifier(CircleShape)).navigationPopupSource(),
                colors = IconButtonDefaults.iconButtonColors(contentColor = colorScheme.error),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    AudiciIcons.Logout,
                    contentDescription = stringResource(Res.string.action_logout),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
