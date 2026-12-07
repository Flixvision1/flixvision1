package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MediaItem
import com.example.ui.theme.PureWhite

/**
 * Horizontal poster carousel with stable item keys, contentType, pre-sized decoding,
 * and consistent card height (via fixed 2:3 aspect ratio + locked 2-line title inside PosterCard)
 * so lower sections never jump vertically while scrolling horizontally.
 */
@Composable
fun MediaCarouselRow(
    title: String,
    items: List<MediaItem>,
    favoriteKeys: Set<String>,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 128.dp,
    showProgress: Boolean = false
) {
    if (items.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Normal
            ),
            color = PureWhite,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = items,
                key = { it.uniqueKey },
                contentType = { "poster_card" }
            ) { media ->
                val isFav = media.uniqueKey in favoriteKeys
                val handleClick = remember(media.uniqueKey, onItemClick) {
                    { onItemClick(media) }
                }
                PosterCard(
                    item = media,
                    isFavorite = isFav,
                    decodeWidthDp = cardWidth,
                    showProgress = showProgress,
                    onClick = handleClick,
                    modifier = Modifier.width(cardWidth)
                )
            }
        }
    }
}
