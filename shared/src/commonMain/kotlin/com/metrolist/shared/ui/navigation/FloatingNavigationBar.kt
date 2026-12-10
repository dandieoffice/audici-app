/**
 * Audici Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.focusOutline
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

val LocalFloatingNavBar = compositionLocalOf { false }

private val DockHeight = 64.dp
private val IndicatorCorner = 16.dp

/**
 * Bilah navigasi Audici gaya Spotify: ikon dan tulisan langsung sejajar
 * selebar layar, tanpa pil melayang dan tanpa wadah pil, latar gradasi
 * gelap yang memudar ke atas supaya isi halaman melebur di belakangnya.
 * Tab aktif beda warna saja, font tidak tebal. Gestur geser di area tombol
 * tetap memindah tab mengikuti jari. Mini player menempel di atas bilah ini
 * lewat inset yang dilaporkan ke pemanggil.
 */
@Composable
internal fun <T> FloatingNavigation(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    navigationVisible: Boolean,
    separateKey: T?,
    itemModifier: @Composable (T) -> Modifier,
    onBarHeightChanged: (Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val motionEnabled = rememberNavigationMotion().enabled
    AnimatedVisibility(
        visible = navigationVisible,
        modifier = modifier,
        enter =
            if (motionEnabled) {
                slideInVertically(
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                    initialOffsetY = { it / 2 },
                ) + fadeIn()
            } else {
                EnterTransition.None
            },
        exit =
            if (motionEnabled) {
                slideOutVertically(
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                    targetOffsetY = { it / 2 },
                ) + fadeOut()
            } else {
                ExitTransition.None
            },
    ) {
        AudiciNavigationDock(
            items = items,
            selectedKey = selectedKey,
            onSelect = onSelect,
            floating = true,
            itemModifier = itemModifier,
            modifier =
                Modifier.onSizeChanged { size ->
                    onBarHeightChanged(with(density) { size.height.toDp() })
                },
        )
    }
}

@Composable
internal fun <T> AudiciNavigationDock(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    floating: Boolean,
    itemModifier: @Composable (T) -> Modifier,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val motionEnabled = rememberNavigationMotion().enabled
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }
    val surface = MaterialTheme.colorScheme.surface
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                surface.copy(alpha = 0f),
                                surface.copy(alpha = 0.72f),
                                surface.copy(alpha = 0.96f),
                                surface,
                            ),
                    ),
                ).windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
                .padding(top = 10.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(DockHeight)) {
                val slotWidth = if (items.isEmpty()) 0.dp else maxWidth / items.size
                val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val visualIndex =
                    if (selectedIndex < 0) {
                        -1
                    } else if (isRtl) {
                        items.lastIndex - selectedIndex
                    } else {
                        selectedIndex
                    }
                // Geser di area tombol navbar: tab dan halaman berpindah begitu
                // jari melewati tengah slot tetangga. Ketuk tetap jalan lewat
                // selectable tiap tab. Gestur hanya di bilah ini, jadi gulir
                // vertikal dan daftar horizontal halaman tidak bentrok.
                var dragOffsetPx by remember { mutableFloatStateOf(0f) }
                var dragging by remember { mutableStateOf(false) }
                val dragScope = rememberCoroutineScope()
                val snapAnimatable = remember { Animatable(0f) }
                val slotPx = with(LocalDensity.current) { slotWidth.toPx() }
                val currentVisualIndex by rememberUpdatedState(visualIndex)
                val currentItems by rememberUpdatedState(items)
                val currentOnSelect by rememberUpdatedState(onSelect)
                val currentSlotPx by rememberUpdatedState(slotPx)
                val currentMotionEnabled by rememberUpdatedState(motionEnabled)
                val snapDrag: () -> Unit = {
                    dragging = false
                    if (currentMotionEnabled && dragOffsetPx != 0f) {
                        val from = dragOffsetPx
                        dragScope.launch {
                            snapAnimatable.snapTo(from)
                            snapAnimatable.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f)) {
                                dragOffsetPx = value
                            }
                            dragOffsetPx = 0f
                        }
                    } else {
                        dragOffsetPx = 0f
                    }
                }
                val dragModifier =
                    if (items.size > 1 && selectedIndex >= 0) {
                        Modifier.pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    dragging = true
                                    dragScope.launch { snapAnimatable.stop() }
                                },
                                onDragEnd = snapDrag,
                                onDragCancel = snapDrag,
                            ) { change, dragAmount ->
                                change.consume()
                                val slot = currentSlotPx
                                val visual = currentVisualIndex
                                if (slot > 0f && visual >= 0) {
                                    val minDrag = -visual * slot
                                    val maxDrag = (currentItems.lastIndex - visual) * slot
                                    val nextDrag = (dragOffsetPx + dragAmount).coerceIn(minDrag, maxDrag)
                                    dragOffsetPx = nextDrag
                                    val nearestVisual =
                                        ((visual * slot + nextDrag) / slot)
                                            .roundToInt()
                                            .coerceIn(0, currentItems.lastIndex)
                                    if (nearestVisual != visual) {
                                        dragOffsetPx = nextDrag - (nearestVisual - visual) * slot
                                        val nearestIndex =
                                            if (isRtl) currentItems.lastIndex - nearestVisual else nearestVisual
                                        currentOnSelect(currentItems[nearestIndex].key)
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                Box(Modifier.fillMaxSize().then(dragModifier)) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEach { item ->
                        AudiciDockItem(
                            item = item,
                            selected = item.key == selectedKey,
                            motionEnabled = motionEnabled,
                            onClick = { onSelect(item.key) },
                            modifier = itemModifier(item.key).weight(1f),
                        )
                    }
                }
                }
        }
    }
}

@Composable
private fun <T> AudiciDockItem(
    item: AdaptiveNavigationItem<T>,
    selected: Boolean,
    motionEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
        label = "audiciDockItemContent",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motionEnabled) 0.92f else 1f,
        label = "audiciDockItemPress",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected && motionEnabled) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "audiciDockItemIcon",
    )
    Column(
        modifier =
            modifier
                .height(DockHeight)
                .clip(RoundedCornerShape(IndicatorCorner))
                .focusOutline(RoundedCornerShape(IndicatorCorner))
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab,
                    interactionSource = interactionSource,
                    indication = ripple(),
                ).graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = null,
            tint = contentColor,
            modifier =
                Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
        )
        Text(
            text = item.label,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp),
        )
    }
}
