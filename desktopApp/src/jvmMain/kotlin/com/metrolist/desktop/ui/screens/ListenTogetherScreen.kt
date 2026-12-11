package com.metrolist.desktop.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.ui.screens.settings.ListenTogetherSettingsContent
import com.metrolist.desktop.utils.saveRecapImage
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.settings.Settings
import org.koin.core.context.GlobalContext
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.launch
import com.metrolist.shared.ui.listentogether.ListenTogetherScreen as SharedListenTogetherScreen

@Composable
fun ListenTogetherScreen(manager: ListenTogetherManager) {
    var showSettings by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { DesktopNavigation.listenTogetherRoomCode = null }
    }

    if (!Settings.shared.listenTogetherEnabled && !showSettings) {
        LaunchedEffect(Unit) { DesktopNavigation.navigate(Screen.Home) }
        return
    }

    if (showSettings) {
        ListenTogetherSettingsContent(
            manager = manager,
            onNavigateBack = { showSettings = false },
        )
    } else {
        SharedListenTogetherScreen(
            manager = manager,
            initialRoomCode = DesktopNavigation.listenTogetherRoomCode,
            onNavigateBack = null,
            onNavigateToSettings = { showSettings = true },
            onCopyText = { _, text -> AppState.copyToClipboard(text) },
            database = runCatching { GlobalContext.get().get<MusicDatabase>() }.getOrNull(),
            onShareText = { text -> AppState.copyToClipboard(text) },
            onShareRecapImage = { image -> saveRecapImage(image) },
            onEventMessage = { message, _ -> AppState.scope.launch { AppState.snackbarHostState.showSnackbar(message) } },
        )
    }
}
