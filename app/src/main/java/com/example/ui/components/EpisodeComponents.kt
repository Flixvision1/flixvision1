package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.localization.LocalAppStrings
import com.example.model.EpisodeItem
import com.example.model.SeasonDetail
import com.example.model.SeasonSummary
import com.example.network.FlixImageLoader
import com.example.ui.theme.OnWhiteButton
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Horizontal row of portrait 2:3 season poster cards matching the "Seasons" row
 * in the reference TV series Detail screenshot (Season 1, Season 2, Season 3...).
 * Fixed height and single-line centered season label guarantee zero vertical jump
 * while scrolling horizontally or switching seasons.
 */
@Composable
fun SeasonPosterRow(
    seasons: List<SeasonSummary>,
    selectedSeasonNumber: Int,
    fallbackPosterUrl: String?,
    onSeasonClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 136.dp
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("seasons_poster_row"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = seasons,
            key = { "season_poster_${it.seasonNumber}" },
            contentType = { "season_poster_card" }
        ) { season ->
            val handleClick = remember(season.seasonNumber, onSeasonClick) {
                { onSeasonClick(season.seasonNumber) }
            }
            SeasonPosterCard(
                season = season,
                isSelected = season.seasonNumber == selectedSeasonNumber,
                fallbackPosterUrl = fallbackPosterUrl,
                cardWidth = cardWidth,
                onClick = handleClick
            )
        }
    }
}

