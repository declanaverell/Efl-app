package com.example.data.engine

import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.ActiveHighlight
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.LiveMatchState
import com.example.data.model.MatchCommentaryEvent
import com.example.data.model.MatchEventType
import com.example.data.model.MatchHighlightOption
import com.example.data.model.MatchPhase
import com.example.data.model.Mentality
import com.example.data.model.OpponentClub
import com.example.data.model.PitchDot
import com.example.data.model.PositionGroup
import com.example.data.model.TacticalFormation
import kotlin.math.roundToInt
import kotlin.random.Random

object MatchEngine {

    fun buildInitialState(
        homeXi: List<ChampionshipPlayer>,
        homeFormation: TacticalFormation,
        opponent: OpponentClub
    ): LiveMatchState {
        val homeDots = homeFormation.slots.mapIndexed { idx, slot ->
            val p = homeXi.getOrNull(idx)
            PitchDot(
                id = "h_$idx",
                label = p?.shortName?.take(7) ?: slot.role,
                number = p?.shirtNumber ?: (idx + 1),
                isHome = true,
                x = slot.x,
                y = slot.y
            )
        }
        val awayFormation = TacticalFormation.fromCode(opponent.formationCode)
        val awayDots = awayFormation.slots.mapIndexed { idx, slot ->
            val p = opponent.playerIds.getOrNull(idx)?.let { ChampionshipCatalog.byId[it] }
            PitchDot(
                id = "a_$idx",
                label = p?.shortName?.take(7) ?: slot.role,
                number = p?.shirtNumber ?: (idx + 1),
                isHome = false,
                x = 1f - slot.x,
                y = 1f - slot.y
            )
        }
        return LiveMatchState(
            phase = MatchPhase.PRE_MATCH,
            opponent = opponent,
            homeDots = homeDots,
            awayDots = awayDots,
            commentary = listOf(
                MatchCommentaryEvent(0, "Players emerge under the floodlights against ${opponent.clubName}.", MatchEventType.KICKOFF)
            )
        )
    }

