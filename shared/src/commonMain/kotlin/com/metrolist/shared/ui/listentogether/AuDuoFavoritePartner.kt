package com.metrolist.shared.ui.listentogether

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.listen_together_create_and_invite
import com.metrolist.shared.generated.resources.listen_together_favorite_partner
import com.metrolist.shared.generated.resources.listen_together_favorite_room_code
import com.metrolist.shared.generated.resources.listen_together_is_favorite
import com.metrolist.shared.generated.resources.listen_together_last_partner
import com.metrolist.shared.generated.resources.listen_together_make_favorite
import com.metrolist.shared.generated.resources.listen_together_quick_join
import com.metrolist.shared.generated.resources.listen_together_remove_favorite
import com.metrolist.shared.listentogether.AuDuoPartner
import com.metrolist.shared.listentogether.ListenTogetherManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/**
 * Kartu partner favorit / terakhir di halaman buat-gabung room. Satu ketuk
 * gabung cepat ke kode room terakhir bersama partner itu, atau buat room
 * baru dan undang dia. Tidak tampil sebelum pernah ada partner.
 */
@Composable
fun AuDuoFavoritePartnerCard(
    manager: ListenTogetherManager,
    enabled: Boolean,
    onQuickJoin: (AuDuoPartner) -> Unit,
    onCreateAndInvite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val favorite by manager.favoritePartner.collectAsState()
    val last by manager.lastPartner.collectAsState()
    val partner = favorite ?: last ?: return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            stringResource(
                                if (favorite != null) {
                                    Res.string.listen_together_favorite_partner
                                } else {
                                    Res.string.listen_together_last_partner
                                },
                            ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = partner.username,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(Res.string.listen_together_favorite_room_code, partner.roomCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (favorite != null) {
                    IconButton(
                        onClick = manager::clearFavoritePartner,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.listen_together_remove_favorite),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onQuickJoin(partner) },
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(Res.string.listen_together_quick_join), maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onCreateAndInvite,
                    enabled = enabled,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(Res.string.listen_together_create_and_invite), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * Baris jadikan partner favorit di dalam room, di bawah daftar peserta.
 * Bintang terisi berarti partner ini sudah jadi favorit.
 */
@Composable
fun AuDuoFavoritePartnerToggle(
    manager: ListenTogetherManager,
    partnerUsername: String,
    roomCode: String,
    modifier: Modifier = Modifier,
) {
    val favorite by manager.favoritePartner.collectAsState()
    val isFavorite = favorite?.username == partnerUsername
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) MetrolistIcons.Filled.Star else MetrolistIcons.Outlined.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text =
                    if (isFavorite) {
                        stringResource(Res.string.listen_together_is_favorite)
                    } else {
                        stringResource(Res.string.listen_together_make_favorite, partnerUsername)
                    },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (isFavorite) {
                IconButton(
                    onClick = manager::clearFavoritePartner,
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Close,
                        contentDescription = stringResource(Res.string.listen_together_remove_favorite),
                    )
                }
            } else {
                OutlinedButton(
                    onClick = { manager.setFavoritePartner(partnerUsername, roomCode) },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.listen_together_favorite_partner), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
