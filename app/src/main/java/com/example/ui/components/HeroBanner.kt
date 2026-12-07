package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import com.example.localization.LocalAppStrings
import com.example.model.MediaItem
import com.example.network.FlixImageLoader
import com.example.ui.theme.OnWhiteButton
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TmdbLogoBlue
import com.example.ui.theme.TmdbLogoGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val HeroTitleShadow = Shadow(
    color = Color.Black.copy(alpha = 0.75f),
    offset = Offset(0f, 2f),
    blurRadius = 8f
)

private val FloatingTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.9f),
    offset = Offset(0f, 1.5f),
    blurRadius = 6f
)

/**
 * Full-bleed swipable Hero Banner carousel with:
 * - Right-sized TMDB w780 backdrop images (memory-only cached) with fallback to posterUrl
 * - Fixed 475.dp height and stable line counts so swiping never shifts vertical rows below
 * - Theme-aware bottom gradient fading seamlessly into MaterialTheme.colorScheme.background
 */
@Composable
fun HeroBannerCarousel(
    items: List<MediaItem>,
    onWatchNow: (MediaItem) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val canvasColor = MaterialTheme.colorScheme.background
    val placeholderColor = MaterialTheme.colorScheme.secondaryContainer
    val itemCount = items.size
    val isLooping = itemCount > 1
    val virtualPageCount = if (isLooping) Int.MAX_VALUE else 1
    val initialVirtualPage = remember(itemCount) {
        if (!isLooping) 0
        else {
            val mid = Int.MAX_VALUE / 2
            mid - (mid % itemCount)
        }
    }
    val pagerState = rememberPagerState(
        initialPage = initialVirtualPage,
        pageCount = { virtualPageCount }
    )
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val activeRealIndex by remember(itemCount) {
        androidx.compose.runtime.derivedStateOf {
            if (itemCount <= 1) 0
            else ((pagerState.currentPage % itemCount) + itemCount) % itemCount
        }
    }

    val topScrim = remember(canvasColor) {
        Brush.verticalGradient(
            colors = listOf(
                canvasColor.copy(alpha = 0.58f),
                canvasColor.copy(alpha = 0.20f),
                Color.Transparent
            )
        )
    }

    val bottomFade = remember(canvasColor) {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                canvasColor.copy(alpha = 0.42f),
                canvasColor.copy(alpha = 0.84f),
                canvasColor
            )
        )
    }

    // Re-center only if dataset size changed
    LaunchedEffect(itemCount) {
        if (isLooping) {
            val target = initialVirtualPage
            if (kotlin.math.abs(pagerState.currentPage - target) > 100_000) {
                pagerState.scrollToPage(target)
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Seamless infinite auto-advance ONLY while screen is RESUMED (prevents mid-scroll
    // cancellation & backdrop shifting when tapping a poster or pressing Back from Detail)
    LaunchedEffect(itemCount, lifecycleOwner) {
        if (!isLooping) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (pagerState.currentPageOffsetFraction != 0f) {
                pagerState.scrollToPage(pagerState.currentPage)
            }
            while (true) {
                delay(6_500L)
                if (!pagerState.isScrollInProgress) {
                    val nextPage = pagerState.currentPage + 1
                    if (nextPage < virtualPageCount) {
                        pagerState.animateScrollToPage(
                            page = nextPage,
                            animationSpec = tween(durationMillis = 480)
                        )
                    } else {
                        pagerState.scrollToPage(initialVirtualPage)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(478.dp)
            .background(canvasColor)
            .testTag("hero_banner_carousel")
    ) {
        val lockedWidth = maxWidth
        val lockedHeight = maxHeight
        val targetWidthPx = remember(lockedWidth, density) {
            with(density) { lockedWidth.roundToPx() }.coerceIn(420, 780)
        }
        val targetHeightPx = remember(lockedHeight, density) {
            with(density) { lockedHeight.roundToPx() }.coerceIn(420, 1080)
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { virtualPage -> virtualPage },
            userScrollEnabled = isLooping,
            modifier = Modifier.fillMaxSize()
        ) { virtualPage ->
            val realIdx = if (itemCount <= 1) 0 else ((virtualPage % itemCount) + itemCount) % itemCount
            val item = items[realIdx]
            var useFallbackUrl by remember(item.uniqueKey) { mutableStateOf(false) }

            // Use downsized w780 backdrop (memory-only cached to protect the 12 MB disk cap)
            val activeUrl = if (!useFallbackUrl) {
                item.heroBackdropUrl ?: item.backdropUrl ?: item.posterUrl
            } else {
                item.backdropUrl ?: item.posterUrl
            }

            val heroRequest = remember(activeUrl, targetWidthPx, targetHeightPx) {
                if (activeUrl.isNullOrBlank()) null
                else FlixImageLoader.buildSizedRequest(
                    context = context,
                    url = activeUrl,
                    widthPx = targetWidthPx,
                    heightPx = targetHeightPx,
                    crossfadeMs = 160,
                    allowRgb565 = true,
                    maxDimensionPx = 780,
                    diskCachePolicy = CachePolicy.DISABLED
                )
            }

            val handleItemClick = remember(item, onItemClick) { { onItemClick(item) } }
            val handleWatchClick = remember(item, onWatchNow) { { onWatchNow(item) } }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { clip = true }
                    .background(placeholderColor)
                    .clickable(onClick = handleItemClick)
            ) {
                if (heroRequest != null) {
                    AsyncImage(
                        model = heroRequest,
                        contentDescription = item.title,
                        alignment = Alignment.Center,
                        contentScale = ContentScale.Crop,
                        onError = {
                            if (!useFallbackUrl && item.backdropUrl != null && item.backdropUrl != activeUrl) {
                                useFallbackUrl = true
                            }
                        },
                        modifier = Modifier.requiredSize(lockedWidth, lockedHeight)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .align(Alignment.TopCenter)
                        .background(topScrim)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(325.dp)
                        .align(Alignment.BottomCenter)
                        .background(bottomFade)
                )

                // Centered Hero Text & CTA Block matching reference Screenshot 4
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .padding(start = 20.dp, end = 20.dp, bottom = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            shadow = HeroTitleShadow
                        ),
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = strings.mediaTypeLabel(item.mediaType),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                shadow = FloatingTextShadow
                            ),
                            color = TextSecondary
                        )
                        if (item.releaseYear.isNotEmpty()) {
                            Text(
                                text = item.releaseYear,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    shadow = FloatingTextShadow
                                ),
                                color = PureWhite.copy(alpha = 0.92f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = PureWhite.copy(alpha = 0.9f),
                                modifier = Modifier.size(14.dp)
                            )
                            val ratingText = remember(item.rating) {
                                val tenths = kotlin.math.round(item.rating * 10.0).toInt().coerceAtLeast(0)
                                "${tenths / 10}.${tenths % 10}"
                            }
                            Text(
                                text = ratingText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    shadow = FloatingTextShadow
                                ),
                                color = PureWhite
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = item.overview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            shadow = FloatingTextShadow
                        ),
                        color = PureWhite.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = handleWatchClick,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = OnWhiteButton
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(min = 136.dp)
                            .testTag("hero_watch_now_button")
                    ) {
                        Text(
                            text = strings.watchNow,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = OnWhiteButton
                        )
                    }
                }
            }
        }

        if (isLooping) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .testTag("hero_indicator_dots"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(itemCount) { idx ->
                    val isActive = activeRealIndex == idx
                    val dotColor by animateColorAsState(
                        targetValue = if (isActive) PureWhite else Color.White.copy(alpha = 0.34f),
                        animationSpec = tween(200),
                        label = "hero_dot"
                    )
                    Box(
                        modifier = Modifier
                            .size(6.5.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                val delta = idx - activeRealIndex
                                val shortest = when {
                                    delta > itemCount / 2 -> delta - itemCount
                                    delta < -itemCount / 2 -> delta + itemCount
                                    else -> delta
                                }
                                if (shortest != 0) {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            page = (pagerState.currentPage + shortest).coerceIn(0, virtualPageCount - 1),
                                            animationSpec = tween(durationMillis = 360)
                                        )
                                    }
                                }
                            }
                    )
                }
            }
        }
    }
}

