package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.signOut
import com.example.data.PingPongRepository
import com.example.ui.components.PlayerAvatar
import com.example.ui.screens.CreateProfileScreen
import com.example.ui.screens.HistoryAndH2HScreen
import com.example.ui.screens.LeagueDetailScreen
import com.example.ui.screens.LeaguesScreen
import com.example.ui.screens.PlayerDetailScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.ScoreboardScreen
import com.example.ui.theme.LocalPingPongColors
import com.example.ui.viewmodel.PingPongUiState
import com.example.ui.viewmodel.PingPongViewModel
import com.google.firebase.firestore.FirebaseFirestore

object AppRoutes {
    const val ROUTE_SCOREBOARD = "scoreboard"
    const val ROUTE_RANKING = "ranking"
    const val ROUTE_LEAGUES = "leagues"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_PLAYERS = "players"
    const val ROUTE_LEAGUE_DETAIL = "league/{leagueId}"
    const val ROUTE_PLAYER_DETAIL = "player/{playerId}"

    fun leagueDetail(id: String) = "league/$id"
    fun playerDetail(id: String) = "player/$id"
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(
        route = AppRoutes.ROUTE_SCOREBOARD,
        label = "Marcador",
        selectedIcon = Icons.Filled.SportsTennis,
        unselectedIcon = Icons.Outlined.SportsTennis,
        testTag = "nav_scoreboard"
    ),
    TopLevelTab(
        route = AppRoutes.ROUTE_RANKING,
        label = "Ranking",
        selectedIcon = Icons.Filled.Leaderboard,
        unselectedIcon = Icons.Outlined.Leaderboard,
        testTag = "nav_ranking"
    ),
    TopLevelTab(
        route = AppRoutes.ROUTE_LEAGUES,
        label = "Ligas",
        selectedIcon = Icons.Filled.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents,
        testTag = "nav_leagues"
    ),
    TopLevelTab(
        route = AppRoutes.ROUTE_HISTORY,
        label = "Historial",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PingPongApp(
    currentUserId: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: PingPongViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PingPongViewModel(PingPongRepository(db), currentUserId)
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val liveMatch by viewModel.liveMatch.collectAsStateWithLifecycle()
    val isCreatingProfile by viewModel.isCreatingProfile.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val state = uiState) {
        is PingPongUiState.Loading -> {
            Scaffold(containerColor = MaterialTheme.colorScheme.background) { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Sincronizando club en vivo...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        is PingPongUiState.Error -> {
            Scaffold(containerColor = MaterialTheme.colorScheme.background) { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No pudimos conectar con el club",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                        }) {
                            Text("Cerrar sesión")
                        }
                    }
                }
            }
        }

        is PingPongUiState.Ready -> {
            val myProfile = state.myProfile
            if (myProfile == null) {
                CreateProfileScreen(
                    isSaving = isCreatingProfile,
                    snackbarHostState = snackbarHostState,
                    onCreateProfile = viewModel::createOwnProfile,
                    onSignOut = {
                        signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                    }
                )
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val isTopLevel = topLevelTabs.any { it.route == currentRoute }

                fun navigateTopTab(route: String) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            if (isTopLevel) {
                                TopAppBar(
                                    title = {
                                        Column {
                                            Text(
                                                text = "PingPong Liga",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(LocalPingPongColors.current.winPositive)
                                                )
                                                Text(
                                                    text = "En vivo • ${state.players.size} jugadores",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    },
                                    actions = {
                                        Surface(
                                            onClick = { navController.navigate(AppRoutes.playerDetail(myProfile.id)) },
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(20.dp)
                                                )
                                                .testTag("my_profile_topbar_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                PlayerAvatar(
                                                    name = myProfile.name,
                                                    colorIndex = myProfile.colorIndex.toInt(),
                                                    size = 26.dp
                                                )
                                                Text(
                                                    text = "Mi perfil",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { navController.navigate(AppRoutes.ROUTE_PLAYERS) },
                                            modifier = Modifier.testTag("topbar_participants_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Groups,
                                                contentDescription = "Jugadores del club"
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                                            },
                                            modifier = Modifier.testTag("sign_out_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                                contentDescription = "Cerrar sesión"
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        titleContentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        },
                        bottomBar = {
                            if (isTopLevel && !useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    topLevelTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTopTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isTopLevel && useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    Spacer(Modifier.height(12.dp))
                                    topLevelTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateTopTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                NavHost(
                                    navController = navController,
                                    startDestination = AppRoutes.ROUTE_SCOREBOARD
                                ) {
                                    composable(AppRoutes.ROUTE_SCOREBOARD) {
                                        ScoreboardScreen(
                                            players = state.players,
                                            leagues = state.leagues,
                                            liveMatch = liveMatch,
                                            onSelectPlayers = viewModel::selectLivePlayers,
                                            onUpdateConfig = viewModel::updateLiveMatchConfig,
                                            onIncrementPoint = viewModel::incrementPoint,
                                            onUndoPoint = viewModel::undoLastPoint,
                                            onSwapSides = viewModel::swapSides,
                                            onToggleServer = viewModel::toggleInitialServer,
                                            onResetMatch = viewModel::resetLiveMatch,
                                            onSaveLiveMatch = { viewModel.saveLiveMatch() },
                                            onQuickRecordMatch = { p1, p2, sets, league, bestOf, pts ->
                                                viewModel.quickRecordMatch(p1, p2, sets, league, bestOf, pts)
                                            },
                                            onOpenParticipants = {
                                                navController.navigate(AppRoutes.ROUTE_PLAYERS)
                                            }
                                        )
                                    }

                                    composable(AppRoutes.ROUTE_RANKING) {
                                        RankingScreen(
                                            playerStats = state.playerStats,
                                            onPlayerClick = { playerId ->
                                                navController.navigate(AppRoutes.playerDetail(playerId))
                                            },
                                            onOpenParticipants = {
                                                navController.navigate(AppRoutes.ROUTE_PLAYERS)
                                            }
                                        )
                                    }

                                    composable(AppRoutes.ROUTE_LEAGUES) {
                                        LeaguesScreen(
                                            currentUserId = state.currentUserId,
                                            leagues = state.leagues,
                                            players = state.players,
                                            matches = state.matches,
                                            onCreateLeague = { name, format, bestOf, pts, ids ->
                                                viewModel.createLeague(name, format, bestOf, pts, ids) { newId ->
                                                    navController.navigate(AppRoutes.leagueDetail(newId))
                                                }
                                            },
                                            onJoinLeague = viewModel::joinLeague,
                                            onOpenLeague = { leagueId ->
                                                navController.navigate(AppRoutes.leagueDetail(leagueId))
                                            },
                                            onOpenParticipants = {
                                                navController.navigate(AppRoutes.ROUTE_PLAYERS)
                                            }
                                        )
                                    }

                                    composable(AppRoutes.ROUTE_HISTORY) {
                                        HistoryAndH2HScreen(
                                            currentUserId = state.currentUserId,
                                            matches = state.matches,
                                            players = state.players,
                                            onDeleteMatch = viewModel::deleteMatch,
                                            onGoToScorer = { navigateTopTab(AppRoutes.ROUTE_SCOREBOARD) }
                                        )
                                    }

                                    composable(AppRoutes.ROUTE_PLAYERS) {
                                        PlayersScreen(
                                            currentUserId = state.currentUserId,
                                            players = state.players,
                                            playerStats = state.playerStats,
                                            onBack = { navController.popBackStack() },
                                            onAddGuestPlayer = { name, nick, style, color ->
                                                viewModel.addGuestPlayer(name, nick, style, color)
                                            },
                                            onBulkAddGuests = { raw ->
                                                viewModel.addGuestPlayersBulk(raw)
                                            },
                                            onUpdatePlayer = { id, name, nick, style, color ->
                                                viewModel.updatePlayer(id, name, nick, style, color)
                                            },
                                            onToggleActive = viewModel::togglePlayerActive,
                                            onDeletePlayer = { id -> viewModel.deletePlayer(id) },
                                            onPlayerClick = { playerId ->
                                                navController.navigate(AppRoutes.playerDetail(playerId))
                                            }
                                        )
                                    }

                                    composable(
                                        route = AppRoutes.ROUTE_LEAGUE_DETAIL,
                                        arguments = listOf(navArgument("leagueId") { type = NavType.StringType })
                                    ) { entry ->
                                        val leagueId = entry.arguments?.getString("leagueId").orEmpty()
                                        val league = state.leagues.firstOrNull { it.id == leagueId }
                                        if (league == null) {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        } else {
                                            LeagueDetailScreen(
                                                currentUserId = state.currentUserId,
                                                league = league,
                                                players = state.players,
                                                matches = state.matches,
                                                onBack = { navController.popBackStack() },
                                                onJoinLeague = viewModel::joinLeague,
                                                onPlayFixtureLive = { p1, p2, lg ->
                                                    viewModel.setupLiveMatch(
                                                        player1 = p1,
                                                        player2 = p2,
                                                        bestOfSets = lg.bestOfSets.toInt(),
                                                        pointsPerSet = lg.pointsPerSet.toInt(),
                                                        leagueId = lg.id,
                                                        leagueName = lg.name
                                                    )
                                                    navigateTopTab(AppRoutes.ROUTE_SCOREBOARD)
                                                },
                                                onQuickRecordFixture = { p1, p2, sets, lg ->
                                                    viewModel.quickRecordMatch(
                                                        player1 = p1,
                                                        player2 = p2,
                                                        sets = sets,
                                                        league = lg,
                                                        bestOfSets = lg.bestOfSets.toInt(),
                                                        pointsPerSet = lg.pointsPerSet.toInt()
                                                    )
                                                },
                                                onCompleteLeague = viewModel::completeLeague,
                                                onDeleteLeague = { id ->
                                                    viewModel.deleteLeague(id) { navController.popBackStack() }
                                                },
                                                onDeleteMatch = viewModel::deleteMatch,
                                                onPlayerClick = { pid ->
                                                    navController.navigate(AppRoutes.playerDetail(pid))
                                                }
                                            )
                                        }
                                    }

                                    composable(
                                        route = AppRoutes.ROUTE_PLAYER_DETAIL,
                                        arguments = listOf(navArgument("playerId") { type = NavType.StringType })
                                    ) { entry ->
                                        val playerId = entry.arguments?.getString("playerId").orEmpty()
                                        val stats = state.playerStats.firstOrNull { it.player.id == playerId }
                                        if (stats == null) {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        } else {
                                            PlayerDetailScreen(
                                                currentUserId = state.currentUserId,
                                                stats = stats,
                                                allMatches = state.matches,
                                                onUpdateProfile = { id, name, nick, style, color ->
                                                    viewModel.updatePlayer(id, name, nick, style, color)
                                                },
                                                onBack = { navController.popBackStack() }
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
    }
}
