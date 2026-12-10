@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.audici_tagline
import com.metrolist.shared.generated.resources.onboarding_feature_auduo_description
import com.metrolist.shared.generated.resources.onboarding_feature_auduo_title
import com.metrolist.shared.generated.resources.onboarding_feature_chat_description
import com.metrolist.shared.generated.resources.onboarding_feature_chat_title
import com.metrolist.shared.generated.resources.onboarding_feature_karaoke_description
import com.metrolist.shared.generated.resources.onboarding_feature_karaoke_title
import com.metrolist.shared.generated.resources.onboarding_feature_recap_description
import com.metrolist.shared.generated.resources.onboarding_feature_recap_title
import com.metrolist.shared.generated.resources.onboarding_feature_voice_description
import com.metrolist.shared.generated.resources.onboarding_feature_voice_title
import com.metrolist.shared.generated.resources.onboarding_notification_downloads
import com.metrolist.shared.generated.resources.onboarding_notification_playback
import com.metrolist.shared.generated.resources.onboarding_privacy_open_failed
import com.metrolist.shared.generated.resources.onboarding_privacy_policy
import com.metrolist.shared.generated.resources.onboarding_sentry_diagnostics
import com.metrolist.shared.generated.resources.onboarding_sentry_opt_in
import com.metrolist.shared.generated.resources.onboarding_sentry_private
import com.metrolist.shared.generated.resources.onboarding_step_of
import com.metrolist.shared.ui.icons.AudiciIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.AdaptiveWidthBreakpoint
import com.metrolist.shared.ui.navigation.PredictiveNavigationContent
import com.metrolist.shared.ui.navigation.widthBreakpoint
import com.metrolist.shared.ui.theme.rememberReducedMotion
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.stringResource

enum class OnboardingPage {
    WELCOME,
    MIGRATION,
    MIGRATION_COMPLETE,
    CRASH_REPORTS,
    NOTIFICATIONS,
    LANGUAGE_LYRICS,
    PLAYBACK,
    FINISH,
}

data class OnboardingPageContent(
    val page: OnboardingPage,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val step: Int,
    val stepCount: Int,
    val primaryLabel: String,
    val secondaryLabel: String?,
    val isWorking: Boolean,
    val error: String?,
    val backLabel: String,
    val onPrimary: () -> Unit,
    val onSecondary: (() -> Unit)?,
    val onBack: (() -> Unit)?,
)

// Identitas Audici untuk seluruh alur penyiapan: hijau Audici di hitam pekat.
// Skema ini sengaja tetap dan tidak mengikuti warna dinamis sistem, supaya
// tombol, aksen, dan indikator langkah tidak berubah warna mengikuti wallpaper.
private val AudiciOnboardingColors =
    darkColorScheme(
        primary = Color(0xFF2FD35F),
        onPrimary = Color(0xFF04150A),
        primaryContainer = Color(0xFF0A4023),
        onPrimaryContainer = Color(0xFFD9F99D),
        secondary = Color(0xFF86EFAC),
        onSecondary = Color(0xFF04150A),
        secondaryContainer = Color(0xFF14532D),
        onSecondaryContainer = Color(0xFFF4FFF6),
        tertiary = Color(0xFFD9F99D),
        onTertiary = Color(0xFF1A2E05),
        tertiaryContainer = Color(0xFF365314),
        onTertiaryContainer = Color(0xFFECFCCB),
        background = Color(0xFF050505),
        onBackground = Color(0xFFF4FFF6),
        surface = Color(0xFF0A0A0A),
        onSurface = Color(0xFFF4FFF6),
        surfaceVariant = Color(0xFF14231A),
        onSurfaceVariant = Color(0xFFB9D8C2),
        surfaceTint = Color(0xFF2FD35F),
        inverseSurface = Color(0xFFF4FFF6),
        inverseOnSurface = Color(0xFF0A0A0A),
        inversePrimary = Color(0xFF15803D),
        error = Color(0xFFCF6679),
        onError = Color(0xFF1F0505),
        errorContainer = Color(0xFF5C1A24),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF3E6B4C),
        outlineVariant = Color(0xFF1E3527),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF1C2E22),
        surfaceDim = Color(0xFF050505),
        surfaceContainer = Color(0xFF0D1F13),
        surfaceContainerHigh = Color(0xFF12281A),
        surfaceContainerHighest = Color(0xFF183422),
        surfaceContainerLow = Color(0xFF08130C),
        surfaceContainerLowest = Color(0xFF050505),
    )

