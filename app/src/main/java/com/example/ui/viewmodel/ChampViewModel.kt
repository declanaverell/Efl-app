package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.engine.MatchEngine
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.FeaturedMarketOffer
import com.example.data.model.LiveMatchState
import com.example.data.model.MarketListing
import com.example.data.model.MatchCommentaryEvent
import com.example.data.model.MatchEventType
import com.example.data.model.MatchHighlightOption
import com.example.data.model.MatchPhase
import com.example.data.model.MatchRecord
import com.example.data.model.Mentality
import com.example.data.model.OpponentClub
import com.example.data.model.OwnedCard
import com.example.data.model.TacticalFormation
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ChampRepository
import com.example.data.repository.LocalClubStore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PackRevealState(
    val packTitle: String,
    val isMythic: Boolean,
    val isOneOfOnePack: Boolean = false,
    val isRipping: Boolean = true,
    val cards: List<ChampionshipPlayer> = emptyList(),
    val revealedCount: Int = 0
)

/**
 * Supports both authenticated Cloud Sync mode (Firestore via [repository])
 * and instant Guest / Offline mode (SharedPreferences via [localStore]) with zero
 * Firestore reads or writes when [repository] is null.
 */
class ChampViewModel(
    private val repository: ChampRepository?,
    private val localStore: LocalClubStore?,
    val currentUserId: String,
    initialDisplayName: String?,
    val isGuestMode: Boolean = false
) : ViewModel() {

    private val localSnapshot = MutableStateFlow(localStore?.loadOrSeed())

    val profileState: StateFlow<UiState<UserProfile?>> = if (repository != null) {
        repository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error -> handleStreamError("profile", error) { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        localSnapshot
            .map<LocalClubStore.LocalSnapshot?, UiState<UserProfile?>> { UiState.Success(it?.profile) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localSnapshot.value?.profile))
    }

    val cardsState: StateFlow<UiState<List<OwnedCard>>> = if (repository != null) {
        repository.observeCards(currentUserId)
            .map<List<OwnedCard>, UiState<List<OwnedCard>>> { UiState.Success(it) }
            .catch { error -> handleStreamError("cards", error) { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        localSnapshot
            .map<LocalClubStore.LocalSnapshot?, UiState<List<OwnedCard>>> { UiState.Success(it?.cards.orEmpty()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localSnapshot.value?.cards.orEmpty()))
    }

    val matchesState: StateFlow<UiState<List<MatchRecord>>> = if (repository != null) {
        repository.observeMatches(currentUserId)
            .map<List<MatchRecord>, UiState<List<MatchRecord>>> { UiState.Success(it) }
            .catch { error -> handleStreamError("matches", error) { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        localSnapshot
            .map<LocalClubStore.LocalSnapshot?, UiState<List<MatchRecord>>> { UiState.Success(it?.matches.orEmpty()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(localSnapshot.value?.matches.orEmpty()))
    }

    val activeListingsState: StateFlow<UiState<List<MarketListing>>> = if (repository != null) {
        repository.observeActiveListings(currentUserId)
            .map<List<MarketListing>, UiState<List<MarketListing>>> { UiState.Success(it) }
            .catch { error -> handleStreamError("active_listings", error) { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        flowOf<UiState<List<MarketListing>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
    }

    val myListingsState: StateFlow<UiState<List<MarketListing>>> = if (repository != null) {
        repository.observeMyListings(currentUserId)
            .map<List<MarketListing>, UiState<List<MarketListing>>> { UiState.Success(it) }
            .catch { error -> handleStreamError("my_listings", error) { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    } else {
        flowOf<UiState<List<MarketListing>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))
    }

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _packReveal = MutableStateFlow<PackRevealState?>(null)
    val packReveal: StateFlow<PackRevealState?> = _packReveal.asStateFlow()

    private val _matchState = MutableStateFlow<LiveMatchState?>(null)
    val matchState: StateFlow<LiveMatchState?> = _matchState.asStateFlow()

    private var matchLoopJob: Job? = null

    init {
        if (repository != null) {
            viewModelScope.launch {
                repository.ensureClubInitialized(initialDisplayName)
                    .onFailure { _statusMessage.value = "Could not initialize club: ${it.localizedMessage}" }
            }
        }
    }

    private fun updateLocal(transform: (LocalClubStore.LocalSnapshot) -> LocalClubStore.LocalSnapshot) {
        val current = localSnapshot.value ?: return
        val updated = transform(current)
        localSnapshot.value = updated
        localStore?.save(updated)
    }

    private suspend fun <T> handleStreamError(
        tag: String,
        error: Throwable,
        emitError: suspend (UiState<T>) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $tag", rootError)
        emitError(UiState.Error(rootError.localizedMessage ?: "Failed to load $tag"))
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? UiState.Success)?.data ?: localSnapshot.value?.profile

    private fun currentCards(): List<OwnedCard> =
        (cardsState.value as? UiState.Success)?.data.orEmpty()

    fun resolveHomeXi(): List<ChampionshipPlayer> {
        val profile = currentProfile() ?: return ChampionshipCatalog.starterDeckPlayerIds.take(11)
            .mapNotNull { ChampionshipCatalog.byId[it] }
        val cardMap = currentCards().associateBy { it.id }
        val fromIds = profile.startingXiIds.mapNotNull { cardMap[it]?.playerId }
            .mapNotNull { ChampionshipCatalog.byId[it] }
        if (fromIds.size == 11) return fromIds
        val pool = currentCards().filter { !it.listed }
            .sortedByDescending { it.overall }
            .mapNotNull { ChampionshipCatalog.byId[it.playerId] }
        return (fromIds + pool).distinctBy { it.id }.take(11).ifEmpty {
            ChampionshipCatalog.starterDeckPlayerIds.take(11).mapNotNull { ChampionshipCatalog.byId[it] }
        }
    }

    fun teamOverall(): Int {
        val xi = resolveHomeXi()
        if (xi.isEmpty()) return 0
        return xi.map { it.overall }.average().toInt()
    }

    // --- Pack Opening ---
    fun openPack(packId: String) {
        val profile = currentProfile() ?: return
        val pack = ChampionshipCatalog.packs.firstOrNull { it.id == packId } ?: return
        if (profile.coins < pack.costCoins) {
            _statusMessage.value = "Need ${pack.costCoins - profile.coins} more coins to open ${pack.title}."
            return
        }
        val ownedOneOfOnes = currentCards()
            .filter { it.rarity == com.example.data.model.CardRarity.ONE_OF_ONE.name }
            .map { it.playerId }
            .toSet()
        viewModelScope.launch {
            _isBusy.value = true
            _packReveal.value = PackRevealState(
                packTitle = pack.title,
                isMythic = pack.isMythic,
                isOneOfOnePack = pack.isOneOfOnePack,
                isRipping = true
            )
            if (repository != null) {
                repository.openPack(profile, pack.id, pack.costCoins, ownedOneOfOnes)
                    .onSuccess { pulled ->
                        delay(850)
                        _packReveal.value = PackRevealState(
                            packTitle = pack.title,
                            isMythic = pack.isMythic,
                            isOneOfOnePack = pack.isOneOfOnePack,
                            isRipping = false,
                            cards = pulled,
                            revealedCount = 1
                        )
                    }
                    .onFailure {
                        _packReveal.value = null
                        _statusMessage.value = it.localizedMessage ?: "Failed to open pack."
                    }
            } else {
                val pulled = ChampionshipCatalog.rollPack(pack.id, ownedOneOfOneIds = ownedOneOfOnes)
                val now = Timestamp.now()
                updateLocal { snap ->
                    val newCards = pulled.map { p ->
                        OwnedCard(
                            id = localStore?.newCardId() ?: "local_${System.nanoTime()}",
                            playerId = p.id,
                            rarity = p.rarity.name,
                            overall = p.overall.toLong(),
                            listed = false,
                            acquiredFrom = "PACK",
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                    snap.copy(
                        profile = snap.profile.copy(
                            coins = (snap.profile.coins - pack.costCoins).coerceAtLeast(0L),
                            packsOpened = snap.profile.packsOpened + 1L
                        ),
                        cards = snap.cards + newCards
                    )
                }
                delay(850)
                _packReveal.value = PackRevealState(
                    packTitle = pack.title,
                    isMythic = pack.isMythic,
                    isOneOfOnePack = pack.isOneOfOnePack,
                    isRipping = false,
                    cards = pulled,
                    revealedCount = 1
                )
            }
            _isBusy.value = false
        }
    }

    fun revealNextCard() {
        _packReveal.update { current ->
            current?.copy(revealedCount = (current.revealedCount + 1).coerceAtMost(current.cards.size))
        }
    }

    fun revealAllCards() {
        _packReveal.update { current -> current?.copy(revealedCount = current.cards.size) }
    }

    fun dismissPackReveal() {
        _packReveal.value = null
    }

    // --- Squad & 23-Card Deck Management ---
    private fun saveSquad(formation: String, deck: List<String>, xi: List<String>, successMsg: String? = null) {
        if (repository != null) {
            viewModelScope.launch {
                repository.saveSquadConfig(formation, deck, xi)
                    .onSuccess { if (successMsg != null) _statusMessage.value = successMsg }
                    .onFailure { _statusMessage.value = "Could not save squad." }
            }
        } else {
            updateLocal { snap ->
                snap.copy(
                    profile = snap.profile.copy(
                        formation = formation,
                        deckCardIds = deck.distinct().take(23),
                        startingXiIds = xi.distinct().take(11)
                    )
                )
            }
            if (successMsg != null) _statusMessage.value = successMsg
        }
    }

    fun setFormation(formationCode: String) {
        val profile = currentProfile() ?: return
        saveSquad(formationCode, profile.deckCardIds, profile.startingXiIds)
    }

    fun autoPickBestXi() {
        val profile = currentProfile() ?: return
        val cards = currentCards().filter { !it.listed }
        if (cards.isEmpty()) return

        val deckCards = cards.sortedByDescending { it.overall }.take(23)
        val formation = TacticalFormation.fromCode(profile.formation)
        val picked = mutableListOf<String>()

        formation.slots.forEach { slot ->
            val bestMatch = deckCards
                .filter { it.id !in picked }
                .sortedByDescending { owned ->
                    val p = ChampionshipCatalog.byId[owned.playerId]
                    val exactPos = if (p?.position == slot.role) 12 else 0
                    val groupPos = if (p?.positionGroup == slot.group) 7 else 0
                    owned.overall.toInt() + exactPos + groupPos
                }
                .firstOrNull()
            if (bestMatch != null) picked.add(bestMatch.id)
        }

        saveSquad(profile.formation, deckCards.map { it.id }, picked, "Auto-picked your strongest 23-card deck & Starting XI!")
    }

    fun toggleCardInDeck(card: OwnedCard) {
        val profile = currentProfile() ?: return
        if (card.listed) {
            _statusMessage.value = "Cancel the transfer listing first."
            return
        }
        val deck = profile.deckCardIds.toMutableList()
        val xi = profile.startingXiIds.toMutableList()
        if (card.id in deck) {
            deck.remove(card.id)
            xi.remove(card.id)
        } else {
            if (deck.size >= 23) {
                _statusMessage.value = "Matchday deck is full (23/23). Remove a card first."
                return
            }
            deck.add(card.id)
        }
        saveSquad(profile.formation, deck, xi)
    }

    fun toggleCardInXi(card: OwnedCard) {
        val profile = currentProfile() ?: return
        if (card.listed) {
            _statusMessage.value = "Cancel the transfer listing first."
            return
        }
        val deck = profile.deckCardIds.toMutableList()
        val xi = profile.startingXiIds.toMutableList()
        if (card.id in xi) {
            xi.remove(card.id)
        } else {
            if (xi.size >= 11) {
                _statusMessage.value = "Starting XI is full (11/11). Swap a starter out first."
                return
            }
            if (card.id !in deck) {
                if (deck.size >= 23) {
                    _statusMessage.value = "Deck is full (23/23). Make space in your deck first."
                    return
                }
                deck.add(card.id)
            }
            xi.add(card.id)
        }
        saveSquad(profile.formation, deck, xi)
    }

    fun swapXiCards(outCardId: String, inCardId: String) {
        val profile = currentProfile() ?: return
        val deck = profile.deckCardIds.toMutableList()
        val xi = profile.startingXiIds.toMutableList()
        val idx = xi.indexOf(outCardId)
        if (idx >= 0) {
            if (inCardId in xi) {
                val otherIdx = xi.indexOf(inCardId)
                xi[idx] = inCardId
                xi[otherIdx] = outCardId
            } else {
                xi[idx] = inCardId
                if (inCardId !in deck) {
                    val deckIdx = deck.indexOf(outCardId)
                    if (deckIdx >= 0) deck[deckIdx] = inCardId else if (deck.size < 23) deck.add(inCardId)
                }
            }
        }
        saveSquad(profile.formation, deck, xi)
    }

    // --- Transfer Market ---
    fun quickSell(card: OwnedCard, sellValue: Int) {
        val profile = currentProfile() ?: return
        if (repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.quickSellCard(profile, card, sellValue)
                    .onSuccess { _statusMessage.value = "Quick sold for +$sellValue coins!" }
                    .onFailure { _statusMessage.value = it.localizedMessage ?: "Quick sell failed." }
                _isBusy.value = false
            }
        } else {
            updateLocal { snap ->
                snap.copy(
                    profile = snap.profile.copy(
                        coins = snap.profile.coins + sellValue,
                        deckCardIds = snap.profile.deckCardIds.filter { it != card.id },
                        startingXiIds = snap.profile.startingXiIds.filter { it != card.id }
                    ),
                    cards = snap.cards.filter { it.id != card.id }
                )
            }
            _statusMessage.value = "Quick sold for +$sellValue coins!"
        }
    }

    fun listCard(card: OwnedCard, price: Int) {
        val profile = currentProfile() ?: return
        if (repository == null) {
            _statusMessage.value = "Sign in with Google to post live multi-user trades — or use Sell for instant coins."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.listCardOnMarket(profile, card, price)
                .onSuccess { _statusMessage.value = "Listed on Transfer Market for $price coins." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Listing failed." }
            _isBusy.value = false
        }
    }

    fun cancelListing(listing: MarketListing) {
        val repo = repository ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.cancelListing(listing)
                .onSuccess { _statusMessage.value = "Listing cancelled — card returned to club." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not cancel listing." }
            _isBusy.value = false
        }
    }

    fun buyListing(listing: MarketListing) {
        val profile = currentProfile() ?: return
        val repo = repository ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.buyMarketListing(profile, listing)
                .onSuccess {
                    val pName = ChampionshipCatalog.byId[listing.playerId]?.name ?: "Player"
                    _statusMessage.value = "Signed $pName from ${listing.sellerName}!"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Transfer failed." }
            _isBusy.value = false
        }
    }

    fun claimListing(listing: MarketListing) {
        val profile = currentProfile() ?: return
        val repo = repository ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repo.claimSoldListing(profile, listing)
                .onSuccess { _statusMessage.value = "Claimed +${listing.price} coins from sale!" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Claim failed." }
            _isBusy.value = false
        }
    }

    fun buyFeaturedOffer(offer: FeaturedMarketOffer) {
        val profile = currentProfile() ?: return
        if (profile.coins < offer.price) {
            _statusMessage.value = "Not enough coins to sign ${offer.player.shortName}."
            return
        }
        if (repository != null) {
            viewModelScope.launch {
                _isBusy.value = true
                repository.buyFeaturedOffer(profile, offer.player, offer.price)
                    .onSuccess { _statusMessage.value = "Transfer complete! ${offer.player.name} joined your club." }
                    .onFailure { _statusMessage.value = it.localizedMessage ?: "Transfer failed." }
                _isBusy.value = false
            }
        } else {
            val now = Timestamp.now()
            updateLocal { snap ->
                snap.copy(
                    profile = snap.profile.copy(coins = (snap.profile.coins - offer.price).coerceAtLeast(0L)),
                    cards = snap.cards + OwnedCard(
                        id = localStore?.newCardId() ?: "local_${System.nanoTime()}",
                        playerId = offer.player.id,
                        rarity = offer.player.rarity.name,
                        overall = offer.player.overall.toLong(),
                        listed = false,
                        acquiredFrom = "MARKET",
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            _statusMessage.value = "Transfer complete! ${offer.player.name} joined your club."
        }
    }

    // --- 2D Animated Match Engine ---
    fun startMatchPreview(opponent: OpponentClub) {
        matchLoopJob?.cancel()
        val formation = TacticalFormation.fromCode(currentProfile()?.formation)
        _matchState.value = MatchEngine.buildInitialState(resolveHomeXi(), formation, opponent)
    }

    fun kickoffMatch() {
        val current = _matchState.value ?: return
        val formation = TacticalFormation.fromCode(currentProfile()?.formation)
        _matchState.value = current.copy(phase = MatchPhase.LIVE)
        launchMatchLoop(formation)
    }

    private fun launchMatchLoop(formation: TacticalFormation) {
        matchLoopJob?.cancel()
        matchLoopJob = viewModelScope.launch {
            while (true) {
                val state = _matchState.value ?: break
                when (state.phase) {
                    MatchPhase.LIVE -> {
                        val delayMs = if (state.speedMultiplier >= 2) 220L else 460L
                        delay(delayMs)
                        val updated = MatchEngine.stepMatchMinute(state, resolveHomeXi(), formation)
                        _matchState.value = updated
                        if (updated.phase == MatchPhase.FULL_TIME) {
                            persistMatchIfNeeded(updated)
                            break
                        }
                    }
                    MatchPhase.GOAL_BANNER -> {
                        delay(1500L)
                        _matchState.update { s ->
                            s?.takeIf { it.phase == MatchPhase.GOAL_BANNER }
                                ?.copy(phase = MatchPhase.LIVE, bannerText = null)
                        }
                    }
                    MatchPhase.HIGHLIGHT_CHOICE, MatchPhase.PRE_MATCH, MatchPhase.FULL_TIME -> {
                        delay(200L)
                        if (state.phase == MatchPhase.FULL_TIME) break
                    }
                }
            }
        }
    }

    fun toggleMatchSpeed() {
        _matchState.update { state ->
            state?.copy(speedMultiplier = if (state.speedMultiplier == 1) 2 else 1)
        }
    }

    fun setMentality(mentality: Mentality) {
        _matchState.update { state ->
            if (state == null) return@update null
            val events = listOf(
                MatchCommentaryEvent(state.minute, "Touchline shout: switched to ${mentality.label}.", MatchEventType.TACTIC)
            ) + state.commentary
            state.copy(mentality = mentality, commentary = events.take(24))
        }
    }

    fun chooseHighlightOption(option: MatchHighlightOption) {
        val state = _matchState.value ?: return
        val resolved = MatchEngine.resolveHighlight(state, option)
        _matchState.value = resolved
    }

    fun instantSimMatch() {
        matchLoopJob?.cancel()
        val state = _matchState.value ?: return
        val formation = TacticalFormation.fromCode(currentProfile()?.formation)
        val finished = MatchEngine.instantSimulate(state, resolveHomeXi(), formation)
        _matchState.value = finished
        persistMatchIfNeeded(finished)
    }

    private fun persistMatchIfNeeded(state: LiveMatchState) {
        if (state.savedToCloud) return
        val profile = currentProfile() ?: return
        val outcome = when {
            state.homeScore > state.awayScore -> "WIN"
            state.homeScore < state.awayScore -> "LOSS"
            else -> "DRAW"
        }
        if (repository != null) {
            viewModelScope.launch {
                repository.recordMatchResult(
                    profile = profile,
                    opponentName = state.opponent.managerName,
                    opponentClub = state.opponent.clubName,
                    opponentRating = state.opponent.rating,
                    homeScore = state.homeScore,
                    awayScore = state.awayScore,
                    coinsEarned = state.coinsEarned,
                    ratingDelta = state.ratingDelta
                ).onSuccess {
                    _matchState.update { it?.copy(savedToCloud = true) }
                }.onFailure {
                    _statusMessage.value = "Match finished, but cloud save failed."
                }
            }
        } else {
            val now = Timestamp.now()
            updateLocal { snap ->
                val newMatch = MatchRecord(
                    id = "local_match_${System.nanoTime()}",
                    opponentName = state.opponent.managerName,
                    opponentClub = state.opponent.clubName,
                    opponentRating = state.opponent.rating.toLong(),
                    homeScore = state.homeScore.toLong(),
                    awayScore = state.awayScore.toLong(),
                    outcome = outcome,
                    coinsEarned = state.coinsEarned.toLong(),
                    ratingDelta = state.ratingDelta.toLong(),
                    createdAt = now
                )
                snap.copy(
                    profile = snap.profile.copy(
                        coins = snap.profile.coins + state.coinsEarned,
                        wins = snap.profile.wins + if (outcome == "WIN") 1L else 0L,
                        draws = snap.profile.draws + if (outcome == "DRAW") 1L else 0L,
                        losses = snap.profile.losses + if (outcome == "LOSS") 1L else 0L,
                        goalsFor = snap.profile.goalsFor + state.homeScore,
                        goalsAgainst = snap.profile.goalsAgainst + state.awayScore,
                        rating = (snap.profile.rating + state.ratingDelta).coerceIn(100L, 5000L)
                    ),
                    matches = (listOf(newMatch) + snap.matches).take(40)
                )
            }
            _matchState.update { it?.copy(savedToCloud = true) }
        }
    }

    fun exitMatch() {
        matchLoopJob?.cancel()
        _matchState.value = null
    }

    override fun onCleared() {
        super.onCleared()
        matchLoopJob?.cancel()
    }

    private companion object {
        const val TAG = "ChampVM"
    }
}
