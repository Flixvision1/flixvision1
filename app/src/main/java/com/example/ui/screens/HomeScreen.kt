package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalAppStrings
import com.example.model.MediaItem
import com.example.model.UiState
import com.example.model.UserPreferences
import com.example.ui.components.ErrorRetryView
import com.example.ui.components.FloatingHomeHeader
import com.example.ui.components.HeroBannerCarousel
import com.example.ui.components.MediaCarouselRow
import com.example.ui.components.SolidBlackLoadingOverlay
import com.example.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    preferences: UserPreferences,
    onMediaClick: (MediaItem) -> Unit,
    onWatchNowClick: (MediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    refreshSignal: Int = 0,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val activeProfile = preferences.activeProfile
    var pendingTopReset by remember { mutableStateOf(false) }

    val onPullRefresh = remember(viewModel) {
        {
            pendingTopReset = true
            viewModel.loadFeed(isRefresh = true, showCenteredRing = true)
        }
    }
    val onRetry = remember(viewModel) {
        { viewModel.loadFeed(isRefresh = false, showCenteredRing = true) }
    }

    // Consume refresh signal once (tracked inside HomeViewModel so Back never re-refreshes).
    // Stops any active fling and snaps silently to (0, 0) behind the pure black overlay.
    LaunchedEffect(refreshSignal) {
        if (viewModel.consumeRefreshSignal(refreshSignal)) {
            pendingTopReset = true
            if (!state.showRefreshRing && state.feedState !is UiState.Loading) {
                viewModel.loadFeed(isRefresh = true, showCenteredRing = true)
            }
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.scrollToItem(0, 0)
            }
        }
    }

    val showBlackOverlay = state.feedState is UiState.Loading || state.showRefreshRing

    // Guarantee screen sits cleanly at the very top (0, 0) as the refresh overlay fades out
    LaunchedEffect(showBlackOverlay) {
        if (!showBlackOverlay && pendingTopReset) {
            pendingTopReset = false
            if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
                listState.scrollToItem(0, 0)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("home_screen")
    ) {
        when (val feed = state.feedState) {
            is UiState.Loading -> {
                Spacer(modifier = Modifier.fillMaxSize())
            }

            is UiState.Error -> {
                ErrorRetryView(
                    error = feed.error,
                    onRetry = onRetry
                )
            }

            is UiState.Success -> {
                val data = feed.data
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = onPullRefresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp + bottomClearance),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (data.heroItems.isNotEmpty()) {
                            item(key = "hero_banner", contentType = "hero") {
                                val handleHeroWatchNow = remember(state.recentlyWatched, onWatchNowClick) {
                                    { heroItem: MediaItem ->
                                        val saved = state.recentlyWatched.firstOrNull { it.uniqueKey == heroItem.uniqueKey }
                                        val enriched = if (saved != null) {
                                            heroItem.copy(
                                                progressFraction = saved.progressFraction,
                                                lastPositionMs = saved.lastPositionMs,
                                                durationMs = saved.durationMs,
                                                lastSeasonNumber = saved.lastSeasonNumber,
                                                lastEpisodeNumber = saved.lastEpisodeNumber
                                            )
                                        } else heroItem
                                        onWatchNowClick(enriched)
                                    }
                                }
                                HeroBannerCarousel(
                                    items = data.heroItems,
                                    onWatchNow = handleHeroWatchNow,
                                    onItemClick = onMediaClick
                                )
                            }
                        }

                        if (state.recentlyWatched.isNotEmpty()) {
                            item(key = "recently_watched", contentType = "carousel") {
                                MediaCarouselRow(
                                    title = strings.recentlyWatched,
                                    items = state.recentlyWatched,
                                    favoriteKeys = state.favoriteKeys,
                                    showProgress = true,
                                    onItemClick = onMediaClick
                                )
                            }
                        }

                        if (state.favoriteMovies.isNotEmpty()) {
                            item(key = "favorite_movies", contentType = "carousel") {
                                MediaCarouselRow(
                                    title = strings.favoriteMovies,
                                    items = state.favoriteMovies,
                                    favoriteKeys = state.favoriteKeys,
                                    onItemClick = onMediaClick
                                )
                            }
                        }

                        if (state.favoriteTvShows.isNotEmpty()) {
                            item(key = "favorite_tv", contentType = "carousel") {
                                MediaCarouselRow(
                                    title = strings.favoriteTvShows,
                                    items = state.favoriteTvShows,
                                    favoriteKeys = state.favoriteKeys,
                                    onItemClick = onMediaClick
                                )
                            }
                        }

                        items(
                            items = data.rows,
                            key = { it.category.name },
                            contentType = { "carousel" }
                        ) { row ->
                            MediaCarouselRow(
                                title = strings.rowTitle(row.category),
                                items = row.items,
                                favoriteKeys = state.favoriteKeys,
                                onItemClick = onMediaClick
                            )
                        }

                        item(key = "bottom_spacer", contentType = "spacer") {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }

        // Pure transparent floating TMDB mark + profile chip + Search icon (zero dark top bar)
        FloatingHomeHeader(
            profileName = activeProfile.name,
            profileColor = activeProfile.colorOption.color,
            onProfileClick = onProfileClick,
            onSearchClick = onSearchClick,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Solid pure black (#000000) loading & refresh overlay showing ONLY the spinning ring
        SolidBlackLoadingOverlay(
            visible = showBlackOverlay,
            ringTestTag = "home_loading_ring",
            bottomClearance = bottomClearance
        )
    }
}