@Composable
fun OnboardingTransition(
    content: OnboardingPageContent,
    previousContent: OnboardingPageContent?,
    body: @Composable (OnboardingPageContent) -> Unit,
) {
    val history = remember { mutableMapOf<OnboardingPage, OnboardingPageContent>() }
    SideEffect {
        history[content.page] = content
        previousContent?.let { history[it.page] = it }
    }
    PredictiveNavigationContent(
        targetState = content.page,
        previousState = previousContent?.page ?: content.page,
        backEnabled = previousContent != null && content.onBack != null && !content.isWorking,
        onBack = { checkNotNull(content.onBack).invoke() },
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        body(
            when (page) {
                content.page -> content
                previousContent?.page -> checkNotNull(previousContent)
                else -> history.getValue(page)
            },
        )
    }
}

@Composable
fun OnboardingContent(
    content: OnboardingPageContent,
    welcomeContent: @Composable (Modifier) -> Unit,
    featureContent: @Composable (OnboardingPage) -> Unit,
    modifier: Modifier = Modifier,
    preferredActionModifier: Modifier = Modifier,
    previousContent: OnboardingPageContent? = null,
) {
    val typography = MaterialTheme.typography
    val shapes = MaterialTheme.shapes
    MaterialTheme(colorScheme = AudiciOnboardingColors, typography = typography, shapes = shapes) {
        OnboardingTransition(content, previousContent) { page ->
            OnboardingPageLayout(page, welcomeContent, featureContent, modifier, preferredActionModifier)
        }
    }
}

