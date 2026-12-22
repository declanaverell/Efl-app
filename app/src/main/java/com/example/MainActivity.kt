package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import com.example.data.model.UiState
import com.example.data.repository.ChampRepository
import com.example.data.repository.LocalClubStore
import com.example.data.repository.PlayerImageRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.MatchScreen
import com.example.ui.screens.PacksScreen
import com.example.ui.screens.RankingsScreen
import com.example.ui.screens.SquadScreen
import com.example.ui.screens.performSignOut
import com.example.ui.theme.ChampXITheme
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumNight
import com.example.ui.theme.StadiumVoid
import com.example.ui.viewmodel.ChampViewModel
import androidx.lifecycle.lifecycleScope
import com.example.data.repository.ChampionshipRosterSync
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Club", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    PACKS("Packs", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_packs"),
    SQUAD("Squad", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_squad"),
    MATCH("Match", Icons.Rounded.SportsSoccer, Icons.Outlined.SportsSoccer, "nav_match"),
    MARKET("Market", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_market"),
    RANKS("Ranks", Icons.Rounded.Leaderboard, Icons.Outlined.Leaderboard, "nav_ranks")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ChampXITheme {
                ChampXIAppRoot()
            }
        }
        val appContext = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            PlayerImageRepository.init(appContext)
            Coil.setImageLoader(PlayerImageRepository.imageLoader(appContext))
            ChampionshipRosterSync.loadCached(appContext)
            ChampionshipRosterSync.syncAllClubs(appContext)
        }
    }
}

@Composable
private fun ChampXIAppRoot() {
    val context = LocalContext.current
    val firebaseAvailable = remember(context) {
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }
    var currentUser by remember {
        mutableStateOf(if (firebaseAvailable) Firebase.auth.currentUser else null)
    }
    var isGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(firebaseAvailable) {
        if (!firebaseAvailable) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) isGuestMode = false
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedShell(
                    currentUserId = user.uid,
                    displayName = user.displayName,
                    isGuestMode = false,
                    onExitGuest = {}
                )
            }
        }
        isGuestMode -> {
            key("guest_offline") {
                AuthenticatedShell(
                    currentUserId = "guest",
                    displayName = "Gaffer",
                    isGuestMode = true,
                    onExitGuest = { isGuestMode = false }
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = if (firebaseAvailable) Firebase.auth.currentUser else null
                },
                onPlayAsGuest = { isGuestMode = true }
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    displayName: String?,
    isGuestMode: Boolean,
    onExitGuest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vmKey = if (isGuestMode) "guest_offline" else currentUserId
    val viewModel: ChampViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                if (isGuestMode) {
                    ChampViewModel(
                        repository = null,
                        localStore = LocalClubStore(app),
                        currentUserId = "guest",
                        initialDisplayName = displayName,
                        isGuestMode = true
                    )
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    ChampViewModel(
                        repository = ChampRepository(db = db, auth = Firebase.auth),
                        localStore = null,
                        currentUserId = currentUserId,
                        initialDisplayName = displayName,
                        isGuestMode = false
                    )
                }
            }
        }
    )

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val cardsUi by viewModel.cardsState.collectAsStateWithLifecycle()
    val matchesUi by viewModel.matchesState.collectAsStateWithLifecycle()
    val activeListingsUi by viewModel.activeListingsState.collectAsStateWithLifecycle()
    val myListingsUi by viewModel.myListingsState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val packReveal by viewModel.packReveal.collectAsStateWithLifecycle()
    val matchState by viewModel.matchState.collectAsStateWithLifecycle()

    val profile = (profileUi as? UiState.Success)?.data
    val cards = (cardsUi as? UiState.Success)?.data.orEmpty()
    val matches = (matchesUi as? UiState.Success)?.data.orEmpty()
    val activeListings = (activeListingsUi as? UiState.Success)?.data.orEmpty()
    val myListings = (myListingsUi as? UiState.Success)?.data.orEmpty()
    val teamOvr = viewModel.teamOverall()

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        containerColor = StadiumVoid,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = StadiumNight,
                contentColor = ChalkWhite
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StadiumVoid,
                            selectedTextColor = FloodlightGold,
                            indicatorColor = FloodlightGold,
                            unselectedIconColor = SlateMuted,
                            unselectedTextColor = SlateMuted
                        ),
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            if (profileUi is UiState.Loading && profile == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = FloodlightGold)
                }
            } else {
                when (currentTab) {
                    AppTab.HOME -> HomeScreen(
                        profile = profile,
                        cards = cards,
                        matches = matches,
                        teamOverall = teamOvr,
                        onNavigatePacks = { currentTab = AppTab.PACKS },
                        onNavigateSquad = { currentTab = AppTab.SQUAD },
                        onNavigateMatch = { currentTab = AppTab.MATCH },
                        onNavigateMarket = { currentTab = AppTab.MARKET },
                        onNavigateRankings = { currentTab = AppTab.RANKS },
                        onSignOut = {
                            if (isGuestMode) onExitGuest() else performSignOut(credentialManager, scope)
                        }
                    )
                    AppTab.PACKS -> PacksScreen(
                        profile = profile,
                        isBusy = isBusy,
                        packReveal = packReveal,
                        onOpenPack = viewModel::openPack,
                        onRevealNext = viewModel::revealNextCard,
                        onRevealAll = viewModel::revealAllCards,
                        onDismissReveal = viewModel::dismissPackReveal
                    )
                    AppTab.SQUAD -> SquadScreen(
                        profile = profile,
                        cards = cards,
                        teamOverall = teamOvr,
                        onSetFormation = viewModel::setFormation,
                        onAutoPick = viewModel::autoPickBestXi,
                        onToggleDeck = viewModel::toggleCardInDeck,
                        onToggleXi = viewModel::toggleCardInXi,
                        onSwapXi = viewModel::swapXiCards,
                        onQuickSell = viewModel::quickSell,
                        onListOnMarket = viewModel::listCard,
                        onPlayMatch = { currentTab = AppTab.MATCH }
                    )
                    AppTab.MATCH -> MatchScreen(
                        profile = profile,
                        teamOverall = teamOvr,
                        matchState = matchState,
                        onSelectOpponent = viewModel::startMatchPreview,
                        onKickoff = viewModel::kickoffMatch,
                        onToggleSpeed = viewModel::toggleMatchSpeed,
                        onSetMentality = viewModel::setMentality,
                        onChooseHighlight = viewModel::chooseHighlightOption,
                        onInstantSim = viewModel::instantSimMatch,
                        onExitMatch = viewModel::exitMatch
                    )
                    AppTab.MARKET -> MarketScreen(
                        profile = profile,
                        currentUserId = currentUserId,
                        ownedCards = cards,
                        activeListings = activeListings,
                        myListings = myListings,
                        isBusy = isBusy,
                        onBuyFeatured = viewModel::buyFeaturedOffer,
                        onBuyListing = viewModel::buyListing,
                        onCancelListing = viewModel::cancelListing,
                        onClaimListing = viewModel::claimListing,
                        onListCard = viewModel::listCard,
                        onQuickSell = viewModel::quickSell
                    )
                    AppTab.RANKS -> RankingsScreen(profile = profile)
                }
            }
        }
    }
}
