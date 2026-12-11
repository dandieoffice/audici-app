@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.spotifyimport

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.spotify_oauth_client_id
import com.metrolist.shared.generated.resources.spotify_oauth_connected
import com.metrolist.shared.generated.resources.spotify_oauth_disconnect
import com.metrolist.shared.generated.resources.spotify_oauth_guide
import com.metrolist.shared.generated.resources.spotify_oauth_open_dashboard
import com.metrolist.shared.generated.resources.spotify_oauth_redirect_uri
import com.metrolist.shared.generated.resources.spotify_oauth_resync
import com.metrolist.shared.generated.resources.spotify_oauth_title
import com.metrolist.shared.generated.resources.spotify_sign_in
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ModalBottomSheet
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.components.rememberModalSheetState as rememberBottomSheetState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyOAuthSetupDialog(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clientIdState =
        remember {
            TextFieldState().apply {
                setTextAndPlaceCursorAtEnd(Settings.shared.spotifyClientId)
            }
        }
    val connected = SpotifyOAuth.isConnected
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(Res.string.spotify_oauth_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text =
                    if (connected) {
                        stringResource(Res.string.spotify_oauth_connected)
                    } else {
                        stringResource(Res.string.spotify_oauth_guide)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.spotify_oauth_redirect_uri, SpotifyOAuth.REDIRECT_URI),
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                state = clientIdState,
                label = { Text(stringResource(Res.string.spotify_oauth_client_id)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, "https://developer.spotify.com/dashboard".toUri()),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.spotify_oauth_open_dashboard), maxLines = 1)
            }
            if (connected) {
                Button(
                    onClick = {
                        onDismiss()
                        onConnected()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.spotify_oauth_resync), maxLines = 1)
                }
                TextButton(
                    onClick = {
                        SpotifyOAuth.disconnect()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.spotify_oauth_disconnect), maxLines = 1)
                }
            } else {
                Button(
                    enabled = clientIdState.text.isNotBlank(),
                    onClick = {
                        Settings.shared.spotifyClientId = clientIdState.text.toString().trim()
                        onDismiss()
                        SpotifyOAuth.beginAuth(context)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.spotify_sign_in), maxLines = 1)
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.close), maxLines = 1)
            }
        }
    }
}
