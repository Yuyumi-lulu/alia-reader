package eu.kanade.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.components.backdrop.Backdrop
import tachiyomi.presentation.core.components.backdrop.BackdropEffectScope
import tachiyomi.presentation.core.components.backdrop.backdrops.layerBackdrop
import tachiyomi.presentation.core.components.backdrop.backdrops.rememberCombinedBackdrop
import tachiyomi.presentation.core.components.backdrop.backdrops.rememberLayerBackdrop
import tachiyomi.presentation.core.components.backdrop.drawBackdrop
import tachiyomi.presentation.core.components.backdrop.effects.lens
import tachiyomi.presentation.core.components.backdrop.highlight.Highlight
import tachiyomi.presentation.core.components.backdrop.isRuntimeShaderSupported
import tachiyomi.presentation.core.components.backdrop.shadow.Shadow
import tachiyomi.presentation.core.components.material.aliaLiquidGlass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.AliaGlassTokens
import kotlin.math.abs

internal fun resolvePagerScrollOffsetPx(
    currentPage: Int,
    currentPageOffsetFraction: Float,
    tabStepPx: Float,
    tabCount: Int,
): Float {
    if (tabCount <= 1 || tabStepPx <= 0f) return 0f
    val maxOffset = (tabCount - 1) * tabStepPx
    return ((currentPage + currentPageOffsetFraction) * tabStepPx).coerceIn(0f, maxOffset)
}

private data class PagerSyncState(
    val page: Int,
    val offsetFraction: Float,
    val isScrolling: Boolean,
)

private class PillDragControl(
    var active: Boolean = false,
    var settleJob: Job? = null,
)

/**
 * Floating compact text-only capsule tab bar backed by real AGSL liquid glass refraction
 * (API 33+), blur (API 31-32), horizontal scrub gestures, and smooth pager sync.
 */
