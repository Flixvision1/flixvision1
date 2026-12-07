package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.LocalAppStrings
import com.example.localization.localizedGenreName
import com.example.model.AppLanguage
import com.example.model.MediaItem
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorRetryView
import com.example.ui.components.GenreTileCard
import com.example.ui.components.PosterCard
import com.example.ui.components.SmoothSpinningRing
import com.example.ui.components.SolidBlackLoadingOverlay
import com.example.viewmodel.SearchViewModel

/**
 * Full-bleed Search & Category/Genre Discovery screen:
 * - Zero sticky black top bar: search header and line-flanked genre headers scroll naturally
 *   so genre tiles and posters glide smoothly edge-to-edge without clipping or hiding
 * - Single unified LazyVerticalGrid for idle & live text search so keyboard focus never drops
 * - Resets cleanly to fresh top (0, 0) whenever entered/re-entered from another section via
 *   [resetSignal], while preserving exact scroll & results when popping back from DetailScreen
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    language: AppLanguage,
    onMediaClick: (MediaItem) -> Unit,
    onNavigateBack: () -> Unit,
    resetSignal: Int = 0,
    bottomClearance: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isKurdish = language == AppLanguage.KURDISH_SORANI

    val isGenreCategoryMode = state.selectedGenre != null && state.query.isBlank()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveBottom = if (isGenreCategoryMode) navBarInsetBottom else bottomClearance

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) {
                viewModel.onQueryChange(spoken)
            }
        }
    }

    // System back clears active genre/query first before leaving Search screen
    BackHandler(enabled = state.isShowingResults) {
        viewModel.clearQuery()
    }

    val mainGridState = rememberLazyGridState()
    val genreGridState = rememberLazyGridState()

    // Reset both grids cleanly to (0, 0) on every fresh entry/re-entry into Search from another tab
    // (tracked inside SearchViewModel so returning from DetailScreen via Back preserves position!)
    LaunchedEffect(resetSignal) {
        if (viewModel.consumeResetSignal(resetSignal)) {
            keyboard?.hide()
            if (mainGridState.firstVisibleItemIndex > 0 || mainGridState.firstVisibleItemScrollOffset > 0) {
                mainGridState.scrollToItem(0, 0)
            }
            if (genreGridState.firstVisibleItemIndex > 0 || genreGridState.firstVisibleItemScrollOffset > 0) {
                genreGridState.scrollToItem(0, 0)
            }
        }
    }

    // Reset genre grid scroll ONLY when switching to a different genre (not on Back from Detail)
    var lastScrolledGenreKey by rememberSaveable { mutableStateOf<String?>(null) }
    val activeGenreKey = state.selectedGenre?.let { "${it.id}_${it.name}" }
    LaunchedEffect(activeGenreKey) {
        if (activeGenreKey != null && activeGenreKey != lastScrolledGenreKey) {
            lastScrolledGenreKey = activeGenreKey
            genreGridState.scrollToItem(0, 0)
        } else if (activeGenreKey == null) {
            lastScrolledGenreKey = null
        }
    }

    val shouldLoadMoreMain by remember {
        derivedStateOf {
            val info = mainGridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 1 && last >= total - 9
        }
    }
    val shouldLoadMoreGenre by remember {
        derivedStateOf {
            val info = genreGridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 1 && last >= total - 9
        }
    }

    LaunchedEffect(shouldLoadMoreMain, shouldLoadMoreGenre, state.results.size, isGenreCategoryMode) {
        val trigger = if (isGenreCategoryMode) shouldLoadMoreGenre else shouldLoadMoreMain
        if (trigger && state.isShowingResults) {
            viewModel.loadNextPage()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("search_screen")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompact = maxWidth < 600.dp
            val gridColumns = remember(isCompact) {
                if (isCompact) GridCells.Fixed(3)
                else GridCells.Adaptive(minSize = 118.dp)
            }
            val cardDecodeWidth = remember(maxWidth, isCompact) {
                if (isCompact) ((maxWidth - 38.dp) / 3f).coerceAtLeast(96.dp)
                else 132.dp
            }

            if (isGenreCategoryMode) {
                val genre = state.selectedGenre!!
                val title = localizedGenreName(genre.name, isKurdish)

                when {
                    state.error != null && state.results.isEmpty() && !state.isLoading -> {
                        ErrorRetryView(
                            error = state.error!!,
                            onRetry = viewModel::retry
                        )
                    }

                    state.results.isEmpty() && !state.isLoading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = statusBarTop, bottom = effectiveBottom)
                        ) {
                            GenreCategoryHeader(
                                title = title,
                                backDescription = strings.back,
                                onBack = viewModel::clearQuery
                            )
                            EmptyStateView(
                                icon = Icons.Filled.SearchOff,
                                title = strings.searchNoResults,
                                subtitle = strings.searchNoResultsHint
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = gridColumns,
                            state = genreGridState,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("search_results_grid"),
                            contentPadding = PaddingValues(
                                start = 10.dp,
                                end = 10.dp,
                                top = statusBarTop + 2.dp,
                                bottom = 24.dp + effectiveBottom
                            ),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Signature line-flanked header scrolls smoothly off-screen with posters
                            item(
                                key = "genre_category_header",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "genre_header"
                            ) {
                                GenreCategoryHeader(
                                    title = title,
                                    backDescription = strings.back,
                                    onBack = viewModel::clearQuery
                                )
                            }

                            items(
                                items = state.results,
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
                                    key = "genre_loading_footer",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "loading_footer"
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SmoothSpinningRing(size = 28.dp, strokeWidth = 2.6.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Pure black loading overlay for clean genre entry without harsh flicker
                SolidBlackLoadingOverlay(
                    visible = state.isLoading,
                    ringTestTag = "search_loading_ring"
                )
            } else {
                // Single unified full-bleed LazyVerticalGrid: keeps BasicTextField focus intact
                // AND eliminates any sticky black top bar hiding genre tiles or result posters!
                LazyVerticalGrid(
                    columns = gridColumns,
                    state = mainGridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(if (state.isShowingResults) "search_results_grid" else "genre_grid"),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        top = statusBarTop + 4.dp,
                        bottom = 24.dp + effectiveBottom
                    ),
                    horizontalArrangement = Arrangement.spacedBy(if (state.isShowingResults) 9.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(if (state.isShowingResults) 14.dp else 10.dp)
                ) {
                    item(
                        key = "search_bar_header",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "search_header"
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .padding(start = 14.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = strings.search,
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(23.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (state.query.isEmpty()) {
                                        Text(
                                            text = strings.searchPlaceholder,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = state.query,
                                        onValueChange = viewModel::onQueryChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = colors.onSurface,
                                            fontSize = 16.sp
                                        ),
                                        cursorBrush = SolidColor(colors.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("search_input")
                                    )
                                }

                                val onClearOrBack = remember(state.isShowingResults, onNavigateBack) {
                                    {
                                        if (state.isShowingResults) {
                                            viewModel.clearQuery()
                                        } else {
                                            keyboard?.hide()
                                            onNavigateBack()
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = onClearOrBack,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("search_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = strings.clear,
                                        tint = colors.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                val onVoiceSearchClick = remember(strings.searchPlaceholder, strings.voiceUnavailable) {
                                    {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(
                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                            )
                                            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.searchPlaceholder)
                                        }
                                        try {
                                            voiceLauncher.launch(intent)
                                        } catch (_: Exception) {
                                            Toast.makeText(context, strings.voiceUnavailable, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = onVoiceSearchClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("search_voice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Mic,
                                        contentDescription = strings.search,
                                        tint = colors.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.globalSearch,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                                    color = colors.onBackground
                                )
                                Switch(
                                    checked = state.globalSearch,
                                    onCheckedChange = viewModel::onGlobalSearchToggle,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.onPrimary,
                                        checkedTrackColor = colors.primary,
                                        checkedBorderColor = Color.Transparent,
                                        uncheckedThumbColor = colors.onBackground,
                                        uncheckedTrackColor = colors.outline.copy(alpha = 0.5f),
                                        uncheckedBorderColor = Color.Transparent
                                    ),
                                    modifier = Modifier.testTag("global_search_switch")
                                )
                            }
                        }
                    }

                    if (!state.isShowingResults) {
                        items(
                            items = state.genres,
                            key = { "${it.id}_${it.name}" },
                            contentType = { "genre_tile" }
                        ) { genre ->
                            val onGenreClick = remember(genre.id, genre.name) {
                                {
                                    keyboard?.hide()
                                    viewModel.selectGenre(genre)
                                }
                            }
                            GenreTileCard(
                                genre = genre,
                                displayName = localizedGenreName(genre.name, isKurdish),
                                onClick = onGenreClick
                            )
                        }
                    } else {
                        when {
                            state.isLoading -> {
                                item(
                                    key = "search_loading_state",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "status_view"
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(340.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SmoothSpinningRing(
                                            modifier = Modifier.testTag("search_loading_ring")
                                        )
                                    }
                                }
                            }

                            state.error != null && state.results.isEmpty() -> {
                                item(
                                    key = "search_error_state",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "status_view"
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(360.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ErrorRetryView(
                                            error = state.error!!,
                                            onRetry = viewModel::retry
                                        )
                                    }
                                }
                            }

                            state.results.isEmpty() -> {
                                item(
                                    key = "search_empty_state",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "status_view"
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(360.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        EmptyStateView(
                                            icon = Icons.Filled.SearchOff,
                                            title = strings.searchNoResults,
                                            subtitle = strings.searchNoResultsHint
                                        )
                                    }
                                }
                            }

                            else -> {
                                items(
                                    items = state.results,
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
                                        key = "search_loading_footer",
                                        span = { GridItemSpan(maxLineSpan) },
                                        contentType = "loading_footer"
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 18.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SmoothSpinningRing(size = 28.dp, strokeWidth = 2.6.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreCategoryHeader(
    title: String,
    backDescription: String,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("genre_category_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = colors.onBackground.copy(alpha = 0.85f)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                ),
                color = colors.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = colors.onBackground.copy(alpha = 0.85f)
            )
        }

        // Subtle accessible back touch target preserving exact horizontal line symmetry
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(48.dp)
                .testTag("genre_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = backDescription,
                tint = Color.Transparent
            )
        }
    }
}