@Composable
private fun SeasonPosterCard(
    season: SeasonSummary,
    isSelected: Boolean,
    fallbackPosterUrl: String?,
    cardWidth: Dp,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val posterUrl = season.posterUrl ?: fallbackPosterUrl
    val label = "${strings.seasonWord} ${season.seasonNumber}"

    val posterRequest = remember(posterUrl, cardWidth, density) {
        if (posterUrl.isNullOrBlank()) null
        else {
            val wPx = with(density) { cardWidth.roundToPx() }
            val hPx = (wPx * 1.5f).toInt()
            FlixImageLoader.buildSizedRequest(
                context = context,
                url = posterUrl,
                widthPx = wPx,
                heightPx = hPx,
                crossfadeMs = 150
            )
        }
    }

    val shape = RoundedCornerShape(5.dp)

    Column(
        modifier = Modifier
            .width(cardWidth)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag("season_poster_card_${season.seasonNumber}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(colors.secondaryContainer)
                .border(
                    width = if (isSelected) 1.5.dp else 0.5.dp,
                    color = if (isSelected) PureWhite.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.14f),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Tv,
                contentDescription = null,
                tint = TextMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(34.dp)
            )
            if (posterRequest != null) {
                AsyncImage(
                    model = posterRequest,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(9.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 19.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
            ),
            color = if (isSelected) PureWhite else SoftWhite.copy(alpha = 0.90f),
            textAlign = TextAlign.Center,
            minLines = 1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}

/**
 * Dedicated smooth ModalBottomSheet showing the selected season's episodes.
 * Allows switching between Season 1 / 2 / 3... with cached instant updates and height-stable
 * dimmed placeholders, without EVER shifting or disrupting Cast / "You may also like" on DetailScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeasonEpisodesBottomSheet(
    showTitle: String,
    seasons: List<SeasonSummary>,
    selectedSeasonNumber: Int,
    seasonDetail: SeasonDetail?,
    isLoadingSeason: Boolean,
    seasonError: Boolean,
    episodeProgressMap: Map<String, Float>,
    onSelectSeason: (Int) -> Unit,
    onRetrySeason: () -> Unit,
    onPlayEpisode: (EpisodeItem) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val episodesAlpha by animateFloatAsState(
        targetValue = if (isLoadingSeason && seasonDetail != null) 0.45f else 1f,
        animationSpec = tween(180),
        label = "sheet_season_episodes_alpha"
    )

    val expectedPlaceholderCount = remember(seasons, selectedSeasonNumber) {
        val count = seasons.firstOrNull { it.seasonNumber == selectedSeasonNumber }?.episodeCount ?: 5
        count.coerceIn(3, 6)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        contentColor = colors.onSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .navigationBarsPadding()
                .testTag("season_episodes_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.seasonWord} $selectedSeasonNumber",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = showTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_season_sheet")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.close,
                        tint = colors.onSurface
                    )
                }
            }

            if (seasons.size > 1) {
                SeasonSelectorRow(
                    seasons = seasons,
                    selectedSeasonNumber = selectedSeasonNumber,
                    onSelectSeason = onSelectSeason
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoadingSeason) {
                    LinearProgressIndicator(
                        color = colors.primary,
                        trackColor = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(CircleShape)
                            .testTag("season_loading_indicator")
                    )
                }
            }

            if (seasonError) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.networkErrorFallback,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetrySeason) {
                        Text(text = strings.retry, color = colors.primary)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    seasonDetail != null && seasonDetail.episodes.isNotEmpty() -> {
                        items(
                            items = seasonDetail.episodes,
                            key = { "ep_${it.seasonNumber}_${it.episodeNumber}" },
                            contentType = { "episode_card" }
                        ) { episode ->
                            val progress = episodeProgressMap["s${episode.seasonNumber}_e${episode.episodeNumber}"] ?: 0f
                            val isStale = isLoadingSeason && episode.seasonNumber != selectedSeasonNumber
                            val handlePlay = remember(episode, isStale, onPlayEpisode) {
                                { if (!isStale) onPlayEpisode(episode) }
                            }
                            EpisodeItemCard(
                                episode = episode,
                                progressFraction = progress,
                                onPlayClick = handlePlay,
                                modifier = Modifier.graphicsLayer {
                                    alpha = if (isStale) episodesAlpha else 1f
                                }
                            )
                        }
                    }

                    isLoadingSeason -> {
                        items(
                            count = expectedPlaceholderCount,
                            key = { "ep_placeholder_$it" },
                            contentType = { "episode_placeholder" }
                        ) {
                            EpisodePlaceholderRow()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SeasonSelectorRow(
    seasons: List<SeasonSummary>,
    selectedSeasonNumber: Int,
    onSelectSeason: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(
            items = seasons,
            key = { it.seasonNumber },
            contentType = { "season_chip" }
        ) { season ->
            val selected = season.seasonNumber == selectedSeasonNumber
            val label = "${strings.seasonWord} ${season.seasonNumber}"
            val onChipClick = remember(season.seasonNumber, onSelectSeason) {
                { onSelectSeason(season.seasonNumber) }
            }
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) PureWhite else Color.White.copy(alpha = 0.08f))
                    .border(
                        width = 1.dp,
                        color = if (selected) PureWhite else Color.White.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable(onClick = onChipClick)
                    .padding(horizontal = 14.dp)
                    .testTag("season_chip_${season.seasonNumber}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) OnWhiteButton else PureWhite,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun EpisodeItemCard(
    episode: EpisodeItem,
    progressFraction: Float,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val accentColor = MaterialTheme.colorScheme.primary
    val cardSurface = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
    val thumbBg = MaterialTheme.colorScheme.secondaryContainer
    val runtimeText = strings.formatRuntime(episode.runtimeMinutes)

    val stillRequest = remember(episode.stillUrl, density) {
        if (episode.stillUrl.isNullOrBlank()) null
        else {
            val wPx = with(density) { 134.dp.roundToPx() }
            val hPx = (wPx * 9f / 16f).toInt()
            FlixImageLoader.buildSizedRequest(
                context = context,
                url = episode.stillUrl,
                widthPx = wPx,
                heightPx = hPx,
                crossfadeMs = 140
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(cardSurface)
            .clickable(onClick = onPlayClick)
            .padding(10.dp)
            .testTag("episode_card_s${episode.seasonNumber}_e${episode.episodeNumber}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(134.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(5.dp))
                    .background(thumbBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Tv,
                    contentDescription = null,
                    tint = TextMuted.copy(alpha = 0.45f),
                    modifier = Modifier.size(26.dp)
                )

                if (stillRequest != null) {
                    AsyncImage(
                        model = stillRequest,
                        contentDescription = episode.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, PureWhite.copy(alpha = 0.75f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = strings.watchNow,
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = "${strings.episodeShort}${episode.episodeNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = PureWhite,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                )

                if (progressFraction > 0.01f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction.coerceIn(0.03f, 1f))
                                .height(3.dp)
                                .background(accentColor)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.name}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PureWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (runtimeText != null) {
                        Text(
                            text = runtimeText,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    if (episode.rating > 0.0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            val epRatingText = remember(episode.rating) {
                                val tenths = kotlin.math.round(episode.rating * 10.0).toInt().coerceAtLeast(0)
                                "${tenths / 10}.${tenths % 10}"
                            }
                            Text(
                                text = epRatingText,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftWhite
                            )
                        }
                    }
                }

                if (episode.airDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = episode.airDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        if (episode.overview.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = episode.overview,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 17.5.sp
                ),
                color = TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EpisodePlaceholderRow(modifier: Modifier = Modifier) {
    val shimmerOffset = rememberShimmerOffset()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(98.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(134.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(5.dp))
                .shimmerBackground(shimmerOffset)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .shimmerBackground(shimmerOffset)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(11.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .shimmerBackground(shimmerOffset)
            )
        }
    }
}