    fun stepMatchMinute(
        state: LiveMatchState,
        homeXi: List<ChampionshipPlayer>,
        homeFormation: TacticalFormation,
        rng: Random = Random.Default
    ): LiveMatchState {
        val nextMin = (state.minute + 1).coerceAtMost(90)
        val homeOvr = (homeXi.map { it.overall }.average().takeIf { !it.isNaN() } ?: 75.0).toFloat()
        val awayOvr = state.opponent.rating.toFloat()

        val homePower = homeOvr * state.mentality.attackBoost
        val awayPower = awayOvr / state.mentality.defenseBoost
        val total = (homePower + awayPower).coerceAtLeast(1f)
        val homeControl = (homePower / total).coerceIn(0.30f, 0.72f)

        // Move ball organically across the pitch with tactical bias
        val attackPhase = (nextMin % 12) / 12f
        val baseBallY = if (rng.nextFloat() < homeControl) {
            (0.35f + attackPhase * 0.45f + rng.nextFloat() * 0.14f).coerceIn(0.14f, 0.90f)
        } else {
            (0.65f - attackPhase * 0.45f - rng.nextFloat() * 0.14f).coerceIn(0.10f, 0.86f)
        }
        val nextBallX = (0.14f + rng.nextFloat() * 0.72f).coerceIn(0.10f, 0.90f)

        // Shift outfield dots smoothly around ball Y like Football Manager 2D!
        val shiftY = (baseBallY - 0.5f) * 0.24f
        val shiftX = (nextBallX - 0.5f) * 0.14f

        val nextHomeDots = homeFormation.slots.mapIndexed { idx, slot ->
            val prev = state.homeDots.getOrNull(idx)
            val isGk = slot.group == PositionGroup.GK
            val targetX = if (isGk) (0.5f + shiftX * 0.25f) else (slot.x + shiftX + (rng.nextFloat() - 0.5f) * 0.04f).coerceIn(0.08f, 0.92f)
            val targetY = if (isGk) slot.y else (slot.y + shiftY + (rng.nextFloat() - 0.5f) * 0.04f).coerceIn(0.14f, 0.88f)
            (prev ?: PitchDot("h_$idx", slot.role, idx + 1, true, slot.x, slot.y)).copy(x = targetX, y = targetY)
        }
        val awayFormation = TacticalFormation.fromCode(state.opponent.formationCode)
        val nextAwayDots = awayFormation.slots.mapIndexed { idx, slot ->
            val prev = state.awayDots.getOrNull(idx)
            val isGk = slot.group == PositionGroup.GK
            val baseX = 1f - slot.x
            val baseY = 1f - slot.y
            val targetX = if (isGk) (0.5f + shiftX * 0.25f) else (baseX + shiftX + (rng.nextFloat() - 0.5f) * 0.04f).coerceIn(0.08f, 0.92f)
            val targetY = if (isGk) baseY else (baseY + shiftY + (rng.nextFloat() - 0.5f) * 0.04f).coerceIn(0.12f, 0.86f)
            (prev ?: PitchDot("a_$idx", slot.role, idx + 1, false, baseX, baseY)).copy(x = targetX, y = targetY)
        }

        val nextPossession = ((state.homePossession * 0.86f) + (homeControl * 100f * 0.14f)).roundToInt().coerceIn(32, 68)
        val events = state.commentary.toMutableList()
        var hShots = state.homeShots
        var aShots = state.awayShots
        var hXg = state.homeXg
        var aXg = state.awayXg
        var hScore = state.homeScore
        var aScore = state.awayScore
        var hYellow = state.homeYellows
        var aYellow = state.awayYellows
        var bannerText: String? = null
        var bannerHome = true
        var nextPhase = MatchPhase.LIVE
        var highlight: ActiveHighlight? = null

        val starAttacker = homeXi.filter { it.positionGroup == PositionGroup.FWD || it.positionGroup == PositionGroup.MID }
            .maxByOrNull { it.shooting + it.pace } ?: homeXi.firstOrNull()
        val starDefender = homeXi.filter { it.positionGroup == PositionGroup.DEF || it.positionGroup == PositionGroup.GK }
            .maxByOrNull { it.defending } ?: homeXi.firstOrNull()

        // Interactive highlights at dramatic match moments!
        val triggerInteractive = nextMin in listOf(18, 42, 67, 84) && starAttacker != null && starDefender != null
        if (triggerInteractive) {
            val attacking = (nextMin == 18 || nextMin == 67 || rng.nextFloat() < 0.65f)
            if (attacking && starAttacker != null) {
                val shootChance = (52 + (starAttacker.shooting - awayOvr)).roundToInt().coerceIn(32, 78)
                val passChance = (58 + (starAttacker.passing - awayOvr)).roundToInt().coerceIn(36, 82)
                val dribbleChance = (49 + (starAttacker.dribbling - awayOvr)).roundToInt().coerceIn(28, 76)
                highlight = ActiveHighlight(
                    minute = nextMin,
                    headline = "${starAttacker.shortName} breaks into the final third!",
                    player = starAttacker,
                    isAttacking = true,
                    options = listOf(
                        MatchHighlightOption("shoot", "Whip Shot Far Post", "Use ${starAttacker.shooting} SHO finish", shootChance),
                        MatchHighlightOption("through", "Slip Through-Ball", "Exploit space (${starAttacker.passing} PAS)", passChance),
                        MatchHighlightOption("dribble", "Cut Inside & Strike", "Beat marker (${starAttacker.dribbling} DRI)", dribbleChance)
                    )
                )
                nextPhase = MatchPhase.HIGHLIGHT_CHOICE
            } else if (starDefender != null) {
                val tackleChance = (55 + (starDefender.defending - awayOvr)).roundToInt().coerceIn(35, 80)
                val pressChance = (50 + (starDefender.physical - awayOvr)).roundToInt().coerceIn(32, 76)
                highlight = ActiveHighlight(
                    minute = nextMin,
                    headline = "${state.opponent.starPlayerName} drives toward your box!",
                    player = starDefender,
                    isAttacking = false,
                    options = listOf(
                        MatchHighlightOption("tackle", "Step In & Tackle", "Commit ${starDefender.defending} DEF", tackleChance, isDefensive = true),
                        MatchHighlightOption("contain", "Block Passing Lane", "Stay disciplined (${starDefender.physical} PHY)", pressChance, isDefensive = true)
                    )
                )
                nextPhase = MatchPhase.HIGHLIGHT_CHOICE
            }
        } else if (rng.nextFloat() < 0.085f) {
            // Ambient background shot / save / goal
            if (rng.nextFloat() < homeControl) {
                hShots += 1
                val xgAdd = 0.08f + rng.nextFloat() * 0.22f
                hXg += xgAdd
                if (rng.nextFloat() < xgAdd * 0.72f && starAttacker != null) {
                    hScore += 1
                    bannerText = "GOAL! ${starAttacker.shortName} ($nextMin')"
                    bannerHome = true
                    nextPhase = MatchPhase.GOAL_BANNER
                    events.add(0, MatchCommentaryEvent(nextMin, "GOAL! ${starAttacker.name} fires home clinically for the lead!", MatchEventType.GOAL_HOME))
                } else {
                    events.add(0, MatchCommentaryEvent(nextMin, "Close! Effort from ${starAttacker?.shortName ?: "forward"} tipped wide.", MatchEventType.SAVE))
                }
            } else {
                aShots += 1
                val xgAdd = 0.07f + rng.nextFloat() * 0.20f
                aXg += xgAdd
                if (rng.nextFloat() < xgAdd * 0.65f) {
                    aScore += 1
                    bannerText = "${state.opponent.clubName.uppercase()} GOAL ($nextMin')"
                    bannerHome = false
                    nextPhase = MatchPhase.GOAL_BANNER
                    events.add(0, MatchCommentaryEvent(nextMin, "${state.opponent.starPlayerName} finds the corner against the run of play.", MatchEventType.GOAL_AWAY))
                } else {
                    events.add(0, MatchCommentaryEvent(nextMin, "Big glove save! Your keeper denies ${state.opponent.starPlayerName}.", MatchEventType.SAVE))
                }
            }
        } else if (nextMin == 45) {
            events.add(0, MatchCommentaryEvent(45, "Half-time whistle approaches — $hScore-$aScore.", MatchEventType.CHANCE))
        } else if (rng.nextFloat() < 0.025f) {
            if (rng.nextBoolean()) {
                hYellow += 1
                events.add(0, MatchCommentaryEvent(nextMin, "Yellow card for a tactical foul breaking up the counter.", MatchEventType.YELLOW))
            } else {
                aYellow += 1
                events.add(0, MatchCommentaryEvent(nextMin, "${state.opponent.clubName} midfielder booked for late challenge.", MatchEventType.YELLOW))
            }
        }

        val finalState = state.copy(
            phase = if (nextMin >= 90) MatchPhase.FULL_TIME else nextPhase,
            minute = nextMin,
            homeScore = hScore,
            awayScore = aScore,
            homePossession = nextPossession,
            homeShots = hShots,
            awayShots = aShots,
            homeXg = hXg,
            awayXg = aXg,
            homeYellows = hYellow,
            awayYellows = aYellow,
            prevBallX = state.ballX,
            prevBallY = state.ballY,
            ballX = if (bannerText != null && bannerHome) 0.50f else nextBallX,
            ballY = if (bannerText != null && bannerHome) 0.96f else if (bannerText != null && !bannerHome) 0.04f else baseBallY,
            homeDots = nextHomeDots,
            awayDots = nextAwayDots,
            commentary = events.take(24),
            activeHighlight = highlight,
            bannerText = bannerText,
            bannerIsHomeGoal = bannerHome
        )

        return if (nextMin >= 90) finalizeMatch(finalState, homeXi) else finalState
    }

