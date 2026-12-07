package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalAppStrings
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.ui.components.ErrorRetryView
import com.example.ui.components.PosterCard
import com.example.ui.components.SmoothSpinningRing
import com.example.ui.components.SolidBlackLoadingOverlay
import com.example.ui.theme.PureWhite
import com.example.viewmodel.CatalogViewModel

private val FloatingSearchHaloColors = listOf(
    Color.Black.copy(alpha = 0.44f),
    Color.Black.copy(alpha = 0.16f),
    Color.Transparent
)

/**
 * Full-bleed 3-column infinite-scrolling poster grid for Movies & TV Shows tabs matching the
 * clean native reference screenshots:
 * - Zero top black void or dedicated header strip: posters start tightly right below the status bar
 * - Transparent floating Search icon anchored cleanly at top-end with soft radial legibility shadow
 * - Crisp 3-column grid on handheld screens (adaptive on tablets/foldables) with exact decode sizing
 * - Solid pure black (#000000) refresh overlay showing ONLY the spinning ring; scroll resets
 *   silently to (0, 0) behind the black overlay with guaranteed top positioning on reveal
 * - ViewModel-tracked signal consumption so pressing Back from DetailScreen never re-refreshes
 */
@Composable
fun CatalogScreen(
    mediaType: MediaType,
    viewModel: CatalogViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onSearchClick: () -> Unit,
    refreshSignal: Int = 0,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var pendingTopReset by remember { mutableStateOf(false) }

    val onRetry = remember(viewModel) { { viewModel.loadInitial() } }

    // Lazy initial load if opened directly via state restoration without a tab tap
    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    // Trigger refresh if not already active and smoothly scroll grid back to top on tab re-tap
    LaunchedEffect(refreshSignal) {
        if (viewModel.consumeRefreshSignal(refreshSignal)) {
            pendingTopReset = true
            if (!state.isRefreshing && !state.isLoadingInitial) {
                viewModel.refreshWithIndicator()
            }
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
                gridState.animateScrollToItem(0, 0)
            }
        }
    }

    val showBlackOverlay = state.isLoadingInitial || state.isRefreshing

    // Ensure revealed grid sits squarely at the very top (0, 0) once refresh completes
    LaunchedEffect(showBlackOverlay) {
        if (!showBlackOverlay && pendingTopReset) {
            pendingTopReset = false
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
                gridState.scrollToItem(0, 0)
            }
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 9
        }
    }

    LaunchedEffect(shouldLoadMore, state.items.size) {
        if (shouldLoadMore) {
            viewModel.loadNextPage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("catalog_screen_${mediaType.apiValue}")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxWidth < 600.dp
            val columns = remember(isCompact) {
                if (isCompact) GridCells.Fixed(3)
                else GridCells.Adaptive(minSize = 118.dp)
            }
            val cardDecodeWidth = remember(maxWidth, isCompact) {
                if (isCompact) ((maxWidth - 38.dp) / 3f).coerceAtLeast(96.dp)
                else 132.dp
            }

            when {
                state.error != null && state.items.isEmpty() && !showBlackOverlay -> {
                    ErrorRetryView(
                        error = state.error!!,
                        onRetry = onRetry
                    )
                }

                state.items.isNotEmpty() -> {
                    LazyVerticalGrid(
                        columns = columns,
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = statusBarTop + 4.dp,
                            bottom = 24.dp + bottomClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = state.items,
                            key = { it.uniqueKey },
                            contentType = { "poster_card" }
                        ) { media ->
                            val onItemClick = remember(media.uniqueKey, onMediaClick) { { onMediaClick(media) } }
                            PosterCard(
                                item = media,
                                isFavorite = media.uniqueKey in state.favoriteKeys,
                                decodeWidthDp = cardDecodeWidth,
                                onClick = onItemClick
                            )
                        }

                        if (state.isLoadingMore) {
                            item(
                                key = "catalog_loading_footer_${mediaType.apiValue}",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "loading_footer"
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SmoothSpinningRing(
                                        size = 28.dp,
                                        strokeWidth = 2.6.dp
                                    )
                                }
                            }
                        } else {
                            item(
                                key = "catalog_spacer_footer_${mediaType.apiValue}",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "spacer_footer"
                            ) {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }

        // Pure transparent floating Search icon anchored cleanly over the top-end corner
        // (matches the native reference layout with zero black bar or top void)
        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 2.dp, end = 6.dp)
                .size(48.dp)
                .drawWithCache {
                    val radius = size.minDimension * 0.50f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val haloBrush = Brush.radialGradient(
                        colors = FloatingSearchHaloColors,
                        center = center,
                        radius = radius
                    )
                    onDrawBehind {
                        drawCircle(brush = haloBrush, radius = radius, center = center)
                    }
                }
                .testTag("catalog_search_button_${mediaType.apiValue}")
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = strings.search,
                tint = PureWhite,
                modifier = Modifier.size(26.dp)
            )
        }

        // Solid pure black (#000000) loading & refresh overlay showing ONLY the spinning ring
        SolidBlackLoadingOverlay(
            visible = showBlackOverlay,
            ringTestTag = "catalog_loading_ring_${mediaType.apiValue}",
            bottomClearance = bottomClearance
        )
    }
}
