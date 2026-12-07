package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalAppStrings
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PosterCard
import com.example.ui.components.SortFavoritesDialog
import com.example.viewmodel.WatchlistViewModel

/**
 * Favorites / Watchlist screen matching the reference screenshots:
 * - Full-bleed scrolling layout with zero sticky black top bar clipping posters on scroll
 * - Clean top bar with 3 end-aligned action icons: Reorder (SwapHoriz), Sort, and Search
 * - Grouped "Favorite movies" & "Favorite TV shows" sections in 3-column poster grids
 * - Dark #3E3E40 "Sort favorites" dialog with teal radio indicators
 * - Interactive manual reorder mode saving order directly to Room
 */
@Composable
fun WatchlistScreen(
    viewModel: WatchlistViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onSearchClick: () -> Unit,
    onExploreClick: () -> Unit,
    gentlePulseSignal: Int = 0,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var isGentlePulsing by remember { mutableStateOf(false) }
    val contentPulseAlpha = remember { Animatable(1f) }

    // Subtle, comfortable refresh pulse ONLY when re-tapping Favorites while already viewing it
    // (tracked inside WatchlistViewModel so pressing Back from Detail never re-triggers)
    LaunchedEffect(gentlePulseSignal) {
        if (viewModel.consumePulseSignal(gentlePulseSignal)) {
            isGentlePulsing = true
            contentPulseAlpha.animateTo(
                targetValue = 0.86f,
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
            )
            contentPulseAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
            isGentlePulsing = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("watchlist_screen")
    ) {
        if (state.isEmpty) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = bottomClearance)
            ) {
                FavoritesTopActionsRow(
                    isEmpty = true,
                    isReorderMode = state.isReorderMode,
                    onToggleReorder = viewModel::toggleReorderMode,
                    onOpenSort = viewModel::openSortDialog,
                    onSearchClick = onSearchClick,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                EmptyStateView(
                    icon = Icons.Filled.FavoriteBorder,
                    title = strings.favoritesEmptyTitle,
                    subtitle = strings.favoritesEmptySubtitle,
                    actionLabel = strings.browseMovies,
                    onAction = onExploreClick,
                    modifier = Modifier.graphicsLayer { alpha = contentPulseAlpha.value }
                )
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentPulseAlpha.value }
            ) {
                val isCompact = maxWidth < 600.dp
                val columns = remember(isCompact) {
                    if (isCompact) GridCells.Fixed(3)
                    else GridCells.Adaptive(minSize = 118.dp)
                }
                val cardDecodeWidth = remember(maxWidth, isCompact) {
                    if (isCompact) ((maxWidth - 38.dp) / 3f).coerceAtLeast(96.dp)
                    else 132.dp
                }
                LazyVerticalGrid(
                    columns = columns,
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = statusBarTop,
                        bottom = 28.dp + bottomClearance
                    ),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Scrolls naturally with the grid so posters are never hidden behind a top black bar
                    item(
                        key = "favorites_top_controls",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "top_action_row"
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            FavoritesTopActionsRow(
                                isEmpty = false,
                                isReorderMode = state.isReorderMode,
                                onToggleReorder = viewModel::toggleReorderMode,
                                onOpenSort = viewModel::openSortDialog,
                                onSearchClick = onSearchClick
                            )
                            AnimatedVisibility(visible = state.isReorderMode) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceVariant)
                                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.reorderModeHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::toggleReorderMode) {
                                        Text(
                                            text = strings.done,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.favoriteMovies.isNotEmpty()) {
                        item(
                            key = "header_fav_movies",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "section_header"
                        ) {
                            Text(
                                text = strings.favoriteMovies,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.onBackground,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }

                        itemsIndexed(
                            items = state.favoriteMovies,
                            key = { _, item -> item.uniqueKey },
                            contentType = { _, _ -> "poster_card" }
                        ) { index, movie ->
                            val onClick = remember(movie.uniqueKey, onMediaClick) { { onMediaClick(movie) } }
                            val onPrev = if (state.isReorderMode) {
                                remember(index, viewModel) { { viewModel.moveFavorite(MediaType.MOVIE, index, -1) } }
                            } else null
                            val onNext = if (state.isReorderMode) {
                                remember(index, viewModel) { { viewModel.moveFavorite(MediaType.MOVIE, index, 1) } }
                            } else null
                            PosterCard(
                                item = movie,
                                isFavorite = true,
                                decodeWidthDp = cardDecodeWidth,
                                reorderMode = state.isReorderMode,
                                canMoveBackward = index > 0,
                                canMoveForward = index < state.favoriteMovies.lastIndex,
                                onMoveBackward = onPrev,
                                onMoveForward = onNext,
                                onClick = onClick
                            )
                        }
                    }

                    if (state.favoriteTvShows.isNotEmpty()) {
                        item(
                            key = "header_fav_tv",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "section_header"
                        ) {
                            Column {
                                if (state.favoriteMovies.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                                Text(
                                    text = strings.favoriteTvShows,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = colors.onBackground,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }

                        itemsIndexed(
                            items = state.favoriteTvShows,
                            key = { _, item -> item.uniqueKey },
                            contentType = { _, _ -> "poster_card" }
                        ) { index, show ->
                            val onClick = remember(show.uniqueKey, onMediaClick) { { onMediaClick(show) } }
                            val onPrev = if (state.isReorderMode) {
                                remember(index, viewModel) { { viewModel.moveFavorite(MediaType.TV, index, -1) } }
                            } else null
                            val onNext = if (state.isReorderMode) {
                                remember(index, viewModel) { { viewModel.moveFavorite(MediaType.TV, index, 1) } }
                            } else null
                            PosterCard(
                                item = show,
                                isFavorite = true,
                                decodeWidthDp = cardDecodeWidth,
                                reorderMode = state.isReorderMode,
                                canMoveBackward = index > 0,
                                canMoveForward = index < state.favoriteTvShows.lastIndex,
                                onMoveBackward = onPrev,
                                onMoveForward = onNext,
                                onClick = onClick
                            )
                        }
                    }
                }
            }
        }

        // Ultra-subtle hairline shimmer only during gentle Favorites re-tap (completely transparent otherwise)
        AnimatedVisibility(
            visible = isGentlePulsing,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(250)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
        ) {
            LinearProgressIndicator(
                color = colors.onBackground.copy(alpha = 0.35f),
                trackColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .testTag("favorites_gentle_pulse")
            )
        }
    }

    if (state.showSortDialog) {
        SortFavoritesDialog(
            selectedOption = state.sortOption,
            onSelect = viewModel::selectSortOption,
            onDismiss = viewModel::dismissSortDialog
        )
    }
}

@Composable
private fun FavoritesTopActionsRow(
    isEmpty: Boolean,
    isReorderMode: Boolean,
    onToggleReorder: () -> Unit,
    onOpenSort: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleReorder,
            enabled = !isEmpty,
            modifier = Modifier
                .size(48.dp)
                .testTag("favorites_reorder_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SwapHoriz,
                contentDescription = strings.sortManualOrder,
                tint = when {
                    isReorderMode -> colors.primary
                    isEmpty -> colors.onSurfaceVariant.copy(alpha = 0.4f)
                    else -> colors.onSurfaceVariant
                },
                modifier = Modifier.size(24.dp)
            )
        }

        IconButton(
            onClick = onOpenSort,
            modifier = Modifier
                .size(48.dp)
                .testTag("favorites_sort_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = strings.sortFavoritesTitle,
                tint = colors.onBackground,
                modifier = Modifier.size(25.dp)
            )
        }

        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .size(48.dp)
                .testTag("favorites_search_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = strings.search,
                tint = colors.onBackground,
                modifier = Modifier.size(25.dp)
            )
        }
    }
}
