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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Tv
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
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
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftWhite
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay

private const val SEEK_INCREMENT_MS = 10_000L
private const val SKIP_INTRO_TARGET_MS = 85_000L
private const val DEFAULT_ENCODED_HOST = "aHR0cHM6Ly92aXhzcmMudG8="
private const val VIDSRC_EMBED_HOST = "https://vidsrc.mov"
private const val VIDSRC_ONLINE_HOST = "https://vidsrc.online"

private enum class PlayerSourceType(val displayName: String) {
    VIDSRC("VidSrc"),
    ONLINE("VidSrc Online"),
    WEB("Web Server"),
    DIRECT("Direct Stream")
}

private enum class SettingsSubView {
    MAIN,
    QUALITY,
    AUDIO,
    CAPTIONS,
    SPEED,
    SERVERS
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
    targetUrl: String,
    title: String
) {
    if (targetUrl.isBlank()) return
    val uri = Uri.parse(targetUrl)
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
    val resolvedStream = (state.resolutionState as? StreamResolutionState.Ready)?.stream
    val hasDirectStream = !resolvedStream?.streamUrl.isNullOrBlank()

    val availableSources = remember(hasValidVidSrcUrl, hasValidVidSrcOnlineUrl, hasValidStreamHost, hasDirectStream) {
        buildList {
            if (hasValidVidSrcUrl) add(PlayerSourceType.VIDSRC)
            if (hasValidVidSrcOnlineUrl) add(PlayerSourceType.ONLINE)
            if (hasValidStreamHost) add(PlayerSourceType.WEB)
            if (hasDirectStream) add(PlayerSourceType.DIRECT)
        }
    }

    var selectedSource by remember(args, hasValidVidSrcUrl, hasValidVidSrcOnlineUrl, hasValidStreamHost, hasDirectStream, startInWebMode) {
        mutableStateOf(
            when {
                hasValidVidSrcUrl -> PlayerSourceType.VIDSRC
                hasValidVidSrcOnlineUrl -> PlayerSourceType.ONLINE
                startInWebMode && hasValidStreamHost -> PlayerSourceType.WEB
                hasDirectStream -> PlayerSourceType.DIRECT
                else -> PlayerSourceType.VIDSRC
            }
        )
    }

    // Player settings state matching the reference UI
    var selectedQuality by remember { mutableStateOf("720p") }
    var selectedAudio by remember { mutableStateOf("Track 1") }
    var selectedCaptions by remember { mutableStateOf("Off") }
    var extraBuffering by remember { mutableStateOf(false) }
    var softwareDecoder by remember { mutableStateOf(false) }
    var gesturesEnabled by remember { mutableStateOf(true) }
    var keepScreenOnWhenPaused by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    val currentPositionState = remember { mutableLongStateOf(0L) }
    val bufferedPositionState = remember { mutableLongStateOf(0L) }
    val durationState = remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsSubView by remember { mutableStateOf(SettingsSubView.MAIN) }
    var lastInteractionTick by remember { mutableIntStateOf(0) }
    var initialResumeApplied by remember { mutableStateOf(false) }

    // Single locked Landscape orientation for the entire player session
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

    // Update keep-screen-on dynamically when paused if enabled in Settings
    DisposableEffect(context, isPlaying, keepScreenOnWhenPaused) {
        val window = context.findActivity()?.window
        if (window != null) {
            val shouldKeepOn = isPlaying || keepScreenOnWhenPaused
            if (shouldKeepOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose { }
    }

    val exoPlayer = remember(context, extraBuffering, softwareDecoder) {
        val minBuf = if (extraBuffering) 15_000 else 6_000
        val maxBuf = if (extraBuffering) 40_000 else 15_000
        val startBuf = if (extraBuffering) 3_000 else 1_500
        val rebuf = if (extraBuffering) 5_000 else 2_500
        val backBuf = if (extraBuffering) 10_000 else 3_000
        val targetBytes = if (extraBuffering) 28 * 1024 * 1024 else 12 * 1024 * 1024

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("FlixVisionAndroid/1.0 (Media3 Streaming Client)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuf, maxBuf, startBuf, rebuf)
            .setTargetBufferBytes(targetBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(backBuf, false)
            .build()
        val renderersFactory = DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(
                if (softwareDecoder) {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                } else {
                    DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
                }
            )
        }
        ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build().apply {
                playWhenReady = true
            }
    }

    // Apply quality max video bitrate selection to ExoPlayer when available
    LaunchedEffect(exoPlayer, selectedQuality) {
        val maxBitrate = when (selectedQuality) {
            "480p" -> 1_200_000
            "720p" -> 2_800_000
            "1080p" -> 6_000_000
            else -> Int.MAX_VALUE
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setMaxVideoBitrate(maxBitrate)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, selectedCaptions == "Off")
            .build()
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

    val isDirectSourceActive = selectedSource == PlayerSourceType.DIRECT && hasDirectStream

    LaunchedEffect(isDirectSourceActive, state.resumeLoaded, resolvedStream?.streamUrl) {
        if (!isDirectSourceActive || !state.resumeLoaded || resolvedStream == null) {
            isBuffering = false
            if (exoPlayer.mediaItemCount > 0) {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
            }
            return@LaunchedEffect
        }
        val startPos = if (!initialResumeApplied && state.savedResumeMs > 0L) {
            initialResumeApplied = true
            state.savedResumeMs
        } else {
            initialResumeApplied = true
            0L
        }
        isBuffering = true
        exoPlayer.setMediaItem(MediaItem.fromUri(resolvedStream.streamUrl), startPos)
        exoPlayer.setPlaybackSpeed(state.playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(state.playbackSpeed) {
        exoPlayer.setPlaybackSpeed(state.playbackSpeed)
    }

    val latestControlsVisible by rememberUpdatedState(controlsVisible)
    val latestIsSeeking by rememberUpdatedState(isSeeking)
    val latestDirectActive by rememberUpdatedState(isDirectSourceActive)

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (latestDirectActive && latestControlsVisible && !latestIsSeeking) {
                currentPositionState.longValue = exoPlayer.currentPosition.coerceAtLeast(0L)
                bufferedPositionState.longValue = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) durationState.longValue = dur
            }
            tick++
            if (latestDirectActive && tick % 20 == 0 && exoPlayer.duration > 0L) {
                viewModel.persistProgress(
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }
            delay(500L)
        }
    }

    LaunchedEffect(
        isDirectSourceActive,
        controlsVisible,
        controlsLocked,
        settingsOpen,
        isPlaying,
        isSeeking,
        lastInteractionTick
    ) {
        if (isDirectSourceActive &&
            controlsVisible &&
            !controlsLocked &&
            !settingsOpen &&
            isPlaying &&
            !isSeeking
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
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
        else -> "Fit"
    }

    val webStartAtSeconds = remember(args.startAtSeconds, state.savedResumeMs, state.resumeLoaded) {
        val fromDbSec = if (state.resumeLoaded && state.savedResumeMs > 5_000L) {
            state.savedResumeMs / 1000L
        } else {
            0L
        }
        if (fromDbSec > 0L) fromDbSec else args.startAtSeconds.coerceAtLeast(0L)
    }

    val activeEmbedUrl = remember(selectedSource, effectiveHost, args, webStartAtSeconds) {
        when (selectedSource) {
            PlayerSourceType.VIDSRC -> buildVidSrcEmbedUrl(args = args, startAtSeconds = webStartAtSeconds)
            PlayerSourceType.ONLINE -> buildVidSrcOnlineUrl(args = args)
            PlayerSourceType.WEB -> buildDynamicStreamUrl(
                host = effectiveHost,
                args = args,
                startAtSeconds = webStartAtSeconds
            )
            PlayerSourceType.DIRECT -> ""
        }
    }

    val externalPlayerUrl = remember(selectedSource, activeEmbedUrl, resolvedStream) {
        when {
            selectedSource == PlayerSourceType.DIRECT && resolvedStream != null -> resolvedStream.streamUrl
            activeEmbedUrl.isNotBlank() -> activeEmbedUrl
            else -> resolvedStream?.streamUrl.orEmpty()
        }
    }

    // Unified single-surface container: switching servers never swaps layout structure or flickers
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(gesturesEnabled, controlsLocked, isDirectSourceActive) {
                if (gesturesEnabled && !controlsLocked && isDirectSourceActive) {
                    var accumulatedDx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { accumulatedDx = 0f },
                        onHorizontalDrag = { _, dragAmount -> accumulatedDx += dragAmount },
                        onDragEnd = {
                            if (accumulatedDx > 80f) {
                                val dur = exoPlayer.duration
                                val maxPos = if (dur > 0L) dur else Long.MAX_VALUE
                                val target = (exoPlayer.currentPosition + SEEK_INCREMENT_MS).coerceAtMost(maxPos)
                                exoPlayer.seekTo(target)
                                currentPositionState.longValue = target
                                controlsVisible = true
                                lastInteractionTick++
                            } else if (accumulatedDx < -80f) {
                                val target = (exoPlayer.currentPosition - SEEK_INCREMENT_MS).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                currentPositionState.longValue = target
                                controlsVisible = true
                                lastInteractionTick++
                            }
                        }
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (settingsOpen) {
                    if (settingsSubView != SettingsSubView.MAIN) {
                        settingsSubView = SettingsSubView.MAIN
                    } else {
                        settingsOpen = false
                    }
                } else {
                    controlsVisible = !controlsVisible
                    lastInteractionTick++
                }
            }
            .testTag("player_screen")
    ) {
        if (isDirectSourceActive) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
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

            if (isBuffering) {
                CircularProgressIndicator(
                    color = TealAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.Center)
                )
            }
        } else if (activeEmbedUrl.isNotBlank()) {
            SeamlessEmbedSurface(
                url = activeEmbedUrl,
                isReadyToLoad = state.resumeLoaded,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Skip intro pill when within the opening window
        val currentSec = currentPositionState.longValue / 1000L
        if (isDirectSourceActive && !controlsLocked && currentSec in 5L..80L && controlsVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 74.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    .clickable {
                        val target = SKIP_INTRO_TARGET_MS.coerceAtMost(
                            exoPlayer.duration.takeIf { it > 0L } ?: SKIP_INTRO_TARGET_MS
                        )
                        exoPlayer.seekTo(target)
                        currentPositionState.longValue = target
                        lastInteractionTick++
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
                    .testTag("player_skip_intro_button")
            ) {
                Text(
                    text = "Skip intro",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = PureWhite
                )
            }
        }

        // Lock button when controls are locked
        if (controlsLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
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
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Clean unified top & bottom overlay (never changes layout when switching servers)
        AnimatedVisibility(
            visible = controlsVisible && !controlsLocked && !settingsOpen,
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
                                0.0f to Color.Black.copy(alpha = 0.72f),
                                0.25f to Color.Black.copy(alpha = 0.12f),
                                0.74f to Color.Black.copy(alpha = 0.14f),
                                1.0f to Color.Black.copy(alpha = 0.80f)
                            )
                        )
                    )
            ) {
                // Top bar: Back + Title + Subtitle on left; External Player icon on right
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
                            if (isDirectSourceActive) {
                                viewModel.persistProgress(
                                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                )
                            }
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

                    if (externalPlayerUrl.isNotBlank()) {
                        IconButton(
                            onClick = {
                                lastInteractionTick++
                                if (isDirectSourceActive) exoPlayer.pause()
                                openInExternalPlayer(context, externalPlayerUrl, args.title)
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

                // Center transport controls for direct playback
                if (isDirectSourceActive && !isBuffering) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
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

                // Bottom controls: Timeline (when direct) + Lock, Next, Aspect/Zoom, Settings
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    if (isDirectSourceActive) {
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
                                BottomActionCluster(
                                    hasNextEpisode = state.nextEpisode != null,
                                    onLock = {
                                        controlsLocked = true
                                        controlsVisible = false
                                    },
                                    onNextEpisode = {
                                        state.nextEpisode?.let { nextEp ->
                                            viewModel.persistProgress(
                                                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                                durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                            )
                                            onPlayNextEpisode(nextEp, state.activeServer)
                                        }
                                    },
                                    onCycleZoom = {
                                        lastInteractionTick++
                                        resizeMode = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                    },
                                    onOpenSettings = {
                                        settingsSubView = SettingsSubView.MAIN
                                        settingsOpen = true
                                        lastInteractionTick++
                                    }
                                )
                            }
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BottomActionCluster(
                                hasNextEpisode = state.nextEpisode != null,
                                onLock = {
                                    controlsLocked = true
                                    controlsVisible = false
                                },
                                onNextEpisode = {
                                    state.nextEpisode?.let { nextEp ->
                                        onPlayNextEpisode(nextEp, state.activeServer)
                                    }
                                },
                                onCycleZoom = {
                                    lastInteractionTick++
                                    resizeMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                },
                                onOpenSettings = {
                                    settingsSubView = SettingsSubView.MAIN
                                    settingsOpen = true
                                    lastInteractionTick++
                                }
                            )
                        }
                    }
                }
            }
        }

        // Settings Drawer matching reference layout (Quality, Audio, Captions, Speed, Servers,
        // Server with Extra Buffering, Software Decoder, Gestures, Keep screen on when paused, Manual Zoom)
        AnimatedVisibility(
            visible = settingsOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (settingsSubView != SettingsSubView.MAIN) {
                            settingsSubView = SettingsSubView.MAIN
                        } else {
                            settingsOpen = false
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(310.dp)
                        .background(Color(0xFF1A1A1A))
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (settingsSubView != SettingsSubView.MAIN) {
                                IconButton(
                                    onClick = { settingsSubView = SettingsSubView.MAIN },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = when (settingsSubView) {
                                    SettingsSubView.MAIN -> "Settings"
                                    SettingsSubView.QUALITY -> "Quality"
                                    SettingsSubView.AUDIO -> "Audio"
                                    SettingsSubView.CAPTIONS -> "Captions"
                                    SettingsSubView.SPEED -> "Speed"
                                    SettingsSubView.SERVERS -> "Servers"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = PureWhite
                            )
                        }

                        IconButton(
                            onClick = {
                                settingsOpen = false
                                settingsSubView = SettingsSubView.MAIN
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = PureWhite
                            )
                        }
                    }

                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        when (settingsSubView) {
                            SettingsSubView.MAIN -> {
                                SettingsOptionRow(
                                    icon = Icons.Filled.Hd,
                                    title = "Quality",
                                    subtitle = selectedQuality,
                                    onClick = { settingsSubView = SettingsSubView.QUALITY }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.Audiotrack,
                                    title = "Audio",
                                    subtitle = selectedAudio,
                                    onClick = { settingsSubView = SettingsSubView.AUDIO }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.ClosedCaption,
                                    title = "Captions",
                                    subtitle = selectedCaptions,
                                    onClick = { settingsSubView = SettingsSubView.CAPTIONS }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.Speed,
                                    title = "Speed",
                                    subtitle = if (state.playbackSpeed == 1.0f) "Normal" else "${state.playbackSpeed}x",
                                    onClick = { settingsSubView = SettingsSubView.SPEED }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.Tv,
                                    title = "Servers",
                                    subtitle = selectedSource.displayName,
                                    onClick = { settingsSubView = SettingsSubView.SERVERS }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.Storage,
                                    title = "Server with Extra Buffering",
                                    subtitle = if (extraBuffering) "Enabled" else "Disabled (Default)",
                                    onClick = { extraBuffering = !extraBuffering }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.DeveloperBoard,
                                    title = "Software Decoder",
                                    subtitle = if (softwareDecoder) "Enabled" else "Disabled (Default)",
                                    onClick = { softwareDecoder = !softwareDecoder }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.Swipe,
                                    title = "Gestures",
                                    subtitle = if (gesturesEnabled) "On" else "Off",
                                    onClick = { gesturesEnabled = !gesturesEnabled }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.ScreenLockPortrait,
                                    title = "Keep screen on when paused",
                                    subtitle = if (keepScreenOnWhenPaused) "On" else "Off",
                                    onClick = { keepScreenOnWhenPaused = !keepScreenOnWhenPaused }
                                )
                                SettingsOptionRow(
                                    icon = Icons.Filled.AspectRatio,
                                    title = "Manual Zoom",
                                    subtitle = resizeLabel,
                                    onClick = {
                                        resizeMode = when (resizeMode) {
                                            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                    }
                                )
                            }

                            SettingsSubView.QUALITY -> {
                                listOf("Auto", "1080p", "720p", "480p").forEach { q ->
                                    SelectableChoiceRow(
                                        label = q,
                                        selected = selectedQuality == q,
                                        onClick = {
                                            selectedQuality = q
                                            settingsSubView = SettingsSubView.MAIN
                                        }
                                    )
                                }
                            }

                            SettingsSubView.AUDIO -> {
                                listOf("Track 1", "Original").forEach { track ->
                                    SelectableChoiceRow(
                                        label = track,
                                        selected = selectedAudio == track,
                                        onClick = {
                                            selectedAudio = track
                                            settingsSubView = SettingsSubView.MAIN
                                        }
                                    )
                                }
                            }

                            SettingsSubView.CAPTIONS -> {
                                listOf("Off", "English", "Kurdish").forEach { cap ->
                                    SelectableChoiceRow(
                                        label = cap,
                                        selected = selectedCaptions == cap,
                                        onClick = {
                                            selectedCaptions = cap
                                            settingsSubView = SettingsSubView.MAIN
                                        }
                                    )
                                }
                            }

                            SettingsSubView.SPEED -> {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                    val label = if (spd == 1.0f) "Normal (1.0x)" else "${spd}x"
                                    SelectableChoiceRow(
                                        label = label,
                                        selected = state.playbackSpeed == spd,
                                        onClick = {
                                            viewModel.setPlaybackSpeed(spd)
                                            settingsSubView = SettingsSubView.MAIN
                                        }
                                    )
                                }
                            }

                            SettingsSubView.SERVERS -> {
                                availableSources.forEach { src ->
                                    SelectableChoiceRow(
                                        label = src.displayName,
                                        selected = selectedSource == src,
                                        onClick = {
                                            if (isDirectSourceActive && src != PlayerSourceType.DIRECT) {
                                                viewModel.persistProgress(
                                                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                                                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                                                )
                                            }
                                            selectedSource = src
                                            settingsSubView = SettingsSubView.MAIN
                                        }
                                    )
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
private fun BottomActionCluster(
    hasNextEpisode: Boolean,
    onLock: () -> Unit,
    onNextEpisode: () -> Unit,
    onCycleZoom: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onLock,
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

        if (hasNextEpisode) {
            IconButton(
                onClick = onNextEpisode,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("player_next_episode_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = "Next episode",
                    tint = PureWhite,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        IconButton(
            onClick = onCycleZoom,
            modifier = Modifier
                .size(36.dp)
                .testTag("player_zoom_button")
        ) {
            Icon(
                imageVector = Icons.Filled.PictureInPictureAlt,
                contentDescription = "Aspect / Zoom",
                tint = PureWhite,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onOpenSettings,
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

@Composable
private fun SettingsOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SelectableChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) TealAccent else PureWhite
        )
        if (selected) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.titleMedium,
                color = TealAccent
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SeamlessEmbedSurface(
    url: String,
    isReadyToLoad: Boolean,
    modifier: Modifier = Modifier
) {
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
                thumbColor = PureWhite,
                activeTrackColor = PureWhite,
                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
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
            text = "${formatDuration(displayedTimeMs)} • ${formatDuration(durationMs)}",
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
