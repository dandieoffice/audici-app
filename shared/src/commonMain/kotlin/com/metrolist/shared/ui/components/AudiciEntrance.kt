/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.theme.rememberReducedMotion

/**
 * Animasi masuk bertahap khas Audici untuk bagian halaman: memudar sambil
 * naik sedikit. Tata letak tidak berubah selama animasi dan isi tetap bisa
 * diketuk. Pengaturan kurangi animasi menampilkan isi langsung tanpa gerak.
 */
@Composable
fun AudiciEntrance(
    delayMillis: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motionEnabled = !rememberReducedMotion()
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val progress by animateFloatAsState(
        targetValue = if (entered || !motionEnabled) 1f else 0f,
        animationSpec =
            tween(
                durationMillis = if (motionEnabled) 460 else 0,
                delayMillis = if (motionEnabled) delayMillis else 0,
            ),
        label = "audiciEntrance",
    )
    val risePx = with(LocalDensity.current) { 16.dp.toPx() }
    Box(
        modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * risePx
        },
    ) {
        content()
    }
}
