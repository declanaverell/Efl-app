package com.example.data.model

import androidx.compose.ui.graphics.Color

data class FormationSlot(
    val index: Int,
    val role: String,
    val group: PositionGroup,
    /** Normalized pitch coords: x in 0..1 (left to right), y in 0..1 (bottom=own goal to top=opponent goal) */
    val x: Float,
    val y: Float
)

enum class TacticalFormation(val code: String, val title: String, val slots: List<FormationSlot>) {
    F433(
        code = "4-3-3",
        title = "Attacking 4-3-3",
        slots = listOf(
            FormationSlot(0, "GK", PositionGroup.GK, 0.50f, 0.10f),
            FormationSlot(1, "LB", PositionGroup.DEF, 0.16f, 0.27f),
            FormationSlot(2, "CB", PositionGroup.DEF, 0.38f, 0.24f),
            FormationSlot(3, "CB", PositionGroup.DEF, 0.62f, 0.24f),
            FormationSlot(4, "RB", PositionGroup.DEF, 0.84f, 0.27f),
            FormationSlot(5, "CM", PositionGroup.MID, 0.26f, 0.49f),
            FormationSlot(6, "CDM", PositionGroup.MID, 0.50f, 0.44f),
            FormationSlot(7, "CM", PositionGroup.MID, 0.74f, 0.49f),
            FormationSlot(8, "LW", PositionGroup.FWD, 0.19f, 0.74f),
            FormationSlot(9, "ST", PositionGroup.FWD, 0.50f, 0.80f),
            FormationSlot(10, "RW", PositionGroup.FWD, 0.81f, 0.74f)
        )
    ),
    F442(
        code = "4-4-2",
        title = "Classic 4-4-2",
        slots = listOf(
            FormationSlot(0, "GK", PositionGroup.GK, 0.50f, 0.10f),
            FormationSlot(1, "LB", PositionGroup.DEF, 0.16f, 0.27f),
            FormationSlot(2, "CB", PositionGroup.DEF, 0.38f, 0.24f),
            FormationSlot(3, "CB", PositionGroup.DEF, 0.62f, 0.24f),
            FormationSlot(4, "RB", PositionGroup.DEF, 0.84f, 0.27f),
            FormationSlot(5, "LM", PositionGroup.MID, 0.16f, 0.53f),
            FormationSlot(6, "CM", PositionGroup.MID, 0.39f, 0.49f),
            FormationSlot(7, "CM", PositionGroup.MID, 0.61f, 0.49f),
            FormationSlot(8, "RM", PositionGroup.MID, 0.84f, 0.53f),
            FormationSlot(9, "ST", PositionGroup.FWD, 0.37f, 0.77f),
            FormationSlot(10, "ST", PositionGroup.FWD, 0.63f, 0.77f)
        )
    ),
    F352(
        code = "3-5-2",
        title = "Wingback 3-5-2",
        slots = listOf(
            FormationSlot(0, "GK", PositionGroup.GK, 0.50f, 0.10f),
            FormationSlot(1, "CB", PositionGroup.DEF, 0.26f, 0.24f),
            FormationSlot(2, "CB", PositionGroup.DEF, 0.50f, 0.22f),
            FormationSlot(3, "CB", PositionGroup.DEF, 0.74f, 0.24f),
            FormationSlot(4, "LWB", PositionGroup.MID, 0.13f, 0.49f),
            FormationSlot(5, "CM", PositionGroup.MID, 0.33f, 0.47f),
            FormationSlot(6, "CAM", PositionGroup.MID, 0.50f, 0.57f),
            FormationSlot(7, "CM", PositionGroup.MID, 0.67f, 0.47f),
            FormationSlot(8, "RWB", PositionGroup.MID, 0.87f, 0.49f),
            FormationSlot(9, "ST", PositionGroup.FWD, 0.36f, 0.78f),
            FormationSlot(10, "ST", PositionGroup.FWD, 0.64f, 0.78f)
        )
    ),
    F4231(
        code = "4-2-3-1",
        title = "Balanced 4-2-3-1",
        slots = listOf(
            FormationSlot(0, "GK", PositionGroup.GK, 0.50f, 0.10f),
            FormationSlot(1, "LB", PositionGroup.DEF, 0.16f, 0.26f),
            FormationSlot(2, "CB", PositionGroup.DEF, 0.38f, 0.23f),
            FormationSlot(3, "CB", PositionGroup.DEF, 0.62f, 0.23f),
            FormationSlot(4, "RB", PositionGroup.DEF, 0.84f, 0.26f),
            FormationSlot(5, "CDM", PositionGroup.MID, 0.36f, 0.43f),
            FormationSlot(6, "CDM", PositionGroup.MID, 0.64f, 0.43f),
            FormationSlot(7, "LAM", PositionGroup.MID, 0.20f, 0.63f),
            FormationSlot(8, "CAM", PositionGroup.MID, 0.50f, 0.61f),
            FormationSlot(9, "RAM", PositionGroup.MID, 0.80f, 0.63f),
            FormationSlot(10, "ST", PositionGroup.FWD, 0.50f, 0.81f)
        )
    );

