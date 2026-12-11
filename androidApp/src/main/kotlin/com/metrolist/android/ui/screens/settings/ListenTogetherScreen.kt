package com.metrolist.android.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.utils.CrashLogUploader
import com.metrolist.android.utils.buildListenTogetherDebugReport
import com.metrolist.android.utils.copyToClipboard
import com.metrolist.android.utils.shareImage
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.listen_together_debug_clip_label
import com.metrolist.shared.generated.resources.listen_together_debug_link_copied
import com.metrolist.shared.generated.resources.listen_together_debug_upload_failed
import com.metrolist.shared.generated.resources.listen_together_debug_uploading
import com.metrolist.shared.generated.resources.listen_together_share_logs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import timber.log.Timber
import com.metrolist.shared.ui.listentogether.ListenTogetherBlockedUsersScreen as SharedListenTogetherBlockedUsersScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherLogsScreen as SharedListenTogetherLogsScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherScreen as SharedListenTogetherScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherServerScreen as SharedListenTogetherServerScreen
import com.metrolist.shared.ui.listentogether.ListenTogetherSettingsScreen as SharedListenTogetherSettingsScreen

@Composable
fun ListenTogetherScreen(
    onNavigateBack: (() -> Unit)?,
    onNavigateToSettings: () -> Unit,
    initialRoomCode: String? = null,
) {
    val context = LocalContext.current
    val manager = LocalListenTogetherManager.current
    val database = koinInject<MusicDatabase>()
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }
    var micPermissionResult by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val micPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            micPermissionResult?.invoke(granted)
            micPermissionResult = null
        }
    val copiedMessage = stringResource(Res.string.copied)
    val uploadingMessage = stringResource(Res.string.listen_together_debug_uploading)
    val linkCopiedMessage = stringResource(Res.string.listen_together_debug_link_copied)
    val uploadFailedMessage = stringResource(Res.string.listen_together_debug_upload_failed)
    val clipLabel = stringResource(Res.string.listen_together_debug_clip_label)
    SharedListenTogetherScreen(
        initialRoomCode = initialRoomCode,
        manager = manager,
        onNavigateBack = onNavigateBack,
        onNavigateToSettings = onNavigateToSettings,
        onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
        onEventMessage = { message, isFailure ->
            Toast.makeText(context, message, if (isFailure) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
        },
        bottomInset = LocalMiniPlayerBottomInset.current,
        database = database,
        onShareText = { text ->
            val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            context.startActivitySafely(Intent.createChooser(shareIntent, null))
        },
        onShareRecapImage = { bitmap -> shareImage(context, bitmap, "Recap Duo") },
        onRequestMicrophonePermission = { onResult ->
            if (
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                onResult(true)
            } else {
                micPermissionResult = onResult
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onDebugUpload =
            manager?.let { listenTogether ->
                {
                    if (!uploading) {
                        uploading = true
                        Toast.makeText(context, uploadingMessage, Toast.LENGTH_SHORT).show()
                        scope.launch {
                            try {
                                val report = buildListenTogetherDebugReport(context, listenTogether)
                                val paste = CrashLogUploader().upload(report)
                                context.copyToClipboard(clipLabel, paste.url, linkCopiedMessage)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Timber.w(e, "Listen Together log upload failed")
                                Toast.makeText(context, uploadFailedMessage, Toast.LENGTH_LONG).show()
                            } finally {
                                uploading = false
                            }
                        }
                    }
                }
            },
    )
}

@Composable
fun ListenTogetherSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToServer: () -> Unit,
    onNavigateToBlockedUsers: () -> Unit,
    onNavigateToLogs: () -> Unit,
) {
    SharedListenTogetherSettingsScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        onNavigateToServer = onNavigateToServer,
        onNavigateToBlockedUsers = onNavigateToBlockedUsers,
        onNavigateToLogs = onNavigateToLogs,
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherServerScreen(onNavigateBack: () -> Unit) {
    SharedListenTogetherServerScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherBlockedUsersScreen(onNavigateBack: () -> Unit) {
    SharedListenTogetherBlockedUsersScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}

@Composable
fun ListenTogetherLogsScreen(onNavigateBack: () -> Unit) {
    val listenTogetherShareLogsText = stringResource(Res.string.listen_together_share_logs)

    val context = LocalContext.current
    val copiedMessage = stringResource(Res.string.copied)
    SharedListenTogetherLogsScreen(
        manager = LocalListenTogetherManager.current,
        onNavigateBack = onNavigateBack,
        onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
        onShareText = { logText ->
            val shareIntent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, logText)
                }
            context.startActivitySafely(
                Intent.createChooser(shareIntent, listenTogetherShareLogsText),
            )
        },
        bottomInset = LocalMiniPlayerBottomInset.current,
    )
}