@Composable
fun FloatingTabPillBar(
    tabs: List<TabContent>,
    pagerState: PagerState,
    glassBlurEnabled: Boolean,
    reduceMotion: Boolean,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return

    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val fallbackColor = AliaGlassTokens.fallbackSurfaceColor(isLightSurface)
    val indicatorColor = if (isLightSurface) {
        Color.White.copy(alpha = 0.50f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    val activeContentColor = if (isLightSurface) Color.Black else Color.White
    val inactiveContentColor = activeContentColor.copy(alpha = 0.62f)

    val gapPx = with(density) { TAB_GAP.toPx() }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }

    val tabWidthPx = calculateTabWidthPx(rowSize.width, tabs.size, gapPx)
    val tabStepPx = calculateTabStepPx(rowSize.width, tabs.size, gapPx)
    val maxOffsetPx = (tabs.lastIndex * tabStepPx).coerceAtLeast(0f)
    val currentTabStepPx by rememberUpdatedState(tabStepPx)
    val currentTabCount by rememberUpdatedState(tabs.size)
    val currentIsRtl by rememberUpdatedState(isRtl)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)
    val currentPagerState by rememberUpdatedState(pagerState)

    // Kept in plain holders and Animatables read only in graphicsLayer/draw lambdas to avoid recomposition.
    val offsetAnim = remember { Animatable(0f) }
    val liftAnim = remember { Animatable(0f) }
    val dragControl = remember { PillDragControl() }
    val hasInitializedOffset = remember { mutableStateOf(false) }

    val barGlassBackdrop = rememberLayerBackdrop()
    val tabsBackdrop = rememberLayerBackdrop()
    val useRefractivePill = glassBlurEnabled && isRuntimeShaderSupported() && backdrop != null && !reduceMotion
    val pillExportEnabled = remember(liftAnim) { { liftAnim.value > LIFT_VISIBILITY_THRESHOLD } }

    LaunchedEffect(pagerState, tabStepPx, tabs.size, reduceMotion) {
        if (tabStepPx <= 0f) return@LaunchedEffect
        snapshotFlow {
            PagerSyncState(
                page = pagerState.currentPage,
                offsetFraction = pagerState.currentPageOffsetFraction,
                isScrolling = pagerState.isScrollInProgress,
            )
        }.collectLatest { snapshot ->
            if (dragControl.active) return@collectLatest
            val target = resolvePagerScrollOffsetPx(
                currentPage = snapshot.page,
                currentPageOffsetFraction = snapshot.offsetFraction,
                tabStepPx = tabStepPx,
                tabCount = tabs.size,
            )
            if (!hasInitializedOffset.value || reduceMotion) {
                offsetAnim.snapTo(target)
                liftAnim.snapTo(0f)
                hasInitializedOffset.value = true
                return@collectLatest
            }
            if (snapshot.isScrolling) {
                val deltaPx = abs(offsetAnim.value - target)
                offsetAnim.snapTo(target)
                if ((abs(snapshot.offsetFraction) > 0.02f || deltaPx > 2f) && liftAnim.targetValue < 0.5f) {
                    launch { liftAnim.animateTo(1f, LiftSpring) }
                }
            } else {
                if (abs(offsetAnim.value - target) > 0.5f) {
                    launch { offsetAnim.animateTo(target, IndicatorSpring) }
                }
                if (liftAnim.targetValue > 0.01f || liftAnim.value > LIFT_VISIBILITY_THRESHOLD) {
                    launch { liftAnim.animateTo(0f, LiftSpring) }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PILL_HORIZONTAL_MARGIN)
            .padding(top = PILL_TOP_MARGIN, bottom = PILL_BOTTOM_MARGIN),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = PILL_MAX_WIDTH)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aliaLiquidGlass(
                        backdrop = backdrop,
                        shape = pillShape,
                        glassEnabled = glassBlurEnabled,
                        isLightSurface = isLightSurface,
                        fallbackColor = fallbackColor,
                        exportedBackdrop = if (useRefractivePill) barGlassBackdrop else null,
                        exportEnabled = pillExportEnabled,
                    )
                    .padding(PILL_INNER_PADDING)
                    .pointerInput(Unit) {
                        var dragStartIndex = 0
                        var dragAccumulated = 0f
                        var lastHapticIndex = 0
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragControl.settleJob?.cancel()
                                dragControl.active = true
                                dragStartIndex = currentPagerState.currentPage
                                dragAccumulated = 0f
                                lastHapticIndex = dragStartIndex
                                if (!currentReduceMotion) {
                                    scope.launch { liftAnim.animateTo(1f, LiftSpring) }
                                }
                            },
                            onDragCancel = {
                                val step = currentTabStepPx
                                val settleTarget = (currentPagerState.currentPage * step)
                                    .coerceIn(0f, (currentTabCount - 1) * step)
                                dragControl.settleJob = scope.launch {
                                    try {
                                        if (currentReduceMotion) {
                                            offsetAnim.snapTo(settleTarget)
                                            liftAnim.snapTo(0f)
                                        } else {
                                            val offsetJob = launch {
                                                offsetAnim.animateTo(settleTarget, IndicatorSpring)
                                            }
                                            val liftJob = launch { liftAnim.animateTo(0f, LiftSpring) }
                                            offsetJob.join()
                                            liftJob.join()
                                        }
                                    } finally {
                                        dragControl.active = false
                                    }
                                }
                            },
                            onDragEnd = {
                                val step = currentTabStepPx
                                val resolved = resolveDraggedTabIndex(
                                    startIndex = dragStartIndex,
                                    dragOffsetPx = dragAccumulated,
                                    tabStepPx = step,
                                    tabCount = currentTabCount,
                                )
                                dragAccumulated = 0f
                                val settleTarget = (resolved * step)
                                    .coerceIn(0f, (currentTabCount - 1) * step)
                                dragControl.settleJob = scope.launch {
                                    try {
                                        if (currentReduceMotion) {
                                            offsetAnim.snapTo(settleTarget)
                                            liftAnim.snapTo(0f)
                                            currentPagerState.scrollToPage(resolved)
                                        } else {
                                            val offsetJob = launch {
                                                offsetAnim.animateTo(settleTarget, IndicatorSpring)
                                            }
                                            val pageJob = launch {
                                                currentPagerState.animateScrollToPage(resolved)
                                            }
                                            offsetJob.join()
                                            pageJob.join()
                                            liftAnim.animateTo(0f, LiftSpring)
                                        }
                                    } finally {
                                        dragControl.active = false
                                    }
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val step = currentTabStepPx
                                if (step <= 0f) return@detectHorizontalDragGestures
                                val logicalDelta = if (currentIsRtl) -dragAmount else dragAmount
                                dragAccumulated = (dragAccumulated + logicalDelta).coerceIn(
                                    (0 - dragStartIndex) * step,
                                    (currentTabCount - 1 - dragStartIndex) * step,
                                )
                                val newOffset = (dragStartIndex * step + dragAccumulated)
                                    .coerceIn(0f, (currentTabCount - 1) * step)
                                scope.launch { offsetAnim.snapTo(newOffset) }
                                val hovered = resolveDraggedTabIndex(
                                    startIndex = dragStartIndex,
                                    dragOffsetPx = dragAccumulated,
                                    tabStepPx = step,
                                    tabCount = currentTabCount,
                                )
                                if (hovered != lastHapticIndex) {
                                    lastHapticIndex = hovered
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                        )
                    },
            ) {
                if (tabWidthPx > 0f && rowSize.height > 0) {
                    Box(
                        modifier = Modifier
                            .width(with(density) { tabWidthPx.toDp() })
                            .height(with(density) { rowSize.height.toDp() })
                            .graphicsLayer {
                                val direction = if (isRtl) -1f else 1f
                                val currentOffset = offsetAnim.value.coerceIn(0f, maxOffsetPx)
                                val velocityLag = if (!reduceMotion && tabStepPx > 0f) {
                                    (abs(offsetAnim.velocity) / (tabStepPx * VELOCITY_LAG_DIVISOR))
                                        .coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                translationX = direction * currentOffset
                                scaleX = 1f + STRETCH_FACTOR * velocityLag
                                scaleY = 1f - STRETCH_FACTOR * SQUASH_RATIO * velocityLag
                                alpha = if (useRefractivePill) {
                                    (1f - liftAnim.value).coerceIn(0f, 1f)
                                } else {
                                    1f
                                }
                            }
                            .background(color = indicatorColor, shape = pillShape),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { rowSize = it }
                        .then(if (useRefractivePill) Modifier.layerBackdrop(tabsBackdrop) else Modifier)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(TAB_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = index == pagerState.currentPage
                        val tint = if (selected) activeContentColor else inactiveContentColor

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(pillShape)
                                .selectable(
                                    selected = selected,
                                    role = Role.Tab,
                                    onClick = {
                                        if (pagerState.currentPage != index) {
                                            scope.launch {
                                                if (reduceMotion) {
                                                    pagerState.scrollToPage(index)
                                                } else {
                                                    pagerState.animateScrollToPage(index)
                                                }
                                            }
                                        }
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(tab.titleRes),
                                color = tint,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val badge = tab.badgeNumber
                            if (badge != null && badge > 0) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = pillShape,
                                        )
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = badge.toString(),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 12.sp,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (useRefractivePill && tabWidthPx > 0f && rowSize.height > 0) {
                // Keep mounted so GraphicsLayers and AGSL shaders stay warm across interactions.
                val pillBackdrop = rememberCombinedBackdrop(barGlassBackdrop, tabsBackdrop)
                val pillShapeProvider = remember(pillShape) { { pillShape } }
                val pillEffects: BackdropEffectScope.() -> Unit = remember {
                    {
                        lens(
                            refractionHeight = LENS_HEIGHT.toPx(),
                            refractionAmount = LENS_AMOUNT.toPx(),
                            chromaticAberration = true,
                        )
                    }
                }
                val pillHighlight = remember { { Highlight.Default } }
                val pillShadow = remember {
                    {
                        Shadow(
                            radius = 12.dp,
                            offset = DpOffset(0.dp, 2.dp),
                            color = Color.Black.copy(alpha = 0.28f),
                        )
                    }
                }
                val pillSurface: DrawScope.() -> Unit = remember {
                    { drawRect(color = Color.White.copy(alpha = 0.05f)) }
                }
                val pillEnabled = remember(liftAnim) { { liftAnim.value > LIFT_VISIBILITY_THRESHOLD } }
                val pillLayerBlock: GraphicsLayerScope.() -> Unit = remember(
                    offsetAnim,
                    liftAnim,
                    maxOffsetPx,
                    tabStepPx,
                    isRtl,
                ) {
                    {
                        val lift = liftAnim.value
                        alpha = lift.coerceIn(0f, 1f)
                        if (lift > LIFT_VISIBILITY_THRESHOLD) {
                            val direction = if (isRtl) -1f else 1f
                            val currentOffset = offsetAnim.value.coerceIn(0f, maxOffsetPx)
                            val velocityLag = if (tabStepPx > 0f) {
                                (abs(offsetAnim.velocity) / (tabStepPx * VELOCITY_LAG_DIVISOR))
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            translationX = direction * currentOffset
                            val liftScale = lerp(1f, LIFT_INFLATION, lift)
                            scaleX = liftScale * (1f + STRETCH_FACTOR * velocityLag)
                            scaleY = liftScale * (1f - STRETCH_FACTOR * SQUASH_RATIO * velocityLag)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(PILL_INNER_PADDING)
                        .width(with(density) { tabWidthPx.toDp() })
                        .height(with(density) { rowSize.height.toDp() })
                        .drawBackdrop(
                            backdrop = pillBackdrop,
                            shape = pillShapeProvider,
                            effects = pillEffects,
                            highlight = pillHighlight,
                            shadow = pillShadow,
                            innerShadow = null,
                            layerBlock = pillLayerBlock,
                            onDrawSurface = pillSurface,
                            enabled = pillEnabled,
                        ),
                )
            }
        }
    }
}

private val IndicatorSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 320f)
private val LiftSpring = spring<Float>(dampingRatio = 0.75f, stiffness = 360f)
private val LENS_HEIGHT = 10.dp
private val LENS_AMOUNT = 14.dp
private const val LIFT_INFLATION = 1.10f
private const val LIFT_VISIBILITY_THRESHOLD = 0.005f
private const val VELOCITY_LAG_DIVISOR = 10f
private val PILL_HORIZONTAL_MARGIN = 16.dp
private val PILL_TOP_MARGIN = 4.dp
private val PILL_BOTTOM_MARGIN = 8.dp
private val PILL_MAX_WIDTH = 520.dp
private val PILL_INNER_PADDING = 4.dp
private val TAB_GAP = 4.dp
private const val STRETCH_FACTOR = 0.14f
private const val SQUASH_RATIO = 0.45f
