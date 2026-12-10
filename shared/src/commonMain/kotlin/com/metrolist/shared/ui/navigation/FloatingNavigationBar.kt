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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private val DockHeight = 68.dp
private val DockCorner = 30.dp
private val DockShadow = 12.dp
private val IndicatorCorner = 22.dp
private val IndicatorInset = 5.dp

/**
 * Bilah navigasi khas Audici: satu dock melayang selebar layar berisi semua
 * tab sejajar, ikon garis di atas label, dan pil hijau yang bergeser mengikuti
 * tab aktif. Tidak ada lagi tombol cari lingkaran terpisah seperti tata letak
 * lama. Mode rata (floating = false) memakai dock yang sama tanpa margin dan
 * bayangan, untuk pengguna yang mematikan navigasi melayang di pengaturan.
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
    val shape = if (floating) RoundedCornerShape(DockCorner) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
                .padding(
                    start = if (floating) 16.dp else 0.dp,
                    end = if (floating) 16.dp else 0.dp,
                    top = if (floating) 8.dp else 0.dp,
                    bottom = if (floating) 10.dp else 0.dp,
                ),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(DockHeight)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        shape = shape,
                    ),
            shape = shape,
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = if (floating) DockShadow else 0.dp,
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = IndicatorInset)) {
                val slotWidth = if (items.isEmpty()) 0.dp else maxWidth / items.size
                val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                // Indeks visual pil: di RTL urutan tab terbalik di layar.
                val visualIndex =
                    if (selectedIndex < 0) {
                        -1
                    } else if (isRtl) {
                        items.lastIndex - selectedIndex
                    } else {
                        selectedIndex
                    }
                // Geser di area tombol navbar: pil mengikuti jari, tab dan
                // halaman berpindah begitu pil melewati tengah slot tetangga,
                // lalu pil snap rapi saat jari dilepas. Ketuk tetap jalan
                // lewat selectable tiap tab. Gestur hanya di dock, jadi
                // gulir vertikal dan daftar horizontal halaman tidak bentrok.
                val dragOffsetPx = remember { Animatable(0f) }
                var dragging by remember { mutableStateOf(false) }
                val dragScope = rememberCoroutineScope()
                val slotPx = with(LocalDensity.current) { slotWidth.toPx() }
                val currentVisualIndex by rememberUpdatedState(visualIndex)
                val currentItems by rememberUpdatedState(items)
                val currentOnSelect by rememberUpdatedState(onSelect)
                val currentSlotPx by rememberUpdatedState(slotPx)
                val currentMotionEnabled by rememberUpdatedState(motionEnabled)
                val snapDrag: () -> Unit = {
                    dragging = false
                    dragScope.launch {
                        if (currentMotionEnabled) {
                            dragOffsetPx.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 420f))
                        } else {
                            dragOffsetPx.snapTo(0f)
                        }
                    }
                }
                val dragModifier =
                    if (items.size > 1 && selectedIndex >= 0) {
                        Modifier.pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    dragging = true
                                    dragScope.launch { dragOffsetPx.stop() }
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
                                    val nextDrag = (dragOffsetPx.value + dragAmount).coerceIn(minDrag, maxDrag)
                                    dragScope.launch { dragOffsetPx.snapTo(nextDrag) }
                                    val nearestVisual =
                                        ((visual * slot + nextDrag) / slot)
                                            .roundToInt()
                                            .coerceIn(0, currentItems.lastIndex)
                                    if (nearestVisual != visual) {
                                        // Jaga pil tetap di bawah jari sesudah tab berganti.
                                        val adjusted = nextDrag - (nearestVisual - visual) * slot
                                        dragScope.launch { dragOffsetPx.snapTo(adjusted) }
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
                if (selectedIndex >= 0 && slotWidth > 0.dp) {
                    val animatedBaseOffset by animateDpAsState(
                        targetValue = slotWidth * visualIndex,
                        animationSpec =
                            if (motionEnabled) {
                                spring(dampingRatio = 0.78f, stiffness = 420f)
                            } else {
                                spring(dampingRatio = 1f, stiffness = 100_000f)
                            },
                        label = "audiciDockIndicator",
                    )
                    val dragOffsetDp = with(LocalDensity.current) { dragOffsetPx.value.toDp() }
                    val indicatorOffset =
                        if (dragging) {
                            slotWidth * visualIndex + dragOffsetDp
                        } else {
                            animatedBaseOffset + dragOffsetDp
                        }
                    Box(
                        Modifier
                            .offset(x = indicatorOffset)
                            .padding(vertical = IndicatorInset)
                            .width(slotWidth)
                            .height(DockHeight - IndicatorInset * 2)
                            .clip(RoundedCornerShape(IndicatorCorner))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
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
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "audiciDockItemContent",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motionEnabled) 0.92f else 1f,
        label = "audiciDockItemPress",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected && motionEnabled) 1.1f else 1f,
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
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp),
        )
    }
}
