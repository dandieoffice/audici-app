/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.ui.theme.rememberReducedMotion
import org.jetbrains.compose.resources.painterResource

/**
 * Avatar akun Audici, dipakai sama di header Beranda dan lembar akun.
 * Bawaan-nya monogram ADS hijau di lingkaran hitam pekat berbingkai hijau,
 * bukan ikon orang generik. Bila sudah masuk dan foto akun ada, foto itu
 * memudar masuk menimpa monogram; selama foto dimuat atau bila gagal,
 * monogram tetap tampil, jadi tidak ada kedipan pucat.
 *
 * [onImageSettled] dipanggil sekali foto selesai dimuat atau gagal
 * (langsung dipanggil bila tidak ada foto), untuk penahan splash header.
 */
@Composable
fun AudiciAvatar(
    imageUrl: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onImageSettled: (() -> Unit)? = null,
) {
    val ringColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier.clip(CircleShape).background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(Res.drawable.logo),
            contentDescription = contentDescription.takeIf { imageUrl.isNullOrBlank() },
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(0.94f),
        )
        if (!imageUrl.isNullOrBlank()) {
            val context = LocalPlatformContext.current
            val request =
                remember(context, imageUrl) {
                    ImageRequest
                        .Builder(context)
                        .data(imageUrl)
                        .crossfade(false)
                        .build()
                }
            val painter = rememberAsyncImagePainter(model = request, contentScale = ContentScale.Crop)
            val state by painter.state.collectAsState()
            val settled = state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error
            LaunchedEffect(settled) {
                if (settled) onImageSettled?.invoke()
            }
            val motionEnabled = !rememberReducedMotion()
            val photoAlpha by animateFloatAsState(
                targetValue = if (state is AsyncImagePainter.State.Success) 1f else 0f,
                animationSpec = tween(durationMillis = if (motionEnabled) 240 else 0),
                label = "audiciAvatarPhoto",
            )
            Image(
                painter = painter,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = photoAlpha },
            )
        } else {
            LaunchedEffect(Unit) { onImageSettled?.invoke() }
        }
        // Bingkai hijau di atas foto maupun monogram supaya tepinya selalu rapi.
        Box(
            Modifier
                .fillMaxSize()
                .border(width = 1.5.dp, color = ringColor.copy(alpha = 0.75f), shape = CircleShape),
        )
    }
}
