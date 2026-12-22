package com.example.data.repository

import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.MarketListing
import com.example.data.model.MatchRecord
import com.example.data.model.OwnedCard
import com.example.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChampRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userRef(uid: String) = db.collection("users").document(uid)
    private fun cardsCol(uid: String) = userRef(uid).collection("cards")
    private fun matchesCol(uid: String) = userRef(uid).collection("matches")
    private fun listingsCol() = db.collection("market_listings")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userRef(uid).snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeCards(uid: String): Flow<List<OwnedCard>> = flow {
        val path = "users/$uid/cards"
        emitAll(
            cardsCol(uid).snapshots()
                .map { snap -> snap.toObjects(OwnedCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMatches(uid: String): Flow<List<MatchRecord>> = flow {
        val path = "users/$uid/matches"
        emitAll(
            matchesCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeActiveListings(uid: String): Flow<List<MarketListing>> = flow {
        val path = "market_listings"
        emitAll(
            listingsCol()
                .whereEqualTo("status", "ACTIVE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyListings(uid: String): Flow<List<MarketListing>> = flow {
        val path = "market_listings"
        emitAll(
            listingsCol()
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    /** Seeds a fresh club profile + 23 real starter EFL Championship cards on first sign-in. */
    suspend fun ensureClubInitialized(managerNameInput: String?): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val existing = userRef(uid).get().await()
            if (existing.exists()) return Result.success(Unit)

            val cleanManager = managerNameInput?.trim().orEmpty()
                .ifBlank { "Gaffer" }
                .take(40)
            val clubName = "${cleanManager.split(" ").first().take(18)} XI FC".take(40)

            val batch = db.batch()
            val deckIds = mutableListOf<String>()
            ChampionshipCatalog.starterDeckPlayerIds.take(23).forEachIndexed { idx, pid ->
                val player = ChampionshipCatalog.byId[pid] ?: return@forEachIndexed
                val cardRef = cardsCol(uid).document("starter_$idx")
                deckIds.add(cardRef.id)
                batch.set(
                    cardRef,
                    mapOf(
                        "playerId" to player.id,
                        "rarity" to player.rarity.name,
                        "overall" to player.overall.toLong(),
                        "listed" to false,
                        "acquiredFrom" to "STARTER",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val starterXi = autoPickXiIds(
                deckIds.zip(ChampionshipCatalog.starterDeckPlayerIds.mapNotNull { ChampionshipCatalog.byId[it] })
            )

            batch.set(
                userRef(uid),
                mapOf(
                    "userId" to uid,
                    "managerName" to cleanManager,
                    "clubName" to clubName,
                    "coins" to 2500L,
                    "wins" to 0L,
                    "draws" to 0L,
                    "losses" to 0L,
                    "goalsFor" to 0L,
                    "goalsAgainst" to 0L,
                    "packsOpened" to 0L,
                    "rating" to 1000L,
                    "formation" to "4-3-3",
                    "deckCardIds" to deckIds,
                    "startingXiIds" to starterXi,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun autoPickXiIds(pairs: List<Pair<String, ChampionshipPlayer>>): List<String> {
        val picked = mutableListOf<String>()
        fun pickTop(count: Int, predicate: (ChampionshipPlayer) -> Boolean) {
            pairs.filter { it.first !in picked && predicate(it.second) }
                .sortedByDescending { it.second.overall }
                .take(count)
                .forEach { picked.add(it.first) }
        }
        pickTop(1) { it.positionGroup.name == "GK" }
        pickTop(4) { it.positionGroup.name == "DEF" }
        pickTop(3) { it.positionGroup.name == "MID" }
        pickTop(3) { it.positionGroup.name == "FWD" }
        if (picked.size < 11) {
            pairs.filter { it.first !in picked }
                .sortedByDescending { it.second.overall }
                .take(11 - picked.size)
                .forEach { picked.add(it.first) }
        }
        return picked.take(11)
    }

    suspend fun openPack(
        profile: UserProfile,
        packId: String,
        costCoins: Int,
        ownedOneOfOneIds: Set<String> = emptySet()
    ): Result<List<ChampionshipPlayer>> {
        var path = "users"
        return try {
            val uid = requireUserId()
            check(profile.coins >= costCoins) { "Not enough coins for this pack." }
            path = "users/$uid/cards"
            val pulled = ChampionshipCatalog.rollPack(packId, ownedOneOfOneIds = ownedOneOfOneIds)
            val batch = db.batch()
            pulled.forEach { player ->
                val ref = cardsCol(uid).document()
                batch.set(
                    ref,
                    mapOf(
                        "playerId" to player.id,
                        "rarity" to player.rarity.name,
                        "overall" to player.overall.toLong(),
                        "listed" to false,
                        "acquiredFrom" to "PACK",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                userRef(uid),
                mapOf(
                    "coins" to (profile.coins - costCoins).coerceAtLeast(0L),
                    "packsOpened" to profile.packsOpened + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(pulled)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSquadConfig(formation: String, deckIds: List<String>, xiIds: List<String>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val validFormation = formation.takeIf { it in setOf("4-3-3", "4-4-2", "3-5-2", "4-2-3-1") } ?: "4-3-3"
            userRef(uid).update(
                mapOf(
                    "formation" to validFormation,
                    "deckCardIds" to deckIds.distinct().take(23),
                    "startingXiIds" to xiIds.distinct().take(11),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateClubName(clubName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val clean = clubName.trim().take(40)
            require(clean.isNotEmpty()) { "Club name cannot be empty." }
            userRef(uid).update(
                mapOf(
                    "clubName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun quickSellCard(profile: UserProfile, card: OwnedCard, sellValue: Int): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(!card.listed) { "Cancel the market listing before quick selling." }
            path = "users/$uid/cards/${card.id}"
            val batch = db.batch()
            batch.delete(cardsCol(uid).document(card.id))
            batch.update(
                userRef(uid),
                mapOf(
                    "coins" to (profile.coins + sellValue).coerceAtMost(100_000_000L),
                    "deckCardIds" to profile.deckCardIds.filter { it != card.id },
                    "startingXiIds" to profile.startingXiIds.filter { it != card.id },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun listCardOnMarket(profile: UserProfile, card: OwnedCard, price: Int): Result<Unit> {
        var path = "market_listings"
        return try {
            val uid = requireUserId()
            require(!card.listed) { "Card is already listed." }
            require(price in 100..500_000) { "Price must be between 100 and 500,000 coins." }
            val listingRef = listingsCol().document()
            path = listingRef.path
            val batch = db.batch()
            batch.set(
                listingRef,
                mapOf(
                    "sellerId" to uid,
                    "sellerName" to profile.clubName.take(40).ifBlank { "Champ XI FC" },
                    "cardId" to card.id,
                    "playerId" to card.playerId,
                    "rarity" to card.rarity,
                    "overall" to card.overall,
                    "price" to price.toLong(),
                    "status" to "ACTIVE",
                    "claimed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                cardsCol(uid).document(card.id),
                mapOf(
                    "listed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef(uid),
                mapOf(
                    "deckCardIds" to profile.deckCardIds.filter { it != card.id },
                    "startingXiIds" to profile.startingXiIds.filter { it != card.id },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelListing(listing: MarketListing): Result<Unit> {
        var path = "market_listings/${listing.id}"
        return try {
            val uid = requireUserId()
            check(listing.sellerId == uid) { "Only the seller can cancel this listing." }
            check(listing.status == "ACTIVE") { "Only active listings can be cancelled." }
            val batch = db.batch()
            batch.update(
                listingsCol().document(listing.id),
                mapOf(
                    "status" to "CANCELLED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                cardsCol(uid).document(listing.cardId),
                mapOf(
                    "listed" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyMarketListing(profile: UserProfile, listing: MarketListing): Result<Unit> {
        var path = "market_listings/${listing.id}"
        return try {
            val uid = requireUserId()
            check(listing.sellerId != uid) { "You cannot buy your own listing." }
            check(listing.status == "ACTIVE") { "This listing is no longer active." }
            check(profile.coins >= listing.price) { "Insufficient coins for this transfer." }
            val batch = db.batch()
            batch.update(
                listingsCol().document(listing.id),
                mapOf(
                    "status" to "SOLD",
                    "buyerId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val newCardRef = cardsCol(uid).document()
            batch.set(
                newCardRef,
                mapOf(
                    "playerId" to listing.playerId,
                    "rarity" to listing.rarity,
                    "overall" to listing.overall,
                    "listed" to false,
                    "acquiredFrom" to "MARKET",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef(uid),
                mapOf(
                    "coins" to (profile.coins - listing.price).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimSoldListing(profile: UserProfile, listing: MarketListing): Result<Unit> {
        var path = "market_listings/${listing.id}"
        return try {
            val uid = requireUserId()
            check(listing.sellerId == uid && listing.status == "SOLD" && !listing.claimed) {
                "Listing proceeds cannot be claimed."
            }
            val batch = db.batch()
            batch.update(
                listingsCol().document(listing.id),
                mapOf(
                    "claimed" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(cardsCol(uid).document(listing.cardId))
            batch.update(
                userRef(uid),
                mapOf(
                    "coins" to (profile.coins + listing.price).coerceAtMost(100_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyFeaturedOffer(profile: UserProfile, player: ChampionshipPlayer, price: Int): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            check(profile.coins >= price) { "Not enough coins to sign ${player.shortName}." }
            path = "users/$uid/cards"
            val batch = db.batch()
            batch.set(
                cardsCol(uid).document(),
                mapOf(
                    "playerId" to player.id,
                    "rarity" to player.rarity.name,
                    "overall" to player.overall.toLong(),
                    "listed" to false,
                    "acquiredFrom" to "MARKET",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef(uid),
                mapOf(
                    "coins" to (profile.coins - price).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        profile: UserProfile,
        opponentName: String,
        opponentClub: String,
        opponentRating: Int,
        homeScore: Int,
        awayScore: Int,
        coinsEarned: Int,
        ratingDelta: Int
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches"
            val outcome = when {
                homeScore > awayScore -> "WIN"
                homeScore < awayScore -> "LOSS"
                else -> "DRAW"
            }
            val batch = db.batch()
            batch.set(
                matchesCol(uid).document(),
                mapOf(
                    "opponentName" to opponentName.take(60),
                    "opponentClub" to opponentClub.take(50),
                    "opponentRating" to opponentRating.coerceIn(40, 99).toLong(),
                    "homeScore" to homeScore.coerceIn(0, 30).toLong(),
                    "awayScore" to awayScore.coerceIn(0, 30).toLong(),
                    "outcome" to outcome,
                    "coinsEarned" to coinsEarned.coerceIn(0, 10000).toLong(),
                    "ratingDelta" to ratingDelta.coerceIn(-100, 100).toLong(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef(uid),
                mapOf(
                    "coins" to (profile.coins + coinsEarned).coerceAtMost(100_000_000L),
                    "wins" to profile.wins + if (outcome == "WIN") 1L else 0L,
                    "draws" to profile.draws + if (outcome == "DRAW") 1L else 0L,
                    "losses" to profile.losses + if (outcome == "LOSS") 1L else 0L,
                    "goalsFor" to profile.goalsFor + homeScore.coerceAtLeast(0).toLong(),
                    "goalsAgainst" to profile.goalsAgainst + awayScore.coerceAtLeast(0).toLong(),
                    "rating" to (profile.rating + ratingDelta).coerceIn(100L, 5000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
