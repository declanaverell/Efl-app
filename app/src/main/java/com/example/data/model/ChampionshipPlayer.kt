package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class PositionGroup(val label: String) {
    GK("GK"),
    DEF("DEF"),
    MID("MID"),
    FWD("FWD")
}

enum class CardRarity(
    val displayName: String,
    val badgeLabel: String,
    val valueMultiplier: Double,
    val isHolographic: Boolean
) {
    COMMON("Standard", "STD", 1.0, false),
    SILVER("Silver Star", "SLV", 1.25, false),
    GOLD("Rare Gold", "GLD", 1.8, false),
    TOTW("Team of the Week", "TOTW", 2.9, true),
    ICON_HOLO("Championship Icon", "HOLO", 5.0, true),
    ONE_OF_ONE("1/1 Mythic", "1/1", 12.0, true);

    companion object {
        fun fromRaw(raw: String?): CardRarity =
            entries.firstOrNull { it.name == raw } ?: COMMON
    }
}

data class PlayerSeasonStats(
    val appearances: Int,
    val goals: Int,
    val assists: Int,
    val cleanSheets: Int = 0,
    val avgRating: Double,
    val note: String
)

data class ChampionshipPlayer(
    val id: String,
    val name: String,
    val shortName: String,
    val club: String,
    val clubCode: String,
    val clubPrimaryColor: Color,
    val clubSecondaryColor: Color,
    val nationality: String,
    val position: String,
    val positionGroup: PositionGroup,
    val shirtNumber: Int,
    val overall: Int,
    val pace: Int,
    val shooting: Int,
    val passing: Int,
    val dribbling: Int,
    val defending: Int,
    val physical: Int,
    val rarity: CardRarity,
    val baseValue: Int,
    val wikiSlug: String,
    val seasonStats: PlayerSeasonStats,
    val basePhotoId: String? = null,
    val serialLabel: String? = null,
    val variantTag: String? = null
) {
    val photoCacheKey: String
        get() = basePhotoId ?: id

    val isOneOfOne: Boolean
        get() = rarity == CardRarity.ONE_OF_ONE

    val initials: String
        get() = name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
}
