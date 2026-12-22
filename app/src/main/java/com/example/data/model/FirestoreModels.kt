package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val managerName: String = "Gaffer",
    val clubName: String = "Champ XI FC",
    val coins: Long = 2500L,
    val wins: Long = 0L,
    val draws: Long = 0L,
    val losses: Long = 0L,
    val goalsFor: Long = 0L,
    val goalsAgainst: Long = 0L,
    val packsOpened: Long = 0L,
    val rating: Long = 1000L,
    val formation: String = "4-3-3",
    val deckCardIds: List<String> = emptyList(),
    val startingXiIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val matchesPlayed: Int get() = (wins + draws + losses).toInt()
    val points: Int get() = (wins * 3 + draws).toInt()
    val goalDifference: Int get() = (goalsFor - goalsAgainst).toInt()
}

@Keep
@IgnoreExtraProperties
data class OwnedCard(
    @DocumentId val id: String = "",
    val playerId: String = "",
    val rarity: String = CardRarity.COMMON.name,
    val overall: Long = 70L,
    val listed: Boolean = false,
    val acquiredFrom: String = "STARTER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val rarityEnum: CardRarity get() = CardRarity.fromRaw(rarity)
}

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val opponentName: String = "",
    val opponentClub: String = "",
    val opponentRating: Long = 75L,
    val homeScore: Long = 0L,
    val awayScore: Long = 0L,
    val outcome: String = "DRAW",
    val coinsEarned: Long = 0L,
    val ratingDelta: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketListing(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val cardId: String = "",
    val playerId: String = "",
    val rarity: String = CardRarity.COMMON.name,
    val overall: Long = 70L,
    val price: Long = 500L,
    val status: String = "ACTIVE",
    val buyerId: String? = null,
    val claimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val rarityEnum: CardRarity get() = CardRarity.fromRaw(rarity)
}

data class FeaturedMarketOffer(
    val offerId: String,
    val player: ChampionshipPlayer,
    val price: Int,
    val tag: String,
    val sellerLabel: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