    fun resolveHighlight(
        state: LiveMatchState,
        option: MatchHighlightOption,
        rng: Random = Random.Default
    ): LiveMatchState {
        val hl = state.activeHighlight ?: return state.copy(phase = MatchPhase.LIVE)
        val success = rng.nextInt(100) < option.successChancePct
        val events = state.commentary.toMutableList()

        return if (hl.isAttacking) {
            if (success) {
                events.add(0, MatchCommentaryEvent(hl.minute, "SENSATIONAL! ${hl.player.name} executes '${option.title}' and buries it!", MatchEventType.GOAL_HOME))
                state.copy(
                    phase = MatchPhase.GOAL_BANNER,
                    homeScore = state.homeScore + 1,
                    homeShots = state.homeShots + 1,
                    homeXg = state.homeXg + 0.36f,
                    prevBallX = state.ballX,
                    prevBallY = state.ballY,
                    ballX = 0.50f,
                    ballY = 0.97f,
                    bannerText = "GOAL! ${hl.player.shortName} (${hl.minute}')",
                    bannerIsHomeGoal = true,
                    activeHighlight = null,
                    commentary = events.take(24)
                )
            } else {
                events.add(0, MatchCommentaryEvent(hl.minute, "Denied! '${option.title}' from ${hl.player.shortName} narrowly blocked.", MatchEventType.SAVE))
                state.copy(
                    phase = MatchPhase.LIVE,
                    homeShots = state.homeShots + 1,
                    homeXg = state.homeXg + 0.18f,
                    prevBallX = state.ballX,
                    prevBallY = state.ballY,
                    ballX = 0.62f,
                    ballY = 0.84f,
                    activeHighlight = null,
                    commentary = events.take(24)
                )
            }
        } else {
            if (success) {
                events.add(0, MatchCommentaryEvent(hl.minute, "Heroic defending! ${hl.player.shortName} executes '${option.title}' cleanly.", MatchEventType.SAVE))
                state.copy(
                    phase = MatchPhase.LIVE,
                    prevBallX = state.ballX,
                    prevBallY = state.ballY,
                    ballX = 0.44f,
                    ballY = 0.38f,
                    activeHighlight = null,
                    commentary = events.take(24)
                )
            } else {
                events.add(0, MatchCommentaryEvent(hl.minute, "${state.opponent.starPlayerName} beats the challenge and fires into the net!", MatchEventType.GOAL_AWAY))
                state.copy(
                    phase = MatchPhase.GOAL_BANNER,
                    awayScore = state.awayScore + 1,
                    awayShots = state.awayShots + 1,
                    awayXg = state.awayXg + 0.34f,
                    prevBallX = state.ballX,
                    prevBallY = state.ballY,
                    ballX = 0.50f,
                    ballY = 0.03f,
                    bannerText = "${state.opponent.clubName.uppercase()} GOAL (${hl.minute}')",
                    bannerIsHomeGoal = false,
                    activeHighlight = null,
                    commentary = events.take(24)
                )
            }
        }
    }

