package com.metrolist.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.intro_tagline
import com.metrolist.shared.generated.resources.logo_transparent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Animasi pembuka Audici: logo ADS membesar lembut, nama dan tagline muncul
// berjenjang, lalu seluruh layar memudar ke konten. Hanya sekali per proses
// (cold start), ketuk untuk melewati.
private var introShownThisProcess = false

@Composable
fun AudiciIntroOverlay() {
    var visible by remember { mutableStateOf(!introShownThisProcess) }
    if (!visible) return

    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    fun dismiss() {
        introShownThisProcess = true
        visible = false
    }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(450)) }
        launch {
            logoScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
            )
        }
        delay(380)
        textAlpha.animateTo(1f, tween(500))
        delay(850)
        overlayAlpha.animateTo(0f, tween(420))
        dismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(overlayAlpha.value)
            .background(Color(0xFF050505))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { dismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(Res.drawable.logo_transparent),
                contentDescription = null,
                // Padding di dalam kotak: artwork logo menyentuh tepi bawah
                // kanvasnya, tanpa ruang napas ini logo kelihatan terpotong.
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(196.dp)
                    .padding(22.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(Res.string.app_name),
                color = Color.White,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alpha(textAlpha.value),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.intro_tagline),
                color = Color(0xFF9BE15D),
                fontSize = 16.sp,
                modifier = Modifier.alpha(textAlpha.value),
            )
        }
    }
}
