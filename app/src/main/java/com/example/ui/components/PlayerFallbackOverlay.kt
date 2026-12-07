package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import com.example.localization.LocalAppStrings
import com.example.model.StreamResolutionState
import com.example.model.StreamServer
import com.example.model.StreamUnavailableReason
import com.example.model.VideoTrailer
import com.example.model.WatchProviderSummary
import com.example.network.FlixImageLoader
import com.example.ui.theme.OnWhiteButton
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextSecondary

/**
 * Safely opens an external `https://` URL (YouTube trailer, Internet Archive embed, or TMDB
 * official watch-provider page) without instantiating any in-app WebView cache.
 */
fun openSafeExternalUrl(context: Context, rawUrl: String, fallbackError: String) {
    val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull()
    if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
        Toast.makeText(context, fallbackError, Toast.LENGTH_SHORT).show()
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, uri)
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, fallbackError, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun PlayerResolvingOverlay(
    title: String,
    subtitle: String,
    backdropUrl: String?,
    activeServer: StreamServer,
    onNavigateBack: () -> Unit,
    onOpenServerSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val accent = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("player_resolving_overlay")
    ) {
        DimmedBackdropLayer(backdropUrl = backdropUrl)

        PlayerFallbackTopBar(
            title = title,
            subtitle = subtitle,
            activeServerLabel = activeServer.name,
            onNavigateBack = onNavigateBack,
            onOpenServerSheet = onOpenServerSheet,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                color = accent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = strings.resolvingStream,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = PureWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${activeServer.name} • ${activeServer.protocolLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun PlayerUnavailableOverlay(
    title: String,
    subtitle: String,
    backdropUrl: String?,
    unavailable: StreamResolutionState.Unavailable,
    activeServer: StreamServer,
    availableServers: List<StreamServer>,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectServer: (StreamServer) -> Unit,
    onOpenServerSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary

    val icon = when (unavailable.reason) {
        StreamUnavailableReason.OFFICIAL_SOURCES_ONLY -> Icons.Filled.SmartDisplay
        StreamUnavailableReason.NO_MP4_FILE_EMBED_AVAILABLE -> Icons.AutoMirrored.Filled.OpenInNew
        StreamUnavailableReason.ACCESS_RESTRICTED -> Icons.Filled.Lock
        StreamUnavailableReason.NETWORK_ERROR -> Icons.Filled.CloudOff
        StreamUnavailableReason.NO_ARCHIVE_MATCH -> Icons.Filled.Movie
    }

    val heading = when (unavailable.reason) {
        StreamUnavailableReason.OFFICIAL_SOURCES_ONLY -> strings.officialSourcesTitle
        StreamUnavailableReason.NETWORK_ERROR -> strings.streamErrorTitle
        else -> strings.streamUnavailableTitle
    }

    val bodyText = when (unavailable.reason) {
        StreamUnavailableReason.NO_ARCHIVE_MATCH -> strings.streamUnavailableNoMatch
        StreamUnavailableReason.NO_MP4_FILE_EMBED_AVAILABLE -> strings.streamUnavailableEmbedOnly
        StreamUnavailableReason.OFFICIAL_SOURCES_ONLY -> strings.streamUnavailableOfficialOnly
        StreamUnavailableReason.ACCESS_RESTRICTED -> strings.streamUnavailableRestricted
        StreamUnavailableReason.NETWORK_ERROR -> strings.streamUnavailableNetwork
    }

    val otherServers = remember(availableServers, activeServer.id) {
        availableServers.filter { it.id != activeServer.id }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("player_unavailable_overlay")
    ) {
        DimmedBackdropLayer(backdropUrl = backdropUrl)

        PlayerFallbackTopBar(
            title = title,
            subtitle = subtitle,
            activeServerLabel = activeServer.name,
            onNavigateBack = onNavigateBack,
            onOpenServerSheet = onOpenServerSheet,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 64.dp, bottom = 16.dp, start = 20.dp, end = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceElevated.copy(alpha = 0.94f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 22.dp, vertical = 22.dp)
                    .testTag("player_unavailable_card"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PureWhite,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${activeServer.name} • ${activeServer.regionLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    textAlign = TextAlign.Center
                )

                if (!unavailable.matchedArchiveTitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${strings.matchedSourceLabel}: ${unavailable.matchedArchiveTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Primary action buttons: Trailer / Archive Embed / Retry / Switch Server
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val trailer = unavailable.trailer
                        val embedUrl = unavailable.archiveEmbedUrl

                        when {
                            trailer != null && unavailable.reason != StreamUnavailableReason.NETWORK_ERROR -> {
                                Button(
                                    onClick = {
                                        openSafeExternalUrl(context, trailer.youtubeUrl, strings.unableToOpenLink)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PureWhite,
                                        contentColor = OnWhiteButton
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("player_play_trailer_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.watchTrailerAction,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            !embedUrl.isNullOrBlank() -> {
                                Button(
                                    onClick = {
                                        openSafeExternalUrl(context, embedUrl, strings.unableToOpenLink)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PureWhite,
                                        contentColor = OnWhiteButton
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("player_open_embed_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.openArchiveEmbedAction,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = onRetry,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PureWhite,
                                        contentColor = OnWhiteButton
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("player_retry_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.retry,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenServerSheet,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("player_unavailable_switch_server_button")
                        ) {
                            Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.switchServerAction,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Show secondary Archive Embed CTA when Trailer took the primary slot
                    if (unavailable.trailer != null && !unavailable.archiveEmbedUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                openSafeExternalUrl(context, unavailable.archiveEmbedUrl, strings.unableToOpenLink)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("player_open_embed_secondary_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.openArchiveEmbedAction)
                        }
                    }

                    // Show secondary Trailer button on network error if cached TMDB trailer exists
                    if (unavailable.trailer != null && unavailable.reason == StreamUnavailableReason.NETWORK_ERROR) {
                        OutlinedButton(
                            onClick = {
                                openSafeExternalUrl(context, unavailable.trailer.youtubeUrl, strings.unableToOpenLink)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("player_play_trailer_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.watchTrailerAction)
                        }
                    }
                }

                // Quick one-tap alternative servers
                if (otherServers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = otherServers,
                            key = { it.id },
                            contentType = { "fallback_server_chip" }
                        ) { server ->
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.09f))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                    .clickable { onSelectServer(server) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("player_quick_server_${server.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${server.name} (${server.qualityLabel})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = SoftWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // TMDB Watch Providers (legal streaming / free / rent / buy sources)
                val providers = unavailable.watchProviders
                if (providers != null && providers.hasAny) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                    Spacer(modifier = Modifier.height(12.dp))
                    WatchProvidersSection(
                        summary = providers,
                        onOpenLink = { link ->
                            openSafeExternalUrl(context, link, strings.unableToOpenLink)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerRuntimeErrorOverlay(
    errorDetail: String?,
    trailer: VideoTrailer?,
    archiveEmbedUrl: String?,
    activeServer: StreamServer,
    availableServers: List<StreamServer>,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectServer: (StreamServer) -> Unit,
    onOpenServerSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val backups = remember(availableServers, activeServer.id) {
        availableServers.filter { it.id != activeServer.id }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceElevated)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .padding(22.dp)
                .testTag("player_error_card"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = TealAccent,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.streamErrorTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PureWhite,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.streamErrorHint,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            if (!errorDetail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = errorDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhite,
                        contentColor = OnWhiteButton
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("player_retry_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.retry)
                }

                OutlinedButton(
                    onClick = onOpenServerSheet,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TealAccent),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("player_error_switch_server_button")
                ) {
                    Icon(Icons.Filled.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.switchServerAction)
                }
            }

            if (trailer != null || !archiveEmbedUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (trailer != null) {
                        OutlinedButton(
                            onClick = {
                                openSafeExternalUrl(context, trailer.youtubeUrl, strings.unableToOpenLink)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftWhite),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("player_error_trailer_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.watchTrailerAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (!archiveEmbedUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                openSafeExternalUrl(context, archiveEmbedUrl, strings.unableToOpenLink)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftWhite),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("player_error_embed_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.openArchiveEmbedAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (backups.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    backups.take(2).forEach { backup ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.09f))
                                .clickable { onSelectServer(backup) }
                                .padding(vertical = 8.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${backup.name} (${backup.qualityLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .size(48.dp)
                .testTag("player_error_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.back,
                tint = PureWhite
            )
        }
    }
}

@Composable
private fun WatchProvidersSection(
    summary: WatchProviderSummary,
    onOpenLink: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val allProviders = remember(summary) { summary.allUniqueProviders }
    val watchLink = summary.tmdbWatchLink

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "${strings.whereToWatchLabel} (${summary.regionCode})",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SoftWhite
        )

        if (allProviders.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = allProviders,
                    key = { it.id },
                    contentType = { "watch_provider_pill" }
                ) { provider ->
                    val pillModifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .let { base ->
                            if (!watchLink.isNullOrBlank()) {
                                base.clickable { onOpenLink(watchLink) }
                            } else base
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)

                    Row(
                        modifier = pillModifier,
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = provider.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!watchLink.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .clickable { onOpenLink(watchLink) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("player_tmdb_watch_page_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    tint = TealAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.viewAllProvidersAction,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = TealAccent
                )
            }
        }
    }
}

@Composable
private fun PlayerFallbackTopBar(
    title: String,
    subtitle: String,
    activeServerLabel: String,
    onNavigateBack: () -> Unit,
    onOpenServerSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("player_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = strings.back,
                tint = PureWhite,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, TealAccent.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenServerSheet)
                .padding(horizontal = 12.dp, vertical = 7.dp)
                .testTag("player_server_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Dns,
                contentDescription = strings.switchServerAction,
                tint = TealAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = activeServerLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PureWhite,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DimmedBackdropLayer(backdropUrl: String?) {
    val context = LocalContext.current
    if (!backdropUrl.isNullOrBlank()) {
        // Memory-only (CachePolicy.DISABLED for disk) to preserve the strict 12 MB image cache cap
        val request = remember(backdropUrl) {
            FlixImageLoader.buildSizedRequest(
                context = context,
                url = backdropUrl,
                widthPx = 640,
                heightPx = 360,
                crossfadeMs = 150,
                allowRgb565 = true,
                maxDimensionPx = 780,
                diskCachePolicy = CachePolicy.DISABLED
            )
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.28f,
            modifier = Modifier.fillMaxSize()
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Black.copy(alpha = 0.58f),
                        Color.Black.copy(alpha = 0.86f)
                    )
                )
            )
    )
}
