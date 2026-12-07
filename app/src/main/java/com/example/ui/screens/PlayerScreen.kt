package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.localization.LocalAppStrings
import com.example.model.EpisodeItem
import com.example.model.MediaType
import com.example.model.PlayerLaunchArgs
import com.example.model.StreamResolutionState
import com.example.model.StreamServer
import com.example.ui.components.PlayerRuntimeErrorOverlay
import com.example.ui.theme.OnWhiteButton
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay

private const val SEEK_INCREMENT_MS = 10_000L
private const val PLAYER_MIN_BUFFER_MS = 6_000
private const val PLAYER_MAX_BUFFER_MS = 15_000
private const val PLAYER_START_BUFFER_MS = 1_500
private const val PLAYER_REBUFFER_MS = 2_500
private const val PLAYER_BACK_BUFFER_MS = 3_000
private const val PLAYER_TARGET_BUFFER_BYTES = 12 * 1024 * 1024
private const val DEFAULT_ENCODED_HOST = "aHR0cHM6Ly92aXhzcmMudG8="
private const val VIDSRC_EMBED_HOST = "https://vidsrc.mov"
private const val VIDSRC_ONLINE_HOST = "https://vidsrc.online"

private enum class ActivePlayerMode(val label: String) {
    VIDSRC("VidSrc"),
    ONLINE("VidSrc Online"),
    WEB("Web Embed"),
    EXO("ExoPlayer")
}

private fun resolveDefaultStreamHost(): String = runCatching {
    String(Base64.decode(DEFAULT_ENCODED_HOST, Base64.DEFAULT), Charsets.UTF_8).trim()
}.getOrDefault("")

fun buildDynamicStreamUrl(
    host: String,
    args: PlayerLaunchArgs,
    startAtSeconds: Long = 0L
): String {
    if (args.tmdbId <= 0) return ""
    val cleaned = host.trim().trimEnd('/')
    if (cleaned.isBlank() || cleaned.any { it.isWhitespace() }) return ""
    val normalizedBase = when {
        cleaned.startsWith("https://", ignoreCase = true) -> cleaned
        cleaned.contains("://") -> return ""
        else -> "https://$cleaned"
    }
    val baseUri = Uri.parse(normalizedBase)
    val parsedHost = baseUri.host?.lowercase()
    val isRestrictedHost = parsedHost == null ||
        parsedHost == "localhost" ||
        parsedHost == "0.0.0.0" ||
        parsedHost == "::1" ||
        parsedHost == "[::1]" ||
        parsedHost.startsWith("127.") ||
        parsedHost.startsWith("169.254.")
    if (baseUri.scheme?.lowercase() != "https" ||
        parsedHost.isNullOrBlank() ||
        isRestrictedHost ||
        !baseUri.userInfo.isNullOrEmpty() ||
        baseUri.query != null ||
        baseUri.fragment != null
    ) {
        return ""
    }
    val builder = baseUri.buildUpon()
    if (args.mediaType == MediaType.TV) {
        builder
            .appendPath("tv")
            .appendPath(args.tmdbId.toString())
            .appendPath(args.routeSeason.toString())
            .appendPath(args.routeEpisode.toString())
    } else {
        builder
            .appendPath("movie")
            .appendPath(args.tmdbId.toString())
    }
    builder.appendQueryParameter("autoplay", "true")
    if (startAtSeconds > 0L) {
        builder.appendQueryParameter("startAt", startAtSeconds.toString())
    }
    return builder.build().toString()
}

fun buildVidSrcEmbedUrl(
    args: PlayerLaunchArgs,
    startAtSeconds: Long = 0L
): String {
    if (args.tmdbId <= 0) return ""
    val baseUri = Uri.parse(VIDSRC_EMBED_HOST)
    val builder = baseUri.buildUpon().appendPath("embed")
    if (args.mediaType == MediaType.TV) {
        builder
            .appendPath("tv")
            .appendPath(args.tmdbId.toString())
            .appendPath(args.routeSeason.toString())
            .appendPath(args.routeEpisode.toString())
    } else {
        builder
            .appendPath("movie")
            .appendPath(args.tmdbId.toString())
    }
    if (startAtSeconds > 0L) {
        builder.appendQueryParameter("startAt", startAtSeconds.toString())
    }
    return builder.build().toString()
}

