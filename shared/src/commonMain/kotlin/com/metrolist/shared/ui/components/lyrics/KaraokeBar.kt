package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.KaraokeTurnPattern
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.karaoke_partner
import com.metrolist.shared.generated.resources.karaoke_strength_percent
import com.metrolist.shared.generated.resources.karaoke_turn_alternating
import com.metrolist.shared.generated.resources.karaoke_turn_together
import com.metrolist.shared.generated.resources.karaoke_vocal_suppression
import com.metrolist.shared.generated.resources.karaoke_you
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Karaoke controls shown above the lyrics while karaoke is on: vocal
 * suppression slider, turn pattern picker, and a one-line turn legend.
 * Hidden entirely when karaoke is off. Songs without lyrics still show the
 * slider and pattern; only the turn colors stay inactive.
 */
@Composable
fun KaraokeBar(modifier: Modifier = Modifier) {
    if (!Settings.shared.karaokeEnabled) return
    val strength = Settings.shared.karaokeStrength
    val pattern = Settings.shared.karaokeTurnPattern
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.karaoke_vocal_suppression),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Slider(
                value = strength,
                onValueChange = { Settings.shared.karaokeStrength = it },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.karaoke_strength_percent, (strength * 100).roundToInt()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = pattern == KaraokeTurnPattern.ALTERNATING,
                onClick = { Settings.shared.karaokeTurnPattern = KaraokeTurnPattern.ALTERNATING },
                label = { Text(stringResource(Res.string.karaoke_turn_alternating)) },
            )
            FilterChip(
                selected = pattern == KaraokeTurnPattern.TOGETHER,
                onClick = { Settings.shared.karaokeTurnPattern = KaraokeTurnPattern.TOGETHER },
                label = { Text(stringResource(Res.string.karaoke_turn_together)) },
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pattern == KaraokeTurnPattern.TOGETHER) {
                LegendDot(color = KaraokeTogetherColor, label = stringResource(Res.string.karaoke_turn_together))
            } else {
                LegendDot(color = KaraokeYouColor, label = stringResource(Res.string.karaoke_you))
                LegendDot(color = KaraokePartnerColor, label = stringResource(Res.string.karaoke_partner))
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