    companion object {
        fun fromCode(code: String?): TacticalFormation =
            entries.firstOrNull { it.code == code } ?: F433
    }
}

enum class Mentality(val label: String, val attackBoost: Float, val defenseBoost: Float) {
    DEFENSIVE("Contain", 0.90f, 1.14f),
    BALANCED("Balanced", 1.00f, 1.00f),
    ATTACKING("All-Out", 1.15f, 0.88f)
}

data class OpponentClub(
    val id: String,
    val clubName: String,
    val managerName: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val rating: Int,
    val formationCode: String,
    val leaguePoints: Int,
    val played: Int,
    val goalDiff: Int,
    val starPlayerName: String,
    val playerIds: List<String>
)

data class PitchDot(
    val id: String,
    val label: String,
    val number: Int,
    val isHome: Boolean,
    val x: Float,
    val y: Float
)

data class MatchHighlightOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val successChancePct: Int,
    val isDefensive: Boolean = false
)

data class ActiveHighlight(
    val minute: Int,
    val headline: String,
    val player: ChampionshipPlayer,
    val isAttacking: Boolean,
    val options: List<MatchHighlightOption>
)

enum class MatchEventType {
    KICKOFF,
    GOAL_HOME,
    GOAL_AWAY,
    SAVE,
    CHANCE,
    YELLOW,
    FULL_TIME,
    TACTIC
}

data class MatchCommentaryEvent(
    val minute: Int,
    val text: String,
    val type: MatchEventType
)

enum class MatchPhase {
    PRE_MATCH,
    LIVE,
    HIGHLIGHT_CHOICE,
    GOAL_BANNER,
    FULL_TIME
}

data class LiveMatchState(
    val phase: MatchPhase = MatchPhase.PRE_MATCH,
    val opponent: OpponentClub,
    val minute: Int = 0,
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val homePossession: Int = 52,
    val homeShots: Int = 0,
    val awayShots: Int = 0,
    val homeXg: Float = 0f,
    val awayXg: Float = 0f,
    val homeYellows: Int = 0,
    val awayYellows: Int = 0,
    val speedMultiplier: Int = 1,
    val mentality: Mentality = Mentality.BALANCED,
    val ballX: Float = 0.5f,
    val ballY: Float = 0.5f,
    val prevBallX: Float = 0.5f,
    val prevBallY: Float = 0.5f,
    val homeDots: List<PitchDot> = emptyList(),
    val awayDots: List<PitchDot> = emptyList(),
    val commentary: List<MatchCommentaryEvent> = emptyList(),
    val activeHighlight: ActiveHighlight? = null,
    val bannerText: String? = null,
    val bannerIsHomeGoal: Boolean = true,
    val coinsEarned: Int = 0,
    val ratingDelta: Int = 0,
    val savedToCloud: Boolean = false,
    val manOfTheMatch: String? = null
)

data class PackDefinition(
    val id: String,
    val title: String,
    val subtitle: String,
    val costCoins: Int,
    val cardCount: Int,
    val guaranteeLabel: String,
    val isMythic: Boolean,
    val isOneOfOnePack: Boolean = false
)
