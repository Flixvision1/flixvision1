package com.example.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.localization.LocalAppStrings
import com.example.model.DefaultStreamServers
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.PlayerLaunchArgs
import com.example.model.UserPreferences
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PersonScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.FlixVisionTheme
import com.example.viewmodel.AppSettingsViewModel
import com.example.viewmodel.CatalogViewModel
import com.example.viewmodel.DetailViewModel
import com.example.viewmodel.FlixAppContainer
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.PersonViewModel
import com.example.viewmodel.PlayerViewModel
import com.example.viewmodel.SearchViewModel
import com.example.viewmodel.WatchlistViewModel
import com.example.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

object FlixRoutes {
    const val HOME = "home_screen"
    const val MOVIES = "movies_screen"
    const val TV_SHOWS = "tv_shows_screen"
    const val FAVORITES = "watchlist_screen"
    const val SETTINGS = "settings_screen"
    const val SEARCH = "search_screen"
    const val DETAIL = "detail_screen/{mediaType}/{mediaId}"
    const val PERSON = "person_screen/{personId}"
    const val PLAYER =
        "player_screen/{mediaType}/{mediaId}?title={title}&origTitle={origTitle}&poster={poster}&backdrop={backdrop}&year={year}&rating={rating}&season={season}&episode={episode}&epTitle={epTitle}&startAt={startAt}&serverId={serverId}"

    fun detail(mediaType: MediaType, mediaId: Int): String =
        "detail_screen/${mediaType.apiValue}/$mediaId"

    fun person(personId: Int): String = "person_screen/$personId"

    fun player(args: PlayerLaunchArgs): String = buildString {
        append("player_screen/${args.mediaType.apiValue}/${args.tmdbId}")
        append("?title=${Uri.encode(args.title)}")
        append("&origTitle=${Uri.encode(args.originalTitle)}")
        append("&poster=${Uri.encode(args.posterUrl.orEmpty())}")
        append("&backdrop=${Uri.encode(args.backdropUrl.orEmpty())}")
        append("&year=${Uri.encode(args.releaseYear)}")
        append("&rating=${args.rating}")
        append("&season=${args.routeSeason}")
        append("&episode=${args.routeEpisode}")
        append("&epTitle=${Uri.encode(args.episodeTitle.orEmpty())}")
        append("&startAt=${args.startAtSeconds.coerceAtLeast(0L)}")
        append("&serverId=${Uri.encode(args.initialServerId)}")
    }
}

@Immutable
private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isStatic: Boolean = false
)

@Immutable
private data class HaloTokens(
    val home: Int = 0,
    val movies: Int = 0,
    val tvShows: Int = 0,
    val favorites: Int = 0
) {
    fun tokenFor(route: String): Int = when (route) {
        FlixRoutes.HOME -> home
        FlixRoutes.MOVIES -> movies
        FlixRoutes.TV_SHOWS -> tvShows
        FlixRoutes.FAVORITES -> favorites
        else -> 0
    }
}

