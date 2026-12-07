package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import com.example.model.CastMember
import com.example.model.GenreItem
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.network.FlixImageLoader
import com.example.ui.theme.HeartBadgeBackground
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.TextMuted

private val TopYearScrim = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to Color.Black.copy(alpha = 0.54f),
        0.55f to Color.Black.copy(alpha = 0.20f),
        1.0f to Color.Transparent
    )
)

private val YearTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.90f),
    offset = Offset(0f, 1.5f),
    blurRadius = 7f
)

private val CardOuterShape = RoundedCornerShape(4.dp)
private val PosterImageShape = RoundedCornerShape(3.dp)
private val BadgeChipShape = RoundedCornerShape(3.dp)
private val TileCardShape = RoundedCornerShape(8.dp)

/**
 * Portrait 2:3 poster card optimized for zero vertical jitter and ultra-smooth scrolling:
 * - Uses fast Coil AsyncImage with pre-sized bitmap decode matching target card pixel dimensions
 * - Enforces fixed 2-line title reservation (`minLines = 2, maxLines = 2`) so horizontal scrolling
 *   between 1-line and 2-line titles NEVER causes rows below to jump or shift vertically!
 * - Crisp near-sharp 3.dp corners, top-start translucent circle favorite heart badge,
 *   top-end white release year with shadow, optional episode tag & bottom progress bar.
 */
@Composable
fun PosterCard(
    item: MediaItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    decodeWidthDp: Dp = 132.dp,
    showProgress: Boolean = false,
    reorderMode: Boolean = false,
    canMoveBackward: Boolean = false,
    canMoveForward: Boolean = false,
    onMoveBackward: (() -> Unit)? = null,
    onMoveForward: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val accentColor = MaterialTheme.colorScheme.primary
    val placeholderColor = MaterialTheme.colorScheme.secondaryContainer

    val imageRequest = remember(item.posterUrl, decodeWidthDp, density) {
        if (item.posterUrl.isNullOrBlank()) null
        else {
            val wPx = with(density) { decodeWidthDp.roundToPx() }
            val hPx = (wPx * 1.5f).toInt()
            FlixImageLoader.buildSizedRequest(
                context = context,
                url = item.posterUrl,
                widthPx = wPx,
                heightPx = hPx,
                crossfadeMs = 150
            )
        }
    }

    Column(
        modifier = modifier
            .clip(CardOuterShape)
            .clickable(enabled = !reorderMode, onClick = onClick)
            .testTag("poster_card_${item.uniqueKey}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(PosterImageShape)
                .background(placeholderColor),
            contentAlignment = Alignment.Center
        ) {
            // Static lightweight fallback icon underneath image (avoids SubcomposeAsyncImage overhead)
            Icon(
                imageVector = if (item.mediaType == MediaType.MOVIE) Icons.Filled.Movie else Icons.Filled.Tv,
                contentDescription = null,
                tint = TextMuted.copy(alpha = 0.35f),
                modifier = Modifier.size(32.dp)
            )

            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (item.releaseYear.isNotEmpty() || isFavorite) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.TopCenter)
                        .background(TopYearScrim)
                )
            }

            if (isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(HeartBadgeBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = LocalAppStrings.current.navFavorites,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (item.releaseYear.isNotEmpty()) {
                Text(
                    text = item.releaseYear,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = YearTextShadow
                    ),
                    color = PureWhite,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 7.dp, vertical = 5.dp)
                )
            }

            if (showProgress && item.mediaType == MediaType.TV &&
                item.lastSeasonNumber != null && item.lastEpisodeNumber != null
            ) {
                Text(
                    text = "S${item.lastSeasonNumber}:E${item.lastEpisodeNumber}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PureWhite,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 8.dp)
                        .clip(BadgeChipShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            if (showProgress && item.progressFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.28f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progressFraction.coerceIn(0.03f, 1f))
                            .height(3.dp)
                            .background(accentColor)
                    )
                }
            }

            if (reorderMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onMoveBackward?.invoke() },
                            enabled = canMoveBackward,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canMoveBackward) accentColor else Color.White.copy(alpha = 0.16f)
                                )
                                .testTag("reorder_prev_${item.uniqueKey}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Move earlier",
                                tint = if (canMoveBackward) Color.Black else Color.White.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(
                            onClick = { onMoveForward?.invoke() },
                            enabled = canMoveForward,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canMoveForward) accentColor else Color.White.copy(alpha = 0.16f)
                                )
                                .testTag("reorder_next_${item.uniqueKey}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Move later",
                                tint = if (canMoveForward) Color.Black else Color.White.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        // Always reserve exactly 2 lines so LazyRow height stays 100% locked during horizontal scroll
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 16.5.sp,
                fontWeight = FontWeight.Normal
            ),
            color = SoftWhite,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )
    }
}

/**
 * Circular actor card with fixed 2-line name height (`minLines = 2, maxLines = 2`)
 * and pre-sized AsyncImage so horizontally scrolling the Cast row never shifts
 * "You may also like" below it.
 */
@Composable
fun CastCircleCard(
    member: CastMember,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 96.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val placeholderColor = MaterialTheme.colorScheme.secondaryContainer

    val imageRequest = remember(member.profileUrl, avatarSize, density) {
        if (member.profileUrl.isNullOrBlank()) null
        else {
            val px = with(density) { avatarSize.roundToPx() }
            FlixImageLoader.buildSizedRequest(
                context = context,
                url = member.profileUrl,
                widthPx = px,
                heightPx = px,
                crossfadeMs = 150
            )
        }
    }

    Column(
        modifier = modifier
            .width(avatarSize + 6.dp)
            .clip(TileCardShape)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("cast_card_${member.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(placeholderColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = TextMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(36.dp)
            )
            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                lineHeight = 16.sp
            ),
            color = SoftWhite,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Vibrant flat colored rounded tile matching the 3-column Search screen genre grid verbatim.
 */
@Composable
fun GenreTileCard(
    genre: GenreItem,
    displayName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(TileCardShape)
            .background(genre.color)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag("genre_tile_${genre.id}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayName,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium
            ),
            color = PureWhite,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
