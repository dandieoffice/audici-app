package com.metrolist.shared.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.haptics.MetrolistHapticsProvider

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF15803D),
        onPrimary = Color.White,
        secondary = Color(0xFF22C55E),
        onSecondary = Color.White,
        background = Color(0xFFF4FBF6),
        onBackground = Color(0xFF212121),
        surface = Color.White,
        onSurface = Color(0xFF212121),
        error = Color(0xFFB00020),
        onError = Color.White,
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF4ADE80),
        onPrimary = Color.Black,
        secondary = Color(0xFF86EFAC),
        onSecondary = Color.Black,
        background = Color(0xFF050505),
        onBackground = Color(0xFFEFEFEF),
        surface = Color(0xFF0A0A0A),
        onSurface = Color(0xFFEFEFEF),
        error = Color(0xFFCF6679),
        onError = Color.Black,
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    useDarkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (useDarkTheme) DarkColors else LightColors

    val motionScheme = remember { MotionScheme.expressive() }
    MaterialExpressiveTheme(
        colorScheme = animateColorScheme(colors, motionScheme),
        motionScheme = motionScheme,
        typography = MetrolistTypography(),
        shapes = MetrolistShapes,
        content = { MetrolistHapticsProvider(content) },
    )
}
