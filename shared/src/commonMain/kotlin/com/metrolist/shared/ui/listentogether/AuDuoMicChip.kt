package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listen_together_voice_connected
import com.metrolist.shared.generated.resources.listen_together_voice_connecting
import com.metrolist.shared.generated.resources.listen_together_voice_failed
import com.metrolist.shared.generated.resources.listen_together_voice_mute
import com.metrolist.shared.generated.resources.listen_together_voice_unmute
import com.metrolist.shared.listentogether.AuDuoVoiceCallState
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/**
 * Satu-satunya sakelar mic suara berdua, dipakai pemutar, kartu karaoke,
 * dan halaman Ruangan. Keadaannya dari manager yang sama, jadi tidak ada
 * dua sakelar yang bertengkar.
 */
@Composable
fun AuDuoMicChip(
    manager: ListenTogetherManager,
    onToggleMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val micEnabled by manager.voiceMicEnabled.collectAsState()
    val callState by manager.voiceCallState.collectAsState()
    val partnerSpeaking by manager.voicePartnerSpeaking.collectAsState()
    val label =
        stringResource(
            when {
                micEnabled && callState == AuDuoVoiceCallState.CONNECTING ->
                    Res.string.listen_together_voice_connecting
                micEnabled && callState == AuDuoVoiceCallState.FAILED ->
                    Res.string.listen_together_voice_failed
                micEnabled -> Res.string.listen_together_voice_mute
                callState == AuDuoVoiceCallState.CONNECTED -> Res.string.listen_together_voice_connected
                else -> Res.string.listen_together_voice_unmute
            },
        )
    // Chip mic, tombol reaksi, dan reaksi melayang satu paket: tampil sama
    // di pemutar, kartu karaoke, dan halaman Ruangan.
    Box(modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                modifier = Modifier.heightIn(min = 40.dp),
                selected = micEnabled,
                onClick = onToggleMic,
                shape = CircleShape,
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier =
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            partnerSpeaking -> Color(0xFF2ECC71)
                                            callState == AuDuoVoiceCallState.CONNECTED -> Color(0xFF2ECC71)
                                            callState == AuDuoVoiceCallState.CONNECTING -> Color(0xFFF5C542)
                                            callState == AuDuoVoiceCallState.FAILED -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.outline
                                        },
                                    ),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(label, modifier = Modifier.padding(vertical = 2.dp))
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = MetrolistIcons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
            AuDuoReactionBar(manager = manager)
        }
        AuDuoFloatingReactions(
            manager = manager,
            modifier = Modifier.matchParentSize(),
        )
    }
}