    fun finalizeMatch(state: LiveMatchState, homeXi: List<ChampionshipPlayer>): LiveMatchState {
        val coins = when {
            state.homeScore > state.awayScore -> 420 + (state.opponent.rating - 70).coerceAtLeast(0) * 18 + state.homeScore * 35
            state.homeScore == state.awayScore -> 220 + state.homeScore * 20
            else -> 120
        }
        val delta = when {
            state.homeScore > state.awayScore -> 18 + (state.opponent.rating - 75).coerceAtLeast(0) * 2
            state.homeScore == state.awayScore -> 4
            else -> -12
        }
        val motm = homeXi.maxByOrNull { it.overall }?.name ?: "Squad Captain"
        val events = state.commentary.toMutableList()
        if (events.none { it.type == MatchEventType.FULL_TIME }) {
            events.add(0, MatchCommentaryEvent(90, "FULL TIME! Final score ${state.homeScore} – ${state.awayScore} (+${coins} coins).", MatchEventType.FULL_TIME))
        }
        return state.copy(
            phase = MatchPhase.FULL_TIME,
            minute = 90,
            activeHighlight = null,
            bannerText = null,
            coinsEarned = coins,
            ratingDelta = delta,
            manOfTheMatch = motm,
            commentary = events.take(24)
        )
    }

    fun instantSimulate(
        initial: LiveMatchState,
        homeXi: List<ChampionshipPlayer>,
        homeFormation: TacticalFormation,
        rng: Random = Random.Default
    ): LiveMatchState {
        var current = initial
        while (current.minute < 90 && current.phase != MatchPhase.FULL_TIME) {
            current = stepMatchMinute(current, homeXi, homeFormation, rng)
            if (current.phase == MatchPhase.HIGHLIGHT_CHOICE) {
                val bestOption = current.activeHighlight?.options?.maxByOrNull { it.successChancePct }
                if (bestOption != null) {
                    current = resolveHighlight(current, bestOption, rng)
                }
            }
            if (current.phase == MatchPhase.GOAL_BANNER) {
                current = current.copy(phase = MatchPhase.LIVE, bannerText = null)
            }
        }
        return finalizeMatch(current, homeXi)
    }
}
