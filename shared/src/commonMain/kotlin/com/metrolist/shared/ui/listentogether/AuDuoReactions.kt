package com.metrolist.shared.ui.listentogether

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listen_together_reaction_headphones
import com.metrolist.shared.generated.resources.listen_together_reaction_heart
import com.metrolist.shared.generated.resources.listen_together_reaction_music
import com.metrolist.shared.generated.resources.listen_together_reaction_star
import com.metrolist.shared.generated.resources.listen_together_reactions_title
import com.metrolist.shared.listentogether.AuDuoReaction
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.listentogether.network.RoomReactions
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ReactionChoice(
    val kind: String,
    val icon: ImageVector,
    val labelRes: org.jetbrains.compose.resources.StringResource,
    val tint: Color,
)

private val reactionChoices =
    listOf(
        ReactionChoice(
            RoomReactions.HEART,
            MetrolistIcons.Filled.Favorite,
            Res.string.listen_together_reaction_heart,
            Color(0xFFE5484D),
        ),
        ReactionChoice(
            RoomReactions.STAR,
            MetrolistIcons.Filled.Star,
            Res.string.listen_together_reaction_star,
            Color(0xFFF5C542),
        ),
        ReactionChoice(
            RoomReactions.MUSIC,
            MetrolistIcons.Filled.MusicNote,
            Res.string.listen_together_reaction_music,
            Color(0xFF22C55E),
        ),
        ReactionChoice(
            RoomReactions.HEADPHONES,
            MetrolistIcons.Filled.Headphones,
            Res.string.listen_together_reaction_headphones,
            Color(0xFF38BDF8),
        ),
    )

private fun reactionChoice(kind: String): ReactionChoice =
    reactionChoices.firstOrNull { it.kind == kind } ?: reactionChoices[2]

/**
 * Tombol reaksi AuDuo: ikon vektor, tanpa emoji. Hanya tampil bila relay
 * mendukung reaksi, jadi tidak ada tombol yang diam-diam tidak terkirim.
 */
@Composable
fun AuDuoReactionBar(
    manager: ListenTogetherManager,
    modifier: Modifier = Modifier,
) {
    val available by manager.roomReactionsAvailable.collectAsState()
    val inRoom by manager.isInRoom.collectAsState()
    if (!available || !inRoom) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.listen_together_reactions_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        reactionChoices.forEach { choice ->
            FilledTonalIconButton(
                onClick = { manager.sendReaction(choice.kind) },
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = choice.icon,
                    contentDescription = stringResource(choice.labelRes),
                    tint = choice.tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Lapisan reaksi melayang: ikon partner (dan sendiri) terbang naik sambil
 * bergoyang halus lalu memudar. Pasang sebagai overlay di atas halaman
 * Ruangan atau pemutar/karaoke; tidak menghalangi sentuhan.
 */
@Composable
fun AuDuoFloatingReactions(
    manager: ListenTogetherManager,
    modifier: Modifier = Modifier,
) {
    val reactions by manager.reactions.collectAsState()
    Box(modifier = modifier) {
        reactions.forEach { reaction ->
            key(reaction.reactionId) {
                FloatingReaction(reaction)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.FloatingReaction(reaction: AuDuoReaction) {
    val progress = remember(reaction.reactionId) { Animatable(0f) }
    LaunchedEffect(reaction.reactionId) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2_600, easing = FastOutSlowInEasing),
        )
    }
    val choice = reactionChoice(reaction.kind)
    // Jalur tiap reaksi sedikit berbeda supaya tidak bertumpuk persis.
    val lane = (reaction.reactionId.hashCode() and 0x7fffffff) % 5
    val sway = sin(progress.value * 6.28f + lane) * 14f
    val rise = progress.value * 240f
    val fade = when {
        progress.value < 0.12f -> progress.value / 0.12f
        progress.value > 0.72f -> (1f - progress.value) / 0.28f
        else -> 1f
    }.coerceIn(0f, 1f)
    Box(
        modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = (18 + lane * 16).dp, bottom = 12.dp)
                .offset { IntOffset(sway.roundToInt(), -rise.roundToInt()) }
                .alpha(fade)
                .scale(0.7f + progress.value * 0.45f)
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = choice.icon,
            contentDescription = stringResource(choice.labelRes),
            tint = choice.tint,
            modifier = Modifier.size(24.dp),
        )
    }
}
