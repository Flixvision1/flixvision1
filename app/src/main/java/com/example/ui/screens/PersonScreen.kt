package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.localization.LocalAppStrings
import com.example.model.MediaItem
import com.example.model.UiState
import com.example.network.FlixImageLoader
import com.example.ui.components.ErrorRetryView
import com.example.ui.components.PersonShimmerView
import com.example.ui.components.PosterCard
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.viewmodel.PersonViewModel

/**
 * Actor / Person Detail screen faithfully reproducing Screenshot 4 (Timothée Chalamet):
 * - Centered circular portrait (118.dp)
 * - Centered bold name
 * - Birthday & Place of birth metadata blocks
 * - Expandable Biography with "Read More >" toggle
 * - 3-column poster grid of combined movie & TV credits
 */
@Composable
fun PersonScreen(
    viewModel: PersonViewModel,
    onNavigateBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val portraitPx = remember(density) { with(density) { 118.dp.roundToPx() } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("person_screen")
    ) {
        when (val result = state.personState) {
            is UiState.Loading -> PersonShimmerView()
            is UiState.Error -> ErrorRetryView(
                error = result.error,
                onRetry = remember(viewModel) { { viewModel.loadPerson(forceRefresh = true) } }
            )
            is UiState.Success -> {
                val person = result.data
                var hasOverflow by remember(person.biography) { mutableStateOf(person.biography.length > 260) }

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

                    LazyVerticalGrid(
                        columns = columns,
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                    item(
                        key = "person_bio_header",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "person_header"
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(top = 34.dp, start = 6.dp, end = 6.dp, bottom = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(118.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .clip(CircleShape)
                                    .background(colors.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = colors.outline,
                                    modifier = Modifier.size(44.dp)
                                )
                                if (!person.profileUrl.isNullOrBlank()) {
                                    val request = remember(person.profileUrl, portraitPx) {
                                        FlixImageLoader.buildSizedRequest(
                                            context = context,
                                            url = person.profileUrl,
                                            widthPx = portraitPx,
                                            heightPx = portraitPx,
                                            crossfadeMs = 180
                                        )
                                    }
                                    AsyncImage(
                                        model = request,
                                        contentDescription = person.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PureWhite,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!person.birthday.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(18.dp))
                                Text(
                                    text = strings.birthday,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PureWhite
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = person.birthday,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                                    color = SoftWhite.copy(alpha = 0.88f)
                                )
                            }

                            if (!person.placeOfBirth.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = strings.placeOfBirth,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = PureWhite
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = person.placeOfBirth,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                                    color = SoftWhite.copy(alpha = 0.88f)
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = strings.biography,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Column(modifier = Modifier.animateContentSize()) {
                                Text(
                                    text = person.biography.ifBlank { strings.noBiography },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        lineHeight = 20.5.sp
                                    ),
                                    color = SoftWhite.copy(alpha = 0.90f),
                                    maxLines = if (state.isBiographyExpanded) Int.MAX_VALUE else 6,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { layout ->
                                        if (!state.isBiographyExpanded && layout.hasVisualOverflow) {
                                            hasOverflow = true
                                        }
                                    }
                                )
                                if (person.biography.isNotBlank() && (hasOverflow || state.isBiographyExpanded)) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (state.isBiographyExpanded) strings.readLess else strings.readMore,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = PureWhite,
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .clickable(onClick = viewModel::toggleBiographyExpanded)
                                            .padding(vertical = 4.dp, horizontal = 2.dp)
                                            .testTag("person_bio_toggle")
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = person.credits,
                        key = { it.uniqueKey },
                        contentType = { "poster_card" }
                    ) { credit ->
                        val onCreditClick = remember(credit.uniqueKey, onMediaClick) { { onMediaClick(credit) } }
                        PosterCard(
                            item = credit,
                            isFavorite = credit.uniqueKey in state.favoriteKeys,
                            decodeWidthDp = cardDecodeWidth,
                            onClick = onCreditClick
                        )
                    }
                }
                }
            }
        }

        // Floating top-start Back button
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .testTag("person_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.back,
                tint = PureWhite,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
