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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.rememberReducedMotion

/**
 * Avatar akun biasa, dipakai sama di header Beranda dan lembar akun.
 * Bila sudah masuk dan foto akun ada, foto itu memudar masuk; selama foto
 * dimuat atau bila gagal, cadangan di bawahnya tetap tampil. Cadangannya
 * inisial [name] bila nama tersedia, selain itu ikon orang, keduanya di
 * lingkaran hijau lembut. Bukan logo Audici.
 *
 * [onImageSettled] dipanggil sekali foto selesai dimuat atau gagal
 * (langsung dipanggil bila tidak ada foto), untuk penahan splash header.
 */
@Composable
fun AudiciAvatar(
    imageUrl: String?,
    name: String? = null,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onImageSettled: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val initials =
        remember(name) {
            name
                ?.trim()
                ?.split(Regex("\\s+"))
                ?.mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
                ?.take(2)
                ?.joinToString(separator = "")
                ?.uppercase()
                ?.takeIf { it.isNotEmpty() }
        }
    Box(
        modifier = modifier.clip(CircleShape).background(colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (initials != null) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initials,
                    color = colorScheme.onPrimaryContainer,
                    fontSize = (maxWidth.value * if (initials.length > 1) 0.36f else 0.42f).sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    modifier =
                        Modifier.clearAndSetSemantics {
                            if (imageUrl.isNullOrBlank()) {
                                contentDescription?.let { this.contentDescription = it }
                            }
                        },
                )
            }
        } else {
            Icon(
                imageVector = MetrolistIcons.Filled.Person,
                contentDescription = contentDescription.takeIf { imageUrl.isNullOrBlank() },
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.fillMaxSize(0.62f),
            )
        }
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
        // Bingkai tipis di atas foto maupun cadangan supaya tepinya selalu rapi.
        Box(
            Modifier
                .fillMaxSize()
                .border(width = 1.dp, color = colorScheme.primary.copy(alpha = 0.35f), shape = CircleShape),
        )
    }
}