fun buildVidSrcOnlineUrl(
    args: PlayerLaunchArgs
): String {
    if (args.tmdbId <= 0) return ""
    val baseUri = Uri.parse(VIDSRC_ONLINE_HOST)
    val builder = baseUri.buildUpon().appendPath("embed")
    if (args.mediaType == MediaType.TV) {
        builder
            .appendPath("tv")
            .appendPath(args.tmdbId.toString())
            .appendPath(args.routeSeason.toString())
            .appendPath(args.routeEpisode.toString())
    } else {
        builder
            .appendPath("movie")
            .appendPath(args.tmdbId.toString())
    }
    return builder.build().toString()
}

private fun openInExternalPlayer(
    context: Context,
    streamUrl: String,
    title: String
) {
    if (streamUrl.isBlank()) return
    val uri = Uri.parse(streamUrl)
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/*")
        putExtra(Intent.EXTRA_TITLE, title)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(viewIntent, "Open with external player").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
        .onFailure {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    args: PlayerLaunchArgs,
    viewModel: PlayerViewModel,
    autoPlayNextEpisode: Boolean,
    onNavigateBack: () -> Unit,
    onPlayNextEpisode: (EpisodeItem, StreamServer) -> Unit,
    modifier: Modifier = Modifier,
    streamHost: String = "",
    startInWebMode: Boolean = true
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val effectiveHost = remember(streamHost) {
        streamHost.ifBlank { resolveDefaultStreamHost() }
    }
    val hasValidStreamHost = remember(effectiveHost, args) {
        buildDynamicStreamUrl(effectiveHost, args, 0L).isNotBlank()
    }
    val hasValidVidSrcUrl = remember(args) {
        buildVidSrcEmbedUrl(args, 0L).isNotBlank()
    }
    val hasValidVidSrcOnlineUrl = remember(args) {
        buildVidSrcOnlineUrl(args).isNotBlank()
    }

    var activeMode by remember(args, hasValidVidSrcUrl, hasValidVidSrcOnlineUrl, hasValidStreamHost, startInWebMode) {
        mutableStateOf(
            when {
                hasValidVidSrcUrl -> ActivePlayerMode.VIDSRC
                hasValidVidSrcOnlineUrl -> ActivePlayerMode.ONLINE
                startInWebMode && hasValidStreamHost -> ActivePlayerMode.WEB
                else -> ActivePlayerMode.EXO
            }
        )
    }
    val useWebEmbed = activeMode != ActivePlayerMode.EXO

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    val currentPositionState = remember { mutableLongStateOf(0L) }
    val bufferedPositionState = remember { mutableLongStateOf(0L) }
    val durationState = remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var settingsDrawerOpen by remember { mutableStateOf(false) }
    var lastInteractionTick by remember { mutableIntStateOf(0) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var reloadCounter by remember { mutableIntStateOf(0) }
    var pendingSeekMs by remember { mutableLongStateOf(0L) }
    var initialResumeApplied by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val activity = context.findActivity()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val exoPlayer = remember(context) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("FlixVisionAndroid/1.0 (Media3 Streaming Client)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(14_000)
            .setReadTimeoutMs(18_000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                PLAYER_MIN_BUFFER_MS,
                PLAYER_MAX_BUFFER_MS,
                PLAYER_START_BUFFER_MS,
                PLAYER_REBUFFER_MS
            )
            .setTargetBufferBytes(PLAYER_TARGET_BUFFER_BYTES)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(PLAYER_BACK_BUFFER_MS, false)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build().apply {
                playWhenReady = true
            }
    }

    val latestActiveServer by rememberUpdatedState(state.activeServer)
    val latestNextEpisode by rememberUpdatedState(state.nextEpisode)
    val latestAutoPlayNext by rememberUpdatedState(autoPlayNextEpisode)
    val latestOnPlayNext by rememberUpdatedState(onPlayNextEpisode)

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    durationState.longValue = exoPlayer.duration.coerceAtLeast(0L)
                } else if (playbackState == Player.STATE_ENDED) {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    viewModel.persistProgress(positionMs = dur, durationMs = dur)
                    val next = latestNextEpisode
                    if (latestAutoPlayNext && next != null) {
                        latestOnPlayNext(next, latestActiveServer)
                    } else {
                        controlsVisible = true
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                controlsVisible = true
                playbackError = error.localizedMessage ?: error.errorCodeName
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.persistProgress(
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
                exoPlayer.pause()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                context.findActivity()?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.persistProgress(
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            )
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    val resolvedStream = (state.resolutionState as? StreamResolutionState.Ready)?.stream

    LaunchedEffect(useWebEmbed, state.resumeLoaded, state.resolutionState, reloadCounter) {
        if (useWebEmbed) {
            playbackError = null
            isBuffering = false
            if (exoPlayer.mediaItemCount > 0) {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
            }
            return@LaunchedEffect
        }
        when (val resolution = state.resolutionState) {
            is StreamResolutionState.Resolving -> {
                playbackError = null
                isBuffering = false
                if (exoPlayer.mediaItemCount > 0) {
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                }
            }

            is StreamResolutionState.Unavailable -> {
                playbackError = null
                isBuffering = false
                isPlaying = false
                controlsVisible = true
                if (exoPlayer.mediaItemCount > 0) {
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                }
            }

            is StreamResolutionState.Ready -> {
                if (!state.resumeLoaded) return@LaunchedEffect
                val startPos = when {
                    pendingSeekMs > 0L -> pendingSeekMs.also { pendingSeekMs = 0L }
                    !initialResumeApplied && state.savedResumeMs > 0L -> {
                        initialResumeApplied = true
                        state.savedResumeMs
                    }
                    else -> {
                        initialResumeApplied = true
                        0L
                    }
                }
                playbackError = null
                isBuffering = true
                exoPlayer.setMediaItem(MediaItem.fromUri(resolution.stream.streamUrl), startPos)
                exoPlayer.setPlaybackSpeed(state.playbackSpeed)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        }
    }

    LaunchedEffect(state.playbackSpeed) {
        exoPlayer.setPlaybackSpeed(state.playbackSpeed)
    }

    LaunchedEffect(useWebEmbed, controlsVisible, exoPlayer) {
        if (!useWebEmbed && controlsVisible && !isSeeking) {
            currentPositionState.longValue = exoPlayer.currentPosition.coerceAtLeast(0L)
            bufferedPositionState.longValue = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L) durationState.longValue = dur
        }
    }

    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestIsSeeking by rememberUpdatedState(isSeeking)
    val latestUseWebEmbed by rememberUpdatedState(useWebEmbed)
    val latestSettingsOpen by rememberUpdatedState(settingsDrawerOpen)

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!latestUseWebEmbed && latestControlsVisible && !latestIsSeeking) {
                currentPositionState.longValue = exoPlayer.currentPosition.coerceAtLeast(0L)
                bufferedPositionState.longValue = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) durationState.longValue = dur
            }
            tick++
            if (!latestUseWebEmbed && tick % 20 == 0 && exoPlayer.duration > 0L) {
                viewModel.persistProgress(
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }
            delay(500L)
        }
    }

    LaunchedEffect(
        useWebEmbed,
        controlsVisible,
        controlsLocked,
        settingsDrawerOpen,
        isPlaying,
        isSeeking,
        playbackError,
        state.resolutionState,
        lastInteractionTick
    ) {
        if (!useWebEmbed &&
            controlsVisible &&
            !controlsLocked &&
            !settingsDrawerOpen &&
            isPlaying &&
            !isSeeking &&
            playbackError == null &&
            state.resolutionState is StreamResolutionState.Ready
        ) {
            delay(4_200L)
            controlsVisible = false
        }
    }

    val subtitleText = remember(args) {
        if (args.mediaType == MediaType.TV && args.seasonNumber != null && args.episodeNumber != null) {
            val base = "S${args.seasonNumber}:E${args.episodeNumber}"
            if (!args.episodeTitle.isNullOrBlank()) "$base • ${args.episodeTitle}" else base
        } else {
            args.releaseYear
        }
    }

    val resizeLabel = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> strings.aspectFill
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> strings.aspectZoom
        else -> strings.aspectFit
    }

    val webStartAtSeconds = remember(args.startAtSeconds, state.savedResumeMs, state.resumeLoaded) {
        val fromDbSec = if (state.resumeLoaded && state.savedResumeMs > 5_000L) {
            state.savedResumeMs / 1000L
        } else {
            0L
        }
        if (fromDbSec > 0L) fromDbSec else args.startAtSeconds.coerceAtLeast(0L)
    }

    val currentEmbedUrl = remember(activeMode, effectiveHost, args, webStartAtSeconds, reloadCounter) {
        when (activeMode) {
            ActivePlayerMode.VIDSRC -> buildVidSrcEmbedUrl(args = args, startAtSeconds = webStartAtSeconds)
            ActivePlayerMode.ONLINE -> buildVidSrcOnlineUrl(args = args)
            ActivePlayerMode.WEB -> buildDynamicStreamUrl(
                host = effectiveHost,
                args = args,
                startAtSeconds = webStartAtSeconds
            )
            ActivePlayerMode.EXO -> ""
        }
    }

    val externalStreamTarget = remember(activeMode, currentEmbedUrl, resolvedStream) {
        when {
            activeMode == ActivePlayerMode.EXO && resolvedStream != null -> resolvedStream.streamUrl
            currentEmbedUrl.isNotBlank() -> currentEmbedUrl
            else -> resolvedStream?.streamUrl.orEmpty()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (settingsDrawerOpen) {
                    settingsDrawerOpen = false
                } else {
                    controlsVisible = !controlsVisible
                    lastInteractionTick++
                }
            }
            .testTag("player_screen")
    ) {
        if (useWebEmbed && currentEmbedUrl.isNotBlank()) {
            CleanWebPlayerView(
                url = currentEmbedUrl,
                isReadyToLoad = state.resumeLoaded,
                title = args.title,
                subtitle = subtitleText,
                externalUrl = externalStreamTarget,
                onNavigateBack = onNavigateBack,
                onOpenExternal = { openInExternalPlayer(context, externalStreamTarget, args.title) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) view.player = exoPlayer
                    if (view.resizeMode != resizeMode) view.resizeMode = resizeMode
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("exo_player_view")
            )

            if (resolvedStream != null && isBuffering && playbackError == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = TealAccent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "${strings.buffering} (${resolvedStream.qualityBadge})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftWhite
                    )
                }
            }

            if (controlsLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable {
                            controlsLocked = false
                            controlsVisible = true
                            lastInteractionTick++
                        }
                        .padding(10.dp)
                        .testTag("player_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Unlock controls",
                        tint = TealAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = resolvedStream != null && controlsVisible && !controlsLocked && playbackError == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.78f),
                                    0.25f to Color.Black.copy(alpha = 0.16f),
                                    0.72f to Color.Black.copy(alpha = 0.20f),
                                    1.0f to Color.Black.copy(alpha = 0.86f)
                                )
                            )
                        )
                ) {
                    // Clean top bar: Back + Title/Year on left, External Player button on right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.persistProgress(
                                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                )
                                onNavigateBack()
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                tint = PureWhite,
                                modifier = Modifier.size(25.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = args.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitleText.isNotBlank()) {
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (externalStreamTarget.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    lastInteractionTick++
                                    exoPlayer.pause()
                                    openInExternalPlayer(context, externalStreamTarget, args.title)
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("player_external_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = "External player",
                                    tint = PureWhite,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Center transport controls: Rewind 10s, Play/Pause, Forward 10s
                    if (!isBuffering) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(34.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    lastInteractionTick++
                                    val target = (exoPlayer.currentPosition - SEEK_INCREMENT_MS).coerceAtLeast(0L)
                                    exoPlayer.seekTo(target)
                                    currentPositionState.longValue = target
                                },
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("player_rewind_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay10,
                                    contentDescription = "Rewind 10 seconds",
                                    tint = PureWhite,
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    lastInteractionTick++
                                    if (exoPlayer.isPlaying) {
                                        exoPlayer.pause()
                                        viewModel.persistProgress(
                                            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                            durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                        )
                                    } else {
                                        if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                            exoPlayer.seekTo(0L)
                                        }
                                        exoPlayer.play()
                                    }
                                },
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Play or pause",
                                    tint = PureWhite,
                                    modifier = Modifier.size(42.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    lastInteractionTick++
                                    val dur = exoPlayer.duration
                                    val maxPos = if (dur > 0L) dur else Long.MAX_VALUE
                                    val target = (exoPlayer.currentPosition + SEEK_INCREMENT_MS).coerceAtMost(maxPos)
                                    exoPlayer.seekTo(target)
                                    currentPositionState.longValue = target
                                },
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("player_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forward10,
                                    contentDescription = "Forward 10 seconds",
                                    tint = PureWhite,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    // Bottom bar: Timeline + Time on left, Lock + Next Episode + Settings on right
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        PlayerTimelineSection(
                            currentPositionProvider = { currentPositionState.longValue },
                            bufferedPositionProvider = { bufferedPositionState.longValue },
                            durationProvider = { durationState.longValue },
                            onSeekActiveChanged = { active ->
                                isSeeking = active
                                lastInteractionTick++
                            },
                            onSeekCommit = { targetMs, durMs ->
                                exoPlayer.seekTo(targetMs)
                                currentPositionState.longValue = targetMs
                                viewModel.persistProgress(targetMs, durMs)
                                isSeeking = false
                                lastInteractionTick++
                            },
                            trailingActions = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            controlsLocked = true
                                            controlsVisible = false
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("player_lock_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LockOpen,
                                            contentDescription = "Lock controls",
                                            tint = PureWhite,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    state.nextEpisode?.let { nextEp ->
                                        IconButton(
                                            onClick = {
                                                viewModel.persistProgress(
                                                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                                )
                                                onPlayNextEpisode(nextEp, state.activeServer)
                                            },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("player_next_episode_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SkipNext,
                                                contentDescription = strings.nextEpisode,
                                                tint = PureWhite,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            settingsDrawerOpen = true
                                            lastInteractionTick++
                                        },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("player_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = "Settings",
                                            tint = PureWhite,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // Clean side Settings drawer for player mode, speed, aspect, and external player
            AnimatedVisibility(
                visible = settingsDrawerOpen,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.50f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { settingsDrawerOpen = false }
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(290.dp)
                            .background(Color(0xFF181818))
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Settings",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = PureWhite
                            )
                            IconButton(
                                onClick = { settingsDrawerOpen = false },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close",
                                    tint = PureWhite
                                )
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                        SettingsRowItem(
                            title = "Source / Player",
                            value = activeMode.label,
                            onClick = {
                                val modes = buildList {
                                    if (hasValidVidSrcUrl) add(ActivePlayerMode.VIDSRC)
                                    if (hasValidVidSrcOnlineUrl) add(ActivePlayerMode.ONLINE)
                                    if (hasValidStreamHost) add(ActivePlayerMode.WEB)
                                    add(ActivePlayerMode.EXO)
                                }
                                if (modes.size > 1) {
                                    val idx = modes.indexOf(activeMode)
                                    val nextMode = modes[(idx + 1) % modes.size]
                                    if (nextMode != ActivePlayerMode.EXO) {
                                        viewModel.persistProgress(
                                            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                            durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                        )
                                    }
                                    activeMode = nextMode
                                }
                            }
                        )

                        SettingsRowItem(
                            title = "Speed",
                            value = "${state.playbackSpeed}x",
                            onClick = { viewModel.cyclePlaybackSpeed() }
                        )

                        SettingsRowItem(
                            title = "Aspect Ratio",
                            value = resizeLabel,
                            onClick = {
                                resizeMode = when (resizeMode) {
                                    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                    AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                }
                            }
                        )

                        if (externalStreamTarget.isNotBlank()) {
                            SettingsRowItem(
                                title = "External Player",
                                value = "Open",
                                onClick = {
                                    settingsDrawerOpen = false
                                    exoPlayer.pause()
                                    openInExternalPlayer(context, externalStreamTarget, args.title)
                                }
                            )
                        }
                    }
                }
            }

            if (playbackError != null) {
                PlayerRuntimeErrorOverlay(
                    errorDetail = playbackError,
                    trailer = resolvedStream?.trailer,
                    archiveEmbedUrl = resolvedStream?.archiveEmbedUrl,
                    activeServer = state.activeServer,
                    availableServers = state.availableServers,
                    onNavigateBack = onNavigateBack,
                    onRetry = {
                        pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                        reloadCounter++
                    },
                    onSelectServer = { backup ->
                        pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                        viewModel.selectServer(backup)
                    },
                    onOpenServerSheet = {}
                )
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = PureWhite
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = TealAccent
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondary
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CleanWebPlayerView(
    url: String,
    isReadyToLoad: Boolean,
    title: String,
    subtitle: String,
    externalUrl: String,
    onNavigateBack: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val allowedHost = remember(url) { Uri.parse(url).host?.lowercase().orEmpty() }
    val latestAllowedHost by rememberUpdatedState(allowedHost)
    var pageLoading by remember(url) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedUrl by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                loadUrl("about:blank")
                clearCache(true)
                clearHistory()
                clearFormData()
                removeAllViews()
                destroy()
            }
            webViewRef = null
            lastLoadedUrl = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isReadyToLoad) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.BLACK)
                        keepScreenOn = true
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            allowFileAccess = false
                            allowContentAccess = false
                            setSupportMultipleWindows(false)
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                safeBrowsingEnabled = true
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageLoading = newProgress < 100
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val targetUri = request?.url ?: return true
                                if (targetUri.scheme?.lowercase() != "https") return true
                                val expectedHost = latestAllowedHost
                                if (request.isForMainFrame && expectedHost.isNotBlank()) {
                                    val targetHost = targetUri.host?.lowercase().orEmpty()
                                    val isAllowed = targetHost == expectedHost ||
                                        targetHost.endsWith(".$expectedHost")
                                    if (!isAllowed) return true
                                }
                                return false
                            }

                            override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                                pageLoading = false
                            }
                        }
                        loadUrl(url)
                        lastLoadedUrl = url
                        webViewRef = this
                    }
                },
                update = { view ->
                    webViewRef = view
                    if (lastLoadedUrl != url) {
                        pageLoading = true
                        view.clearCache(true)
                        view.loadUrl(url)
                        lastLoadedUrl = url
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("player_web_view")
            )
        }

        if (!isReadyToLoad || pageLoading) {
            CircularProgressIndicator(
                color = TealAccent,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .size(44.dp)
                    .align(Alignment.Center)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("player_web_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.back,
                    tint = PureWhite,
                    modifier = Modifier.size(25.dp)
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

            IconButton(
                onClick = {
                    webViewRef?.let { view ->
                        pageLoading = true
                        view.clearCache(true)
                        view.loadUrl(url)
                        lastLoadedUrl = url
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .testTag("player_web_reload_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = strings.retry,
                    tint = PureWhite,
                    modifier = Modifier.size(21.dp)
                )
            }

            if (externalUrl.isNotBlank()) {
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("player_web_external_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = "External player",
                        tint = PureWhite,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerTimelineSection(
    currentPositionProvider: () -> Long,
    bufferedPositionProvider: () -> Long,
    durationProvider: () -> Long,
    onSeekActiveChanged: (Boolean) -> Unit,
    onSeekCommit: (targetMs: Long, durationMs: Long) -> Unit,
    trailingActions: @Composable () -> Unit
) {
    var localSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    val currentPosMs = currentPositionProvider()
    val bufferedPosMs = bufferedPositionProvider()
    val durationMs = durationProvider()

    val displayedFraction = if (localSeeking) {
        seekFraction
    } else if (durationMs > 0L) {
        (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val displayedTimeMs = if (localSeeking && durationMs > 0L) {
        (seekFraction * durationMs).toLong()
    } else currentPosMs

    val bufferedFraction = if (durationMs > 0L) {
        (bufferedPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 8.dp)
                .fillMaxWidth(bufferedFraction)
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.35f))
        )
        Slider(
            value = displayedFraction,
            onValueChange = { fraction ->
                if (!localSeeking) {
                    localSeeking = true
                    onSeekActiveChanged(true)
                }
                seekFraction = fraction
            },
            onValueChangeFinished = {
                localSeeking = false
                if (durationMs > 0L) {
                    onSeekCommit((seekFraction * durationMs).toLong(), durationMs)
                } else {
                    onSeekActiveChanged(false)
                }
            },
            colors = SliderDefaults.colors(
                thumbColor = TealAccent,
                activeTrackColor = TealAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_timeline_slider")
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${formatDuration(displayedTimeMs)} / ${formatDuration(durationMs)}",
            style = MaterialTheme.typography.labelMedium,
            color = SoftWhite
        )
        trailingActions()
    }
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return buildString(8) {
        if (hours > 0L) {
            append(hours)
            append(':')
        }
        if (minutes < 10L) append('0')
        append(minutes)
        append(':')
        if (seconds < 10L) append('0')
        append(seconds)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