@Composable
fun FlixVisionApp(container: FlixAppContainer) {
    val settingsViewModel: AppSettingsViewModel = viewModel(
        factory = viewModelFactory { AppSettingsViewModel(container.repository) }
    )
    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()

    FlixVisionTheme(
        language = preferences.language,
        themeOption = preferences.appTheme
    ) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val strings = LocalAppStrings.current
        val view = LocalView.current

        // Apply user-selected Immersive Mode ONLY when actually toggled or leaving Player,
        // avoiding redundant system-bar show() calls that can nudge WindowInsets/backdrops on tap/Back.
        var lastAppliedImmersive by remember { mutableStateOf<Boolean?>(null) }
        var wasInPlayer by remember { mutableStateOf(false) }
        LaunchedEffect(preferences.immersiveMode, currentRoute) {
            if (currentRoute == FlixRoutes.PLAYER) {
                wasInPlayer = true
                return@LaunchedEffect
            }
            val needsUpdate = wasInPlayer ||
                (lastAppliedImmersive == null && preferences.immersiveMode) ||
                (lastAppliedImmersive != null && lastAppliedImmersive != preferences.immersiveMode)
            lastAppliedImmersive = preferences.immersiveMode
            wasInPlayer = false
            if (!needsUpdate) return@LaunchedEffect

            val window = view.context.findActivity()?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (preferences.immersiveMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }

        val tabs = remember(strings) {
            listOf(
                TopLevelTab(
                    route = FlixRoutes.HOME,
                    label = strings.navHome,
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    testTag = "nav_home"
                ),
                TopLevelTab(
                    route = FlixRoutes.MOVIES,
                    label = strings.navMovies,
                    selectedIcon = Icons.Filled.Movie,
                    unselectedIcon = Icons.Outlined.Movie,
                    testTag = "nav_movies"
                ),
                TopLevelTab(
                    route = FlixRoutes.TV_SHOWS,
                    label = strings.navTvShows,
                    selectedIcon = Icons.Filled.Tv,
                    unselectedIcon = Icons.Outlined.Tv,
                    testTag = "nav_tv_shows"
                ),
                TopLevelTab(
                    route = FlixRoutes.FAVORITES,
                    label = strings.navFavorites,
                    selectedIcon = Icons.Filled.Favorite,
                    unselectedIcon = Icons.Outlined.FavoriteBorder,
                    testTag = "nav_favorites"
                ),
                TopLevelTab(
                    route = FlixRoutes.SETTINGS,
                    label = strings.navSettings,
                    selectedIcon = Icons.Filled.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    testTag = "nav_settings",
                    isStatic = true // Calm & static: no refresh, pulse, or bounce on tap/re-tap
                )
            )
        }

        // Retain top-level tab ViewModels across tab switches for fast transitions & caching
        val homeViewModel: HomeViewModel = viewModel(
            factory = viewModelFactory { HomeViewModel(container.repository) }
        )
        val moviesCatalogViewModel: CatalogViewModel = viewModel(
            key = "catalog_movie",
            factory = viewModelFactory { CatalogViewModel(MediaType.MOVIE, container.repository) }
        )
        val tvCatalogViewModel: CatalogViewModel = viewModel(
            key = "catalog_tv",
            factory = viewModelFactory { CatalogViewModel(MediaType.TV, container.repository) }
        )
        val searchViewModel: SearchViewModel = viewModel(
            factory = viewModelFactory { SearchViewModel(container.repository) }
        )
        val watchlistViewModel: WatchlistViewModel = viewModel(
            factory = viewModelFactory { WatchlistViewModel(container.repository) }
        )

        // Observe ONLY the boolean genre-mode transition so typing in Search never recomposes FlixVisionApp
        val isGenreCategoryActiveFlow = remember(searchViewModel) {
            searchViewModel.uiState
                .map { it.selectedGenre != null && it.query.isBlank() }
                .distinctUntilChanged()
        }
        val isGenreCategoryActive by isGenreCategoryActiveFlow.collectAsStateWithLifecycle(initialValue = false)
        val isViewingFullGenre = currentRoute == FlixRoutes.SEARCH && isGenreCategoryActive

        // Bottom bar shown on the 5 tabs and main Search screen; hidden in full-screen genre grid
        val showChromeNav = !isViewingFullGenre && currentRoute in CHROME_NAV_ROUTES

        // Per-tab refresh/pulse/reset signals
        var homeRefreshSignal by rememberSaveable { mutableIntStateOf(0) }
        var moviesRefreshSignal by rememberSaveable { mutableIntStateOf(0) }
        var tvRefreshSignal by rememberSaveable { mutableIntStateOf(0) }
        var favoritesPulseSignal by rememberSaveable { mutableIntStateOf(0) }
        var searchResetSignal by rememberSaveable { mutableIntStateOf(0) }

        // Soft radial halo feedback tokens for non-static tabs (never triggered for Settings!)
        var homeHaloToken by remember { mutableIntStateOf(0) }
        var moviesHaloToken by remember { mutableIntStateOf(0) }
        var tvHaloToken by remember { mutableIntStateOf(0) }
        var favoritesHaloToken by remember { mutableIntStateOf(0) }

        val latestRoute by rememberUpdatedState(currentRoute)

        val navigateToTab: (String) -> Unit = remember(
            navController,
            homeViewModel,
            moviesCatalogViewModel,
            tvCatalogViewModel,
            searchViewModel
        ) {
            { route ->
                val activeRoute = latestRoute
                val leavingSearch = activeRoute == FlixRoutes.SEARCH
                if (leavingSearch) {
                    // Pop Search cleanly instead of saving it into a tab's saved backstack,
                    // and clear stale query/genre so returning to Search later starts fresh at top.
                    searchViewModel.resetForFreshEntry()
                    navController.popBackStack(FlixRoutes.SEARCH, inclusive = true)
                }

                val nowRoute = navController.currentBackStackEntry?.destination?.route
                val alreadyOnRoute = nowRoute == route

                when (route) {
                    FlixRoutes.HOME -> {
                        homeHaloToken++
                        if (alreadyOnRoute && !leavingSearch) {
                            // Re-tapping active Home tab triggers refresh + smooth scroll to top
                            homeViewModel.loadFeed(isRefresh = true, showCenteredRing = true)
                            homeRefreshSignal++
                        } else if (!alreadyOnRoute) {
                            // Switching to Home triggers black refresh overlay synchronously before navigating
                            homeViewModel.loadFeed(isRefresh = true, showCenteredRing = true)
                            navController.navigate(FlixRoutes.HOME) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    FlixRoutes.MOVIES -> {
                        moviesHaloToken++
                        if (alreadyOnRoute && !leavingSearch) {
                            // Re-tapping active Movies tab triggers refresh + smooth scroll to top
                            moviesCatalogViewModel.refreshWithIndicator()
                            moviesRefreshSignal++
                        } else if (!alreadyOnRoute) {
                            // Switching to Movies triggers black refresh overlay synchronously before navigating
                            moviesCatalogViewModel.refreshWithIndicator()
                            navController.navigate(FlixRoutes.MOVIES) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    FlixRoutes.TV_SHOWS -> {
                        tvHaloToken++
                        if (alreadyOnRoute && !leavingSearch) {
                            // Re-tapping active TV Shows tab triggers refresh + smooth scroll to top
                            tvCatalogViewModel.refreshWithIndicator()
                            tvRefreshSignal++
                        } else if (!alreadyOnRoute) {
                            // Switching to TV Shows triggers black refresh overlay synchronously before navigating
                            tvCatalogViewModel.refreshWithIndicator()
                            navController.navigate(FlixRoutes.TV_SHOWS) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    FlixRoutes.FAVORITES -> {
                        if (alreadyOnRoute && !leavingSearch) {
                            // Gentle, subtle, comfortable refresh pulse only on active re-tap
                            favoritesHaloToken++
                            favoritesPulseSignal++
                        } else if (!alreadyOnRoute) {
                            navController.navigate(FlixRoutes.FAVORITES) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    FlixRoutes.SETTINGS -> {
                        // Completely calm and static on tap & re-tap: no refresh, no pulse, no animation
                        if (!alreadyOnRoute) {
                            navController.navigate(FlixRoutes.SETTINGS) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                }
            }
        }

        val navigateToDetail: (MediaItem) -> Unit = remember(navController) {
            { item ->
                navController.navigate(FlixRoutes.detail(item.mediaType, item.id))
            }
        }

        val navigateToSearch: () -> Unit = remember(navController, searchViewModel) {
            {
                // Always enter/re-enter Search cleanly at the top with no stale leftover query or genre
                searchViewModel.resetForFreshEntry()
                searchResetSignal++
                navController.navigate(FlixRoutes.SEARCH) {
                    launchSingleTop = true
                }
            }
        }

        val haloTokens = remember(homeHaloToken, moviesHaloToken, tvHaloToken, favoritesHaloToken) {
            HaloTokens(
                home = homeHaloToken,
                movies = moviesHaloToken,
                tvShows = tvHaloToken,
                favorites = favoritesHaloToken
            )
        }

        val colors = MaterialTheme.colorScheme
        val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            val useNavigationRail = maxWidth >= 700.dp

            if (useNavigationRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showChromeNav) {
                        FlixNavigationRail(
                            tabs = tabs,
                            currentRoute = currentRoute,
                            onSelectTab = navigateToTab
                        )
                        VerticalDivider(
                            color = colors.outlineVariant,
                            thickness = 0.8.dp,
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        FlixNavHost(
                            navController = navController,
                            container = container,
                            preferences = preferences,
                            settingsViewModel = settingsViewModel,
                            homeViewModel = homeViewModel,
                            moviesCatalogViewModel = moviesCatalogViewModel,
                            tvCatalogViewModel = tvCatalogViewModel,
                            searchViewModel = searchViewModel,
                            watchlistViewModel = watchlistViewModel,
                            homeRefreshSignal = homeRefreshSignal,
                            moviesRefreshSignal = moviesRefreshSignal,
                            tvRefreshSignal = tvRefreshSignal,
                            favoritesPulseSignal = favoritesPulseSignal,
                            searchResetSignal = searchResetSignal,
                            bottomBarHeight = 0.dp,
                            bottomClearance = navBarInsetBottom,
                            onNavigateToDetail = navigateToDetail,
                            onNavigateToSearch = navigateToSearch,
                            onNavigateToTab = navigateToTab
                        )
                    }
                }
            } else {
                // Keep FlixNavHost permanently locked at full-screen bounds (never shrink/grow
                // when bottom bar hides for DetailScreen) so backdrop images NEVER shift on tap/Back!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                ) {
                    FlixNavHost(
                        navController = navController,
                        container = container,
                        preferences = preferences,
                        settingsViewModel = settingsViewModel,
                        homeViewModel = homeViewModel,
                        moviesCatalogViewModel = moviesCatalogViewModel,
                        tvCatalogViewModel = tvCatalogViewModel,
                        searchViewModel = searchViewModel,
                        watchlistViewModel = watchlistViewModel,
                        homeRefreshSignal = homeRefreshSignal,
                        moviesRefreshSignal = moviesRefreshSignal,
                        tvRefreshSignal = tvRefreshSignal,
                        favoritesPulseSignal = favoritesPulseSignal,
                        searchResetSignal = searchResetSignal,
                        bottomBarHeight = BOTTOM_BAR_HEIGHT,
                        bottomClearance = BOTTOM_BAR_HEIGHT + navBarInsetBottom,
                        onNavigateToDetail = navigateToDetail,
                        onNavigateToSearch = navigateToSearch,
                        onNavigateToTab = navigateToTab
                    )

                    if (showChromeNav) {
                        FlixBottomNavigationBar(
                            tabs = tabs,
                            currentRoute = currentRoute,
                            haloTokens = haloTokens,
                            onSelectTab = navigateToTab,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }
}

private val BOTTOM_BAR_HEIGHT = 64.dp

private val CHROME_NAV_ROUTES = setOf(
    FlixRoutes.HOME,
    FlixRoutes.MOVIES,
    FlixRoutes.TV_SHOWS,
    FlixRoutes.FAVORITES,
    FlixRoutes.SETTINGS,
    FlixRoutes.SEARCH
)

@Composable
private fun FlixNavHost(
    navController: NavHostController,
    container: FlixAppContainer,
    preferences: UserPreferences,
    settingsViewModel: AppSettingsViewModel,
    homeViewModel: HomeViewModel,
    moviesCatalogViewModel: CatalogViewModel,
    tvCatalogViewModel: CatalogViewModel,
    searchViewModel: SearchViewModel,
    watchlistViewModel: WatchlistViewModel,
    homeRefreshSignal: Int,
    moviesRefreshSignal: Int,
    tvRefreshSignal: Int,
    favoritesPulseSignal: Int,
    searchResetSignal: Int,
    bottomBarHeight: Dp,
    bottomClearance: Dp,
    onNavigateToDetail: (MediaItem) -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToTab: (String) -> Unit
) {
    val popBack: () -> Unit = remember(navController) { { navController.popBackStack() } }
    val openSettingsTab: () -> Unit = remember(onNavigateToTab) { { onNavigateToTab(FlixRoutes.SETTINGS) } }
    val openHomeTab: () -> Unit = remember(onNavigateToTab) { { onNavigateToTab(FlixRoutes.HOME) } }
    val navigateToCast: (Int) -> Unit = remember(navController) {
        { personId -> navController.navigate(FlixRoutes.person(personId)) }
    }
    val navigateToPlayer: (PlayerLaunchArgs) -> Unit = remember(navController) {
        { launchArgs -> navController.navigate(FlixRoutes.player(launchArgs)) }
    }
    val exitSearchBack: () -> Unit = remember(navController, searchViewModel) {
        {
            searchViewModel.resetForFreshEntry()
            navController.popBackStack()
        }
    }
    val latestDefaultServerId by rememberUpdatedState(preferences.defaultServerId)
    val onHomeWatchNow: (MediaItem) -> Unit = remember(navController) {
        { item ->
            val hasResume = item.lastPositionMs > 10_000L &&
                (item.durationMs <= 0L || item.lastPositionMs < item.durationMs - 15_000L)
            val resumeSeconds = if (hasResume) item.lastPositionMs / 1000L else 0L
            val isTv = item.mediaType == MediaType.TV
            navController.navigate(
                FlixRoutes.player(
                    PlayerLaunchArgs(
                        mediaId = item.id,
                        mediaType = item.mediaType,
                        title = item.title,
                        originalTitle = item.originalTitle,
                        posterUrl = item.posterUrl,
                        backdropUrl = item.backdropUrl,
                        releaseYear = item.releaseYear,
                        rating = item.rating,
                        seasonNumber = if (isTv) (item.lastSeasonNumber ?: 1).coerceAtLeast(1) else null,
                        episodeNumber = if (isTv) (item.lastEpisodeNumber ?: 1).coerceAtLeast(1) else null,
                        startAtSeconds = resumeSeconds,
                        initialServerId = latestDefaultServerId
                    )
                )
            )
        }
    }

    NavHost(
        navController = navController,
        startDestination = FlixRoutes.HOME,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(90)) },
        exitTransition = { fadeOut(animationSpec = tween(75)) },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { fadeOut(animationSpec = tween(90)) }
    ) {
        composable(FlixRoutes.HOME) {
            HomeScreen(
                viewModel = homeViewModel,
                preferences = preferences,
                refreshSignal = homeRefreshSignal,
                bottomClearance = bottomClearance,
                onMediaClick = onNavigateToDetail,
                onWatchNowClick = onHomeWatchNow,
                onSearchClick = onNavigateToSearch,
                onProfileClick = openSettingsTab
            )
        }

        composable(FlixRoutes.MOVIES) {
            CatalogScreen(
                mediaType = MediaType.MOVIE,
                viewModel = moviesCatalogViewModel,
                refreshSignal = moviesRefreshSignal,
                bottomClearance = bottomClearance,
                onMediaClick = onNavigateToDetail,
                onSearchClick = onNavigateToSearch
            )
        }

        composable(FlixRoutes.TV_SHOWS) {
            CatalogScreen(
                mediaType = MediaType.TV,
                viewModel = tvCatalogViewModel,
                refreshSignal = tvRefreshSignal,
                bottomClearance = bottomClearance,
                onMediaClick = onNavigateToDetail,
                onSearchClick = onNavigateToSearch
            )
        }

        composable(FlixRoutes.FAVORITES) {
            WatchlistScreen(
                viewModel = watchlistViewModel,
                gentlePulseSignal = favoritesPulseSignal,
                bottomClearance = bottomClearance,
                onMediaClick = onNavigateToDetail,
                onSearchClick = onNavigateToSearch,
                onExploreClick = openHomeTab
            )
        }

        composable(FlixRoutes.SETTINGS) {
            SettingsScreen(
                preferences = preferences,
                viewModel = settingsViewModel,
                bottomBarHeight = bottomBarHeight,
                onSearchClick = onNavigateToSearch
            )
        }

        composable(FlixRoutes.SEARCH) {
            SearchScreen(
                viewModel = searchViewModel,
                language = preferences.language,
                resetSignal = searchResetSignal,
                bottomClearance = bottomClearance,
                onMediaClick = onNavigateToDetail,
                onNavigateBack = exitSearchBack
            )
        }

        composable(
            route = FlixRoutes.DETAIL,
            arguments = listOf(
                navArgument("mediaType") { type = NavType.StringType },
                navArgument("mediaId") { type = NavType.IntType }
            ),
            enterTransition = { EnterTransition.None },
            exitTransition = { fadeOut(animationSpec = tween(75)) },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { fadeOut(animationSpec = tween(90)) }
        ) { entry ->
            val mediaType = MediaType.fromApi(entry.arguments?.getString("mediaType"))
            val mediaId = entry.arguments?.getInt("mediaId") ?: 0
            val detailViewModel: DetailViewModel = viewModel(
                viewModelStoreOwner = entry,
                key = "detail_${mediaType.apiValue}_$mediaId",
                factory = viewModelFactory {
                    DetailViewModel(mediaId, mediaType, container.repository)
                }
            )
            DetailScreen(
                viewModel = detailViewModel,
                language = preferences.language,
                onNavigateBack = popBack,
                onMediaClick = onNavigateToDetail,
                onCastClick = navigateToCast,
                onPlayMedia = navigateToPlayer
            )
        }

        composable(
            route = FlixRoutes.PERSON,
            arguments = listOf(
                navArgument("personId") { type = NavType.IntType }
            )
        ) { entry ->
            val personId = entry.arguments?.getInt("personId") ?: 0
            val personViewModel: PersonViewModel = viewModel(
                viewModelStoreOwner = entry,
                key = "person_$personId",
                factory = viewModelFactory {
                    PersonViewModel(personId, container.repository)
                }
            )
            PersonScreen(
                viewModel = personViewModel,
                onNavigateBack = popBack,
                onMediaClick = onNavigateToDetail
            )
        }

        composable(
            route = FlixRoutes.PLAYER,
            arguments = listOf(
                navArgument("mediaType") { type = NavType.StringType },
                navArgument("mediaId") { type = NavType.IntType },
                navArgument("title") { type = NavType.StringType; defaultValue = "" },
                navArgument("origTitle") { type = NavType.StringType; defaultValue = "" },
                navArgument("poster") { type = NavType.StringType; defaultValue = "" },
                navArgument("backdrop") { type = NavType.StringType; defaultValue = "" },
                navArgument("year") { type = NavType.StringType; defaultValue = "" },
                navArgument("rating") { type = NavType.FloatType; defaultValue = 0f },
                navArgument("season") { type = NavType.IntType; defaultValue = 0 },
                navArgument("episode") { type = NavType.IntType; defaultValue = 0 },
                navArgument("epTitle") { type = NavType.StringType; defaultValue = "" },
                navArgument("startAt") { type = NavType.LongType; defaultValue = 0L },
                navArgument("serverId") {
                    type = NavType.StringType
                    defaultValue = DefaultStreamServers.servers.first().id
                }
            )
        ) { entry ->
            val args = remember(entry.id) {
                val b = entry.arguments
                val mediaType = MediaType.fromApi(b?.getString("mediaType"))
                val mediaId = b?.getInt("mediaId") ?: 0
                val rawSeason = b?.getInt("season") ?: 0
                val rawEpisode = b?.getInt("episode") ?: 0
                val season = if (mediaType == MediaType.TV) rawSeason.coerceAtLeast(1) else null
                val episode = if (mediaType == MediaType.TV) rawEpisode.coerceAtLeast(1) else null
                val startAt = (b?.getLong("startAt") ?: 0L).coerceAtLeast(0L)
                PlayerLaunchArgs(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    title = Uri.decode(b?.getString("title").orEmpty()).ifBlank { "Flix Vision" },
                    originalTitle = Uri.decode(b?.getString("origTitle").orEmpty()),
                    posterUrl = Uri.decode(b?.getString("poster").orEmpty()).ifBlank { null },
                    backdropUrl = Uri.decode(b?.getString("backdrop").orEmpty()).ifBlank { null },
                    releaseYear = Uri.decode(b?.getString("year").orEmpty()),
                    rating = (b?.getFloat("rating") ?: 0f).toDouble(),
                    seasonNumber = season,
                    episodeNumber = episode,
                    episodeTitle = Uri.decode(b?.getString("epTitle").orEmpty()).ifBlank { null },
                    startAtSeconds = startAt,
                    initialServerId = Uri.decode(b?.getString("serverId").orEmpty())
                        .ifBlank { latestDefaultServerId }
                )
            }
            val playerViewModel: PlayerViewModel = viewModel(
                viewModelStoreOwner = entry,
                key = "player_${args.mediaType.apiValue}_${args.tmdbId}_${args.routeSeason}_${args.routeEpisode}",
                factory = viewModelFactory { PlayerViewModel(args, container.repository) }
            )
            val onPlayNextEpisode = remember(navController, entry.id, args) {
                { nextEp: com.example.model.EpisodeItem, activeServer: com.example.model.StreamServer ->
                    val nextArgs = args.copy(
                        seasonNumber = nextEp.seasonNumber,
                        episodeNumber = nextEp.episodeNumber,
                        episodeTitle = nextEp.name,
                        startAtSeconds = 0L,
                        initialServerId = activeServer.id
                    )
                    navController.navigate(FlixRoutes.player(nextArgs)) {
                        popUpTo(entry.destination.route ?: FlixRoutes.PLAYER) { inclusive = true }
                    }
                }
            }
            PlayerScreen(
                args = args,
                viewModel = playerViewModel,
                autoPlayNextEpisode = preferences.autoPlayNextEpisode,
                onNavigateBack = popBack,
                onPlayNextEpisode = onPlayNextEpisode
            )
        }
    }
}

/**
 * Custom crisp bottom navigation bar matching the reference screenshots:
 * - Subtle expanding radial touch halo on Home / Movies / TV Shows / Favorites taps/re-taps
 * - Completely calm, zero-ripple, zero-pulse static interaction on Settings
 * - Dynamic MaterialTheme.colorScheme.surfaceContainer (pure #000000 on Nero Amoled/Oled)
 */
@Composable
private fun FlixBottomNavigationBar(
    tabs: List<TopLevelTab>,
    currentRoute: String?,
    haloTokens: HaloTokens,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer)
    ) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.48f), thickness = 0.6.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(BOTTOM_BAR_HEIGHT),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route ||
                    (currentRoute == FlixRoutes.SEARCH && tab.route == FlixRoutes.HOME)
                val haloToken = if (tab.isStatic) 0 else haloTokens.tokenFor(tab.route)
                val haloAlpha = remember(tab.route) { Animatable(0f) }

                LaunchedEffect(haloToken) {
                    if (haloToken > 0 && !tab.isStatic) {
                        val peak = if (tab.route == FlixRoutes.FAVORITES) 0.24f else 0.16f
                        haloAlpha.snapTo(peak)
                        haloAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                        )
                    }
                }

                val tint = if (selected) colors.onSurface else colors.outline
                val interactionSource = remember(tab.route) { MutableInteractionSource() }
                val onTabClick = remember(tab.route, onSelectTab) { { onSelectTab(tab.route) } }
                val haloColor = colors.onSurface

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .drawWithCache {
                            val radius = maxOf(size.width, size.height) * 0.68f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val cachedBrush = Brush.radialGradient(
                                colors = listOf(
                                    haloColor,
                                    haloColor.copy(alpha = 0.45f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            )
                            onDrawBehind {
                                val alpha = haloAlpha.value
                                if (alpha > 0.005f) {
                                    drawCircle(
                                        brush = cachedBrush,
                                        radius = radius,
                                        center = center,
                                        alpha = alpha
                                    )
                                }
                            }
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onTabClick
                        )
                        .testTag(tab.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(23.dp)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlixNavigationRail(
    tabs: List<TopLevelTab>,
    currentRoute: String?,
    onSelectTab: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    NavigationRail(
        containerColor = colors.surfaceContainer,
        contentColor = colors.onSurface,
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(14.dp))
        tabs.forEach { tab ->
            val selected = currentRoute == tab.route ||
                (currentRoute == FlixRoutes.SEARCH && tab.route == FlixRoutes.HOME)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(23.dp)
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.onSurface,
                    selectedTextColor = colors.onSurface,
                    unselectedIconColor = colors.outline,
                    unselectedTextColor = colors.outline,
                    indicatorColor = if (tab.isStatic) Color.Transparent else Color.White.copy(alpha = 0.08f)
                ),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
