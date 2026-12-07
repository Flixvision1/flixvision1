package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import com.example.localization.LocalAppStrings
import com.example.localization.localizedGenreName
import com.example.model.AppLanguage
import com.example.model.DefaultStreamServers
import com.example.model.MediaDetail
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.PlayerLaunchArgs
import com.example.model.UiState
import com.example.network.FlixImageLoader
import com.example.ui.components.CastCircleCard
import com.example.ui.components.ErrorRetryView
import com.example.ui.components.MediaCarouselRow
import com.example.ui.components.SeasonEpisodesBottomSheet
import com.example.ui.components.SeasonPosterRow
import com.example.ui.components.ServerSelectorBottomSheet
import com.example.ui.components.SolidBlackLoadingOverlay
import com.example.ui.theme.OnWhiteButton
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DetailViewModel
import java.util.Locale

private val DetailTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.72f),
    offset = Offset(0f, 1.5f),
    blurRadius = 6f
)

private val DetailTitleShadow = Shadow(
    color = Color.Black.copy(alpha = 0.80f),
    offset = Offset(0f, 2f),
    blurRadius = 10f
)

/**
 * Movie & TV Show Detail screen matching the reference screenshots:
 * - Balanced, subtle cinema backdrop behind the floating poster & content (recognizably visible,
 *   never glaring/bright or overly harsh/flat) fading seamlessly into the theme background
 * - Clean centered poster -> Title -> ★ rating / year / runtime -> genres -> Watch / Trailer -> Overview
 * - TV Series: Horizontal "Seasons" row of portrait season poster cards with centered labels below
 *   ("Season 1", "Season 2", "Season 3"...); tapping a season updates cleanly via an overlay
 *   episode sheet with zero layout jump or disruption to Cast / "You may also like"
 */
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    language: AppLanguage,
    onNavigateBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    onCastClick: (Int) -> Unit,
    onPlayMedia: (PlayerLaunchArgs) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isKurdish = language == AppLanguage.KURDISH_SORANI
    val canvasColor = MaterialTheme.colorScheme.background
    val accentColor = MaterialTheme.colorScheme.primary
    var showServerSheet by remember { mutableStateOf(false) }
    var showEpisodesSheet by remember { mutableStateOf(false) }

    // System Back button navigation only (no in-app back arrow icon); returns cleanly with zero refresh
    BackHandler {
        when {
            showEpisodesSheet -> showEpisodesSheet = false
            showServerSheet -> showServerSheet = false
            else -> onNavigateBack()
        }
    }

    // Smooth, balanced cinema scrim: preserves rich backdrop warmth without glare or flatness
    val backdropScrim = remember(canvasColor) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to canvasColor.copy(alpha = 0.42f),
                0.24f to canvasColor.copy(alpha = 0.30f),
                0.48f to canvasColor.copy(alpha = 0.56f),
                0.70f to canvasColor.copy(alpha = 0.84f),
                0.88f to canvasColor.copy(alpha = 0.96f),
                1.00f to canvasColor
            )
        )
    }

    val isLoading = state.detailState is UiState.Loading

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isLoading) Color.Black else canvasColor)
            .testTag("detail_screen")
    ) {
        when (val result = state.detailState) {
            is UiState.Loading -> {
                // Handled by SolidBlackLoadingOverlay rendered cleanly on top
                Spacer(modifier = Modifier.fillMaxSize())
            }

            is UiState.Error -> {
                ErrorRetryView(
                    error = result.error,
                    onRetry = { viewModel.loadDetail(forceRefresh = true) }
                )
            }

            is UiState.Success -> {
                val detail = result.data
                val bgImage = detail.backdropUrl ?: detail.posterUrl

                // Locked full-bleed backdrop layer: fixed exact bounds, Center-cropped, isolated
                // hardware graphicsLayer so pressing controls or returning NEVER shifts the image
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = true }
                ) {
                    val lockedWidth = maxWidth
                    val lockedHeight = maxHeight
                    val density = LocalDensity.current
                    val targetW = remember(lockedWidth, density) {
                        with(density) { lockedWidth.roundToPx() }.coerceIn(420, 780)
                    }
                    val targetH = remember(lockedHeight, density) {
                        with(density) { lockedHeight.roundToPx() }.coerceIn(640, 1170)
                    }

                    if (!bgImage.isNullOrBlank()) {
                        val bgRequest = remember(bgImage, targetW, targetH) {
                            FlixImageLoader.buildSizedRequest(
                                context = context,
                                url = bgImage,
                                widthPx = targetW,
                                heightPx = targetH,
                                crossfadeMs = 160,
                                allowRgb565 = true,
                                maxDimensionPx = 780,
                                diskCachePolicy = CachePolicy.DISABLED
                            )
                        }
                        AsyncImage(
                            model = bgRequest,
                            contentDescription = null,
                            alignment = Alignment.Center,
                            contentScale = ContentScale.Crop,
                            alpha = 0.62f,
                            modifier = Modifier.requiredSize(lockedWidth, lockedHeight)
                        )
                    }

                    // Balanced dark cinema scrim blending smoothly into the theme canvas
                    Box(
                        modifier = Modifier
                            .requiredSize(lockedWidth, lockedHeight)
                            .background(backdropScrim)
                    )
                }

                val handleOpenSeason = remember(viewModel) {
                    { seasonNum: Int ->
                        viewModel.loadSeason(seasonNum, forceRefresh = false)
                        showEpisodesSheet = true
                    }
                }

                val isResumingSelectedTvSeason = detail.mediaType == MediaType.TV &&
                    state.hasResumeProgress &&
                    state.lastWatchedSeason == state.selectedSeasonNumber &&
                    state.lastWatchedEpisode != null
                val primaryTvSeason = if (detail.mediaType == MediaType.TV) {
                    state.selectedSeasonNumber.coerceAtLeast(1)
                } else 0
                val primaryTvEpisodeItem = state.seasonDetail
                    ?.takeIf { it.seasonNumber == primaryTvSeason }
                    ?.episodes
                    ?.let { eps ->
                        if (isResumingSelectedTvSeason) {
                            eps.firstOrNull { it.episodeNumber == state.lastWatchedEpisode } ?: eps.firstOrNull()
                        } else {
                            eps.firstOrNull()
                        }
                    }
                val primaryTvEpisodeNum = if (detail.mediaType == MediaType.TV) {
                    (if (isResumingSelectedTvSeason) state.lastWatchedEpisode else primaryTvEpisodeItem?.episodeNumber)
                        ?.coerceAtLeast(1) ?: 1
                } else 0

                DetailScrollContent(
                    detail = detail,
                    isKurdish = isKurdish,
                    hasResumeProgress = if (detail.mediaType == MediaType.TV) {
                        state.episodeStartAtSeconds(primaryTvSeason, primaryTvEpisodeNum) > 0L
                    } else {
                        state.hasResumeProgress
                    },
                    selectedSeasonNumber = primaryTvSeason.coerceAtLeast(1),
                    selectedEpisodeNumber = primaryTvEpisodeNum.coerceAtLeast(1),
                    favoriteKeys = state.favoriteKeys,
                    onWatchNow = {
                        val isTv = detail.mediaType == MediaType.TV
                        val startSeconds = if (isTv) {
                            state.episodeStartAtSeconds(primaryTvSeason, primaryTvEpisodeNum)
                        } else {
                            state.resumeStartAtSeconds
                        }
                        onPlayMedia(
                            PlayerLaunchArgs(
                                mediaId = detail.id,
                                mediaType = detail.mediaType,
                                title = detail.title,
                                originalTitle = detail.originalTitle,
                                posterUrl = detail.posterUrl,
                                backdropUrl = detail.backdropUrl,
                                releaseYear = detail.releaseYear,
                                rating = detail.rating,
                                seasonNumber = if (isTv) primaryTvSeason else null,
                                episodeNumber = if (isTv) primaryTvEpisodeNum else null,
                                episodeTitle = if (isTv) {
                                    primaryTvEpisodeItem?.name
                                        ?: state.lastWatchedEpisodeTitle?.takeIf { isResumingSelectedTvSeason }
                                } else null,
                                startAtSeconds = startSeconds,
                                initialServerId = state.selectedServer.id
                            )
                        )
                    },
                    onTrailerClick = {
                        val trailer = detail.primaryTrailer
                        if (trailer != null) {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailer.youtubeUrl))
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, trailer.youtubeUrl, Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, strings.trailerUnavailable, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onSeasonClick = handleOpenSeason,
                    onCastClick = onCastClick,
                    onRecommendationClick = onMediaClick
                )

                if (showEpisodesSheet && detail.mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
                    SeasonEpisodesBottomSheet(
                        showTitle = detail.title,
                        seasons = detail.seasons,
                        selectedSeasonNumber = state.selectedSeasonNumber,
                        seasonDetail = state.seasonDetail,
                        isLoadingSeason = state.isLoadingSeason,
                        seasonError = state.seasonError != null,
                        episodeProgressMap = state.episodeProgressMap,
                        onSelectSeason = { seasonNum ->
                            viewModel.loadSeason(seasonNum, forceRefresh = false)
                        },
                        onRetrySeason = {
                            viewModel.loadSeason(state.selectedSeasonNumber, forceRefresh = true)
                        },
                        onPlayEpisode = { ep ->
                            showEpisodesSheet = false
                            onPlayMedia(
                                PlayerLaunchArgs(
                                    mediaId = detail.id,
                                    mediaType = MediaType.TV,
                                    title = detail.title,
                                    originalTitle = detail.originalTitle,
                                    posterUrl = detail.posterUrl,
                                    backdropUrl = detail.backdropUrl,
                                    releaseYear = detail.releaseYear,
                                    rating = detail.rating,
                                    seasonNumber = ep.seasonNumber,
                                    episodeNumber = ep.episodeNumber,
                                    episodeTitle = ep.name,
                                    startAtSeconds = state.episodeStartAtSeconds(ep.seasonNumber, ep.episodeNumber),
                                    initialServerId = state.selectedServer.id
                                )
                            )
                        },
                        onDismiss = { showEpisodesSheet = false }
                    )
                }
            }
        }

        // Top-end floating utility controls only (no in-app back arrow; system Back navigates back)
        if (state.detailState is UiState.Success) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showServerSheet = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("server_selector_pill")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Dns,
                        contentDescription = strings.streamServer,
                        tint = PureWhite.copy(alpha = 0.88f),
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = {
                        viewModel.toggleFavorite { added ->
                            val toastText = if (added) strings.addedToFavorites else strings.removedFromFavorites
                            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_favorite_button")
                ) {
                    Icon(
                        imageVector = if (state.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = strings.navFavorites,
                        tint = if (state.isFavorite) accentColor else PureWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Solid pure black (#000000) entry loading overlay with smoothly spinning centered ring
        SolidBlackLoadingOverlay(
            visible = isLoading,
            ringTestTag = "detail_loading_ring"
        )
    }

    if (showServerSheet) {
        ServerSelectorBottomSheet(
            servers = DefaultStreamServers.servers,
            selectedServer = state.selectedServer,
            onSelectServer = { server ->
                viewModel.selectServer(server)
                showServerSheet = false
            },
            onDismiss = { showServerSheet = false }
        )
    }
}

@Composable
private fun DetailScrollContent(
    detail: MediaDetail,
    isKurdish: Boolean,
    hasResumeProgress: Boolean,
    selectedSeasonNumber: Int,
    selectedEpisodeNumber: Int,
    favoriteKeys: Set<String>,
    onWatchNow: () -> Unit,
    onTrailerClick: () -> Unit,
    onSeasonClick: (Int) -> Unit,
    onCastClick: (Int) -> Unit,
    onRecommendationClick: (MediaItem) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val placeholderColor = MaterialTheme.colorScheme.secondaryContainer

    val durationText = remember(detail.mediaType, detail.runtimeMinutes, strings) {
        when (detail.mediaType) {
            MediaType.MOVIE -> strings.formatRuntime(detail.runtimeMinutes)
            MediaType.TV -> null
        }
    }

    val genreLine = remember(detail.genres, isKurdish) {
        detail.genres
            .map { localizedGenreName(it.name, isKurdish) }
            .filter { it.isNotBlank() }
            .joinToString(", ")
    }

    val primaryCtaLabel = remember(
        detail.mediaType,
        selectedSeasonNumber,
        selectedEpisodeNumber,
        hasResumeProgress,
        strings
    ) {
        if (detail.mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
            strings.formatWatchEpisode(
                seasonNumber = selectedSeasonNumber,
                episodeNumber = selectedEpisodeNumber,
                isResume = hasResumeProgress
            )
        } else if (hasResumeProgress) {
            strings.resumeWatching
        } else {
            strings.watchNow
        }
    }

    val posterRequest = remember(detail.posterUrl, density) {
        if (detail.posterUrl.isNullOrBlank()) null
        else {
            val wPx = with(density) { 196.dp.roundToPx() }
            val hPx = (wPx * 1.5f).toInt()
            FlixImageLoader.buildSizedRequest(
                context = context,
                url = detail.posterUrl,
                widthPx = wPx,
                heightPx = hPx,
                crossfadeMs = 180,
                allowRgb565 = true,
                maxDimensionPx = 640
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item(key = "detail_header", contentType = "detail_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 26.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Centered floating poster with subtle rim (avoids heavy 18dp blur shadow inside LazyColumn)
                val posterShape = RoundedCornerShape(4.dp)
                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .aspectRatio(2f / 3f)
                        .clip(posterShape)
                        .background(placeholderColor)
                        .border(0.75.dp, Color.White.copy(alpha = 0.18f), posterShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (detail.mediaType == MediaType.MOVIE) Icons.Filled.Movie else Icons.Filled.Tv,
                        contentDescription = null,
                        tint = TextMuted.copy(alpha = 0.45f),
                        modifier = Modifier.size(44.dp)
                    )
                    if (posterRequest != null) {
                        AsyncImage(
                            model = posterRequest,
                            contentDescription = detail.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 27.sp,
                        lineHeight = 33.sp,
                        fontWeight = FontWeight.Bold,
                        shadow = DetailTitleShadow
                    ),
                    color = PureWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 520.dp)
                )

                if (detail.originalTitle.isNotBlank() &&
                    !detail.originalTitle.equals(detail.title, ignoreCase = true)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = detail.originalTitle,
                        style = MaterialTheme.typography.bodySmall.copy(shadow = DetailTextShadow),
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = PureWhite.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp)
                        )
                        val ratingText = remember(detail.rating) {
                            val tenths = kotlin.math.round(detail.rating * 10.0).toInt().coerceAtLeast(0)
                            "${tenths / 10}.${tenths % 10}"
                        }
                        Text(
                            text = ratingText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                shadow = DetailTextShadow
                            ),
                            color = SoftWhite
                        )
                    }
                    if (detail.releaseYear.isNotEmpty()) {
                        Text(
                            text = detail.releaseYear,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                shadow = DetailTextShadow
                            ),
                            color = SoftWhite
                        )
                    }
                    if (!durationText.isNullOrBlank()) {
                        Text(
                            text = durationText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                shadow = DetailTextShadow
                            ),
                            color = SoftWhite
                        )
                    }
                }

                if (genreLine.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = genreLine,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.5.sp,
                            shadow = DetailTextShadow
                        ),
                        color = SoftWhite.copy(alpha = 0.90f),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onWatchNow,
                        shape = RoundedCornerShape(5.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = OnWhiteButton
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(min = 132.dp)
                            .testTag("detail_watch_now_button")
                    ) {
                        Text(
                            text = primaryCtaLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = OnWhiteButton,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onTrailerClick,
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.2.dp, PureWhite.copy(alpha = 0.92f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.24f),
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(min = 96.dp)
                            .testTag("detail_trailer_button")
                    ) {
                        Text(
                            text = strings.trailer,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = PureWhite,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = detail.overview.ifBlank { strings.noOverview },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 14.5.sp,
                        lineHeight = 21.5.sp,
                        shadow = DetailTextShadow
                    ),
                    color = SoftWhite.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                )
            }
        }

        // TV Series horizontal Seasons poster row matching reference Screenshot 10 (Ted Lasso)
        if (detail.mediaType == MediaType.TV && detail.seasons.isNotEmpty()) {
            item(key = "seasons_section", contentType = "seasons_carousel") {
                Column(modifier = Modifier.padding(top = 26.dp)) {
                    Text(
                        text = strings.seasons,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Normal,
                            shadow = DetailTextShadow
                        ),
                        color = PureWhite,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SeasonPosterRow(
                        seasons = detail.seasons,
                        selectedSeasonNumber = selectedSeasonNumber,
                        fallbackPosterUrl = detail.posterUrl,
                        onSeasonClick = onSeasonClick
                    )
                }
            }
        }

        // Cast horizontal carousel (locked 2-line actor names -> zero vertical jump)
        if (detail.cast.isNotEmpty()) {
            item(key = "cast_section", contentType = "cast_carousel") {
                Column(modifier = Modifier.padding(top = 26.dp)) {
                    Text(
                        text = strings.cast,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Normal,
                            shadow = DetailTextShadow
                        ),
                        color = PureWhite,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = detail.cast,
                            key = { it.id },
                            contentType = { "cast_card" }
                        ) { member ->
                            val handleClick = remember(member.id, onCastClick) {
                                { onCastClick(member.id) }
                            }
                            CastCircleCard(
                                member = member,
                                onClick = handleClick
                            )
                        }
                    }
                }
            }
        }

        // "You may also like" recommendations carousel
        if (detail.recommendations.isNotEmpty()) {
            item(key = "recommendations_section", contentType = "media_carousel") {
                Spacer(modifier = Modifier.height(24.dp))
                MediaCarouselRow(
                    title = strings.youMayAlsoLike,
                    items = detail.recommendations,
                    favoriteKeys = favoriteKeys,
                    onItemClick = onRecommendationClick
                )
            }
        }
    }
}
