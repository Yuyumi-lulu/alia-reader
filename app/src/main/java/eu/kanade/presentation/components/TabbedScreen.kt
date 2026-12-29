package eu.kanade.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import tachiyomi.presentation.core.components.backdrop.backdrops.layerBackdrop
import tachiyomi.presentation.core.components.backdrop.backdrops.rememberLayerBackdrop
import tachiyomi.presentation.core.components.material.LocalTopBarLayerBackdrop
import tachiyomi.presentation.core.components.material.ProgressiveBlurDirection
import tachiyomi.presentation.core.components.material.ProgressiveEdgeBlurOverlay
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.isLiquidGlassBlurSupported
import tachiyomi.presentation.core.components.material.resolveTopProgressiveBlurHeightDp
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.LocalLiquidGlassEnabled
import tachiyomi.presentation.core.theme.LocalReduceMotion

@Composable
fun TabbedScreen(
    titleRes: StringResource,
    tabs: List<TabContent>,
    state: PagerState = rememberPagerState { tabs.size },
    searchQuery: String? = null,
    onChangeSearchQuery: (String?) -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val backgroundColor = MaterialTheme.colorScheme.background
    val isLightSurface = backgroundColor.luminance() > 0.5f
    var pillHeightPx by remember { mutableIntStateOf(0) }

    val pagerBackdropDraw: ContentDrawScope.() -> Unit = remember(backgroundColor) {
        {
            drawRect(backgroundColor)
            drawContent()
        }
    }
    val pagerBackdrop = rememberLayerBackdrop(onDraw = pagerBackdropDraw)
    val useGlassBackdrop = glassEnabled && isLiquidGlassBlurSupported()
    val activeBackdrop = if (useGlassBackdrop) pagerBackdrop else null

    Scaffold(
        enableTopProgressiveBlur = false,
        topBar = { scrollBehavior ->
            val tab = tabs[state.currentPage]
            val searchEnabled = tab.searchEnabled

            CompositionLocalProvider(LocalTopBarLayerBackdrop provides activeBackdrop) {
                SearchToolbar(
                    titleContent = { AppBarTitle(stringResource(titleRes), prominent = true) },
                    prominentTitle = true,
                    searchEnabled = searchEnabled,
                    searchQuery = if (searchEnabled) searchQuery else null,
                    onChangeSearchQuery = onChangeSearchQuery,
                    actions = { AppBarActions(tab.actions) },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()
        val startPadding = contentPadding.calculateStartPadding(layoutDirection)
        val endPadding = contentPadding.calculateEndPadding(layoutDirection)
        val pillHeightDp = with(density) { pillHeightPx.toDp() }
        val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val topBlurHeightDp = resolveTopProgressiveBlurHeightDp(
            topBarHeightDp = topPadding + pillHeightDp,
            statusBarTopDp = statusBarTopDp,
            featherDp = BrowseTopBlurFeather,
        )

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useGlassBackdrop) Modifier.layerBackdrop(pagerBackdrop) else Modifier),
            ) {
                HorizontalPager(
                    modifier = Modifier.fillMaxSize(),
                    state = state,
                    verticalAlignment = Alignment.Top,
                ) { page ->
                    tabs[page].content(
                        PaddingValues(
                            start = startPadding,
                            top = topPadding + pillHeightDp,
                            end = endPadding,
                            bottom = contentPadding.calculateBottomPadding(),
                        ),
                        snackbarHostState,
                    )
                }
            }

            if (glassEnabled) {
                ProgressiveEdgeBlurOverlay(
                    backdrop = activeBackdrop,
                    enabled = true,
                    direction = ProgressiveBlurDirection.TopToBottom,
                    isLightSurface = isLightSurface,
                    fadeBaseColor = backgroundColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(topBlurHeightDp),
                )
            }

            FloatingTabPillBar(
                tabs = tabs,
                pagerState = state,
                glassBlurEnabled = glassEnabled,
                reduceMotion = reduceMotion,
                backdrop = activeBackdrop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding, start = startPadding, end = endPadding)
                    .onSizeChanged { pillHeightPx = it.height },
            )
        }
    }
}

private val BrowseTopBlurFeather = 16.dp

data class TabContent(
    val titleRes: StringResource,
    val badgeNumber: Int? = null,
    val searchEnabled: Boolean = false,
    val actions: List<AppBar.AppBarAction> = listOf(),
    val content: @Composable (contentPadding: PaddingValues, snackbarHostState: SnackbarHostState) -> Unit,
)