@Composable
private fun OnboardingPageLayout(
    content: OnboardingPageContent,
    welcomeContent: @Composable (Modifier) -> Unit,
    featureContent: @Composable (OnboardingPage) -> Unit,
    modifier: Modifier = Modifier,
    preferredActionModifier: Modifier,
) {
    val welcome = content.page == OnboardingPage.WELCOME
    val stepDescription = stringResource(Res.string.onboarding_step_of, content.step, content.stepCount)

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF06240F), Color(0xFF050505), Color(0xFF02100A)),
                ),
            ).semantics {
                paneTitle = content.title
                stateDescription = stepDescription
            },
    ) {
        OnboardingGlow(strong = welcome)
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val wide = maxWidth.widthBreakpoint >= AdaptiveWidthBreakpoint.EXPANDED && maxWidth > maxHeight
            val gutter = if (wide) 56.dp else 24.dp
            val stageWidth = minOf(maxWidth, 600.dp)
            val availableHeight = maxHeight
            Column(Modifier.width(stageWidth).fillMaxHeight().align(Alignment.Center)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    welcomeContent(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                    )
                    Text(
                        stringResource(Res.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    val pageContent = content
                    val pageWelcome = pageContent.page == OnboardingPage.WELCOME
                    // Animasi masuk sambutan: logo, tagline, lalu kartu fitur bertahap.
                    // Tombol Mulai di bawah tidak ikut dianimasikan dan tetap bisa
                    // diketuk sejak frame pertama; kurangi animasi mematikan semuanya.
                    val welcomeMotion = pageWelcome && !rememberReducedMotion()
                    var welcomeEntered by remember(pageContent.page) { mutableStateOf(false) }
                    LaunchedEffect(pageContent.page) { welcomeEntered = true }
                    val scrollState = rememberScrollState()
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val viewportHeight = maxHeight
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScrollWithDrag(scrollState)
                                .heightIn(min = viewportHeight)
                                .padding(
                                    horizontal = gutter,
                                    vertical = if (availableHeight < 500.dp) 16.dp else 24.dp,
                                ),
                        ) {
                            if (pageWelcome) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    val glowAlpha by animateFloatAsState(
                                        targetValue = if (welcomeEntered || !welcomeMotion) 1f else 0f,
                                        animationSpec = tween(durationMillis = 900),
                                        label = "welcomeLogoGlow",
                                    )
                                    Box(
                                        Modifier
                                            .size(216.dp)
                                            .graphicsLayer { alpha = glowAlpha }
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                                        Color.Transparent,
                                                    ),
                                                ),
                                            ),
                                    )
                                    welcomeContent(
                                        Modifier
                                            .welcomeEntrance(
                                                entered = welcomeEntered,
                                                motionEnabled = welcomeMotion,
                                                delayMillis = 0,
                                                durationMillis = 650,
                                                fromScale = 0.82f,
                                                riseDp = 0f,
                                            ).size(132.dp)
                                            .clip(RoundedCornerShape(30.dp))
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                RoundedCornerShape(30.dp),
                                            ),
                                    )
                                }
                                Spacer(Modifier.height(26.dp))
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(58.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            pageContent.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(29.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(22.dp))
                            }
                            Box(
                                Modifier.welcomeEntrance(
                                    entered = welcomeEntered,
                                    motionEnabled = welcomeMotion,
                                    delayMillis = 200,
                                ),
                            ) {
                                StepIndicator(step = pageContent.step, stepCount = pageContent.stepCount)
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                pageContent.title,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 32.sp,
                                lineHeight = 40.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier =
                                    Modifier
                                        .welcomeEntrance(
                                            entered = welcomeEntered,
                                            motionEnabled = welcomeMotion,
                                            delayMillis = 280,
                                        ).widthIn(max = 540.dp)
                                        .semantics { heading() },
                            )
                            if (pageWelcome) {
                                Text(
                                    stringResource(Res.string.audici_tagline),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier =
                                        Modifier
                                            .welcomeEntrance(
                                                entered = welcomeEntered,
                                                motionEnabled = welcomeMotion,
                                                delayMillis = 430,
                                            ).padding(top = 8.dp)
                                            .widthIn(max = 540.dp),
                                )
                            }
                            Text(
                                pageContent.description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier =
                                    Modifier
                                        .welcomeEntrance(
                                            entered = welcomeEntered,
                                            motionEnabled = welcomeMotion,
                                            delayMillis = 540,
                                        ).padding(top = 12.dp)
                                        .widthIn(max = 540.dp),
                            )
                            if (pageWelcome) {
                                WelcomeFeatures(entered = welcomeEntered, motionEnabled = welcomeMotion)
                            }
                            val details =
                                when (pageContent.page) {
                                    OnboardingPage.CRASH_REPORTS -> {
                                        listOf(
                                            MetrolistIcons.Outlined.Tune to
                                                stringResource(Res.string.onboarding_sentry_opt_in),
                                            MetrolistIcons.Outlined.Info to
                                                stringResource(Res.string.onboarding_sentry_diagnostics),
                                            MetrolistIcons.Rounded.Lock to
                                                stringResource(Res.string.onboarding_sentry_private),
                                        )
                                    }

                                    OnboardingPage.NOTIFICATIONS -> {
                                        listOf(
                                            MetrolistIcons.Outlined.PlayArrow to
                                                stringResource(Res.string.onboarding_notification_playback),
                                            MetrolistIcons.Outlined.Download to
                                                stringResource(Res.string.onboarding_notification_downloads),
                                        )
                                    }

                                    else -> {
                                        emptyList()
                                    }
                                }
                            if (details.isNotEmpty()) {
                                Column(
                                    Modifier.fillMaxWidth().padding(top = 28.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    details.forEach { (icon, label) ->
                                        DetailCard(icon = icon, label = label)
                                    }
                                }
                            }
                            if (pageContent.page == OnboardingPage.CRASH_REPORTS || pageWelcome) {
                                Spacer(Modifier.height(14.dp))
                                PrivacyLink()
                            }
                            featureContent(pageContent.page)
                            pageContent.error?.let {
                                Text(
                                    it,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(top = 16.dp).semantics {
                                        liveRegion = LiveRegionMode.Polite
                                    },
                                )
                            }
                        }
                    }
                }
                OnboardingBottomActions(
                    content,
                    preferredActionModifier,
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = availableHeight * 0.45f)
                        .verticalScrollWithDrag(rememberScrollState())
                        .padding(horizontal = gutter, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun StepIndicator(
    step: Int,
    stepCount: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                stringResource(Res.string.onboarding_step_of, step, stepCount),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(stepCount) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (index < step) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun WelcomeFeatures(
    entered: Boolean,
    motionEnabled: Boolean,
) {
    val features =
        listOf(
            Triple(
                AudiciIcons.AuDuo,
                stringResource(Res.string.onboarding_feature_auduo_title),
                stringResource(Res.string.onboarding_feature_auduo_description),
            ),
            Triple(
                AudiciIcons.Karaoke,
                stringResource(Res.string.onboarding_feature_karaoke_title),
                stringResource(Res.string.onboarding_feature_karaoke_description),
            ),
            Triple(
                AudiciIcons.ChatRoom,
                stringResource(Res.string.onboarding_feature_chat_title),
                stringResource(Res.string.onboarding_feature_chat_description),
            ),
            Triple(
                AudiciIcons.VoiceDuo,
                stringResource(Res.string.onboarding_feature_voice_title),
                stringResource(Res.string.onboarding_feature_voice_description),
            ),
            Triple(
                AudiciIcons.Recap,
                stringResource(Res.string.onboarding_feature_recap_title),
                stringResource(Res.string.onboarding_feature_recap_description),
            ),
        )
    Column(
        Modifier.fillMaxWidth().padding(top = 26.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        features.forEachIndexed { index, (icon, title, description) ->
            AnimatedVisibility(
                visible = entered || !motionEnabled,
                enter =
                    if (motionEnabled) {
                        fadeIn(tween(durationMillis = 380, delayMillis = 640 + index * 110)) +
                            slideInVertically(
                                tween(durationMillis = 380, delayMillis = 640 + index * 110),
                            ) { it / 3 }
                    } else {
                        EnterTransition.None
                    },
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCard(
    icon: ImageVector,
    label: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PrivacyLink() {
    val uriHandler = LocalUriHandler.current
    val privacyUrl = "https://github.com/dandieoffice/audici-app/blob/main/docs/07-PRIVASI.md"
    var openFailed by remember { mutableStateOf(false) }
    Column {
        TextButton(
            onClick = { openFailed = runCatching { uriHandler.openUri(privacyUrl) }.isFailure },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        ) {
            Text(stringResource(Res.string.onboarding_privacy_policy))
        }
        if (openFailed) {
            Text(
                stringResource(Res.string.onboarding_privacy_open_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            SelectionContainer { Text(privacyUrl) }
        }
    }
}

@Composable
private fun OnboardingBottomActions(
    content: OnboardingPageContent,
    preferredActionModifier: Modifier,
    modifier: Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        content.onBack?.let { back ->
            IconButton(
                onClick = back,
                enabled = !content.isWorking,
                shapes = IconButtonDefaults.shapes(),
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            ) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = content.backLabel)
            }
        }
        if (content.page != OnboardingPage.WELCOME) {
            content.secondaryLabel?.let { secondary ->
                OutlinedButton(
                    onClick = content.onSecondary ?: {},
                    enabled = !content.isWorking,
                    modifier = preferredActionModifier.weight(1f).heightIn(min = 56.dp),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                ) { Text(secondary, fontWeight = FontWeight.SemiBold) }
            }
        }
        Button(
            onClick = content.onPrimary,
            enabled = !content.isWorking,
            modifier =
                (if (content.secondaryLabel == null) preferredActionModifier else Modifier)
                    .weight(if (content.page == OnboardingPage.WELCOME) 1f else 2f)
                    .heightIn(min = if (content.page == OnboardingPage.WELCOME) 62.dp else 56.dp),
            shape = RoundedCornerShape(20.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
        ) {
            Text(content.primaryLabel, fontWeight = FontWeight.SemiBold)
            if (content.page == OnboardingPage.WELCOME) {
                Spacer(Modifier.width(8.dp))
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun OnboardingGlow(strong: Boolean) {
    val glow = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(
            color = glow.copy(alpha = if (strong) 0.20f else 0.10f),
            radius = size.minDimension * 0.55f,
            center = Offset(size.width * 0.92f, -size.height * 0.08f),
        )
        drawCircle(
            color = glow.copy(alpha = if (strong) 0.12f else 0.06f),
            radius = size.minDimension * 0.45f,
            center = Offset(-size.width * 0.12f, size.height * 0.94f),
        )
        drawCircle(
            color = ring.copy(alpha = 0.55f),
            radius = size.minDimension * 0.62f,
            center = Offset(size.width * 1.02f, size.height * 0.16f),
            style = Stroke(1.5.dp.toPx()),
        )
    }
}

/**
 * Kemunculan halus satu elemen sambutan: memudar sambil naik sedikit dan
 * membesar dari [fromScale]. Tata letak tidak berubah selama animasi, jadi
 * tidak ada lompatan posisi dan tombol di luar area ini tetap bisa diketuk.
 */
@Composable
private fun Modifier.welcomeEntrance(
    entered: Boolean,
    motionEnabled: Boolean,
    delayMillis: Int,
    durationMillis: Int = 520,
    fromScale: Float = 1f,
    riseDp: Float = 14f,
): Modifier {
    val progress by animateFloatAsState(
        targetValue = if (entered || !motionEnabled) 1f else 0f,
        animationSpec =
            tween(
                durationMillis = if (motionEnabled) durationMillis else 0,
                delayMillis = if (motionEnabled) delayMillis else 0,
            ),
        label = "welcomeEntrance",
    )
    val risePx = with(LocalDensity.current) { riseDp.dp.toPx() }
    return graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * risePx
        val scale = fromScale + (1f - fromScale) * progress
        scaleX = scale
        scaleY = scale
    }
}