/**
 * Clean floating/sticky Home top overlay:
 * - Keeps the TMDB mark AND profile badge smoothly visible while scrolling vertically
 * - Strictly transparent background (`Color.Transparent`) with ZERO dark/gray rectangular
 *   or square container card behind the TMDB mark or header!
 * - Properly mirrors across English (LTR) and Kurdish Sorani (RTL).
 */
@Composable
fun FloatingHomeHeader(
    profileName: String,
    profileColor: Color,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val initial = remember(profileName) {
        profileName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TmdbFloatingLogoMark()
            ProfileBadgeChip(
                initial = initial,
                profileName = profileName,
                profileColor = profileColor,
                onClick = onProfileClick
            )
        }

        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .testTag("home_search_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = strings.search,
                tint = PureWhite,
                modifier = Modifier.size(27.dp)
            )
        }
    }
}

/**
 * Pure floating TMDB wordmark without any dark/gray rectangular or square box background.
 */
@Composable
private fun TmdbFloatingLogoMark(modifier: Modifier = Modifier) {
    val pillGradient = remember {
        Brush.horizontalGradient(listOf(TmdbLogoGreen, TmdbLogoBlue))
    }
    Column(
        modifier = modifier
            .background(Color.Transparent)
            .padding(vertical = 2.dp)
            .testTag("tmdb_floating_mark"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "THE",
                fontSize = 10.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.labelSmall.copy(shadow = FloatingTextShadow),
                color = TmdbLogoGreen
            )
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(6.5.dp)
                    .clip(CircleShape)
                    .background(TmdbLogoBlue)
            )
        }
        Text(
            text = "MOVIE",
            fontSize = 11.sp,
            lineHeight = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            style = MaterialTheme.typography.labelSmall.copy(shadow = FloatingTextShadow),
            color = TmdbLogoGreen
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(25.dp)
                    .height(6.5.dp)
                    .clip(CircleShape)
                    .background(pillGradient)
            )
            Text(
                text = "DB",
                fontSize = 10.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.labelSmall.copy(shadow = FloatingTextShadow),
                color = TmdbLogoBlue
            )
        }
    }
}

@Composable
private fun ProfileBadgeChip(
    initial: String,
    profileName: String,
    profileColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp, horizontal = 1.dp)
            .testTag("home_profile_chip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(profileColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = PureWhite
            )
        }
        Text(
            text = profileName,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                shadow = FloatingTextShadow
            ),
            color = PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
