package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.LiveMatchState
import com.example.data.model.MatchEventType
import com.example.data.model.MatchHighlightOption
import com.example.data.model.MatchPhase
import com.example.data.model.Mentality
import com.example.data.model.OpponentClub
import com.example.data.model.PitchDot
import com.example.data.model.UserProfile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MatchCoral
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumNight
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumSurfaceHigh
import com.example.ui.theme.StadiumVoid
import java.util.Locale

@Composable
fun MatchScreen(
    profile: UserProfile?,
    teamOverall: Int,
    matchState: LiveMatchState?,
    onSelectOpponent: (OpponentClub) -> Unit,
    onKickoff: () -> Unit,
    onToggleSpeed: () -> Unit,
    onSetMentality: (Mentality) -> Unit,
    onChooseHighlight: (MatchHighlightOption) -> Unit,
    onInstantSim: () -> Unit,
    onExitMatch: () -> Unit
) {
    if (matchState == null) {
        OpponentSelectView(
            profile = profile,
            teamOverall = teamOverall,
            onSelectOpponent = onSelectOpponent
        )
    } else {
        BackHandler(onBack = onExitMatch)
        LiveMatchArenaView(
            clubName = profile?.clubName ?: "Champ XI FC",
            teamOverall = teamOverall,
            state = matchState,
            onKickoff = onKickoff,
            onToggleSpeed = onToggleSpeed,
            onSetMentality = onSetMentality,
            onChooseHighlight = onChooseHighlight,
            onInstantSim = onInstantSim,
            onExit = onExitMatch
        )
    }
}

@Composable
private fun OpponentSelectView(
    profile: UserProfile?,
    teamOverall: Int,
    onSelectOpponent: (OpponentClub) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StadiumVoid),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "HEAD-TO-HEAD ARENA",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = ChalkWhite
                )
                Text(
                    text = "${profile?.clubName ?: "Your XI"} ($teamOverall OVR · ${profile?.formation ?: "4-3-3"}) · Pick an opponent",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PitchEmerald
                )
            }
        }

        item {
            SectionHeader(
                title = "2026/27 EFL Fixtures",
                subtitle = "Higher-rated clubs pay bigger transfer coin rewards"
            )
        }

        items(ChampionshipCatalog.opponentClubs, key = { it.id }) { opp ->
            val rewardEst = 420 + (opp.rating - 70).coerceAtLeast(0) * 18
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(StadiumSurface)
                    .border(1.dp, StadiumStroke, RoundedCornerShape(18.dp))
                    .clickable { onSelectOpponent(opp) }
                    .padding(14.dp)
                    .testTag("opponent_${opp.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(opp.primaryColor)
                        .border(2.dp, opp.secondaryColor.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opp.rating.toString(),
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = if (opp.primaryColor == Color(0xFFFDB913) || opp.primaryColor == Color.White) Color.Black else Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = opp.clubName,
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite
                    )
                    Text(
                        text = "Mgr: ${opp.managerName} · ${opp.formationCode} · Star: ${opp.starPlayerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Win bonus ~${rewardEst}+ coins",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        color = FloodlightGold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PitchEmerald.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play ${opp.clubName}", tint = PitchEmerald)
                }
            }
        }
    }
}

@Composable
private fun LiveMatchArenaView(
    clubName: String,
    teamOverall: Int,
    state: LiveMatchState,
    onKickoff: () -> Unit,
    onToggleSpeed: () -> Unit,
    onSetMentality: (Mentality) -> Unit,
    onChooseHighlight: (MatchHighlightOption) -> Unit,
    onInstantSim: () -> Unit,
    onExit: () -> Unit
) {
    val ballAnimX by animateFloatAsState(
        targetValue = state.ballX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "ballX"
    )
    val ballAnimY by animateFloatAsState(
        targetValue = state.ballY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "ballY"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StadiumVoid),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Broadcast Scoreboard Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(StadiumNight)
                    .border(1.dp, StadiumStroke, RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onExit, modifier = Modifier.testTag("match_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = SlateMuted)
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                            Text(
                                text = clubName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = PitchEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$teamOverall OVR",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = SlateMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StadiumSurfaceHigh)
                                .border(1.dp, FloodlightGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${state.homeScore} – ${state.awayScore}",
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                color = ChalkWhite
                            )
                        }
                        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.opponent.clubName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = FloodlightGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.opponent.rating} OVR",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp,
                                color = SlateMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when (state.phase) {
                            MatchPhase.PRE_MATCH -> "PRE-MATCH · READY FOR KICKOFF"
                            MatchPhase.FULL_TIME -> "FULL TIME"
                            else -> "LIVE  ${state.minute}'"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.phase == MatchPhase.LIVE || state.phase == MatchPhase.HIGHLIGHT_CHOICE) PitchCyan else FloodlightGold
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
        }

        // Live 2D Football Manager Pitch
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.92f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, PitchEmerald.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            ) {
                val width = maxWidth
                val height = maxHeight

                Image(
                    painter = painterResource(id = R.drawable.img_pitch_texture_1797923976348),
                    contentDescription = "2D Match Pitch",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Crisp Pitch Markings + Ball & Passing Trail
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pad = 12.dp.toPx()
                    val pw = size.width - pad * 2
                    val ph = size.height - pad * 2
                    val line = Color.White.copy(alpha = 0.62f)
                    val stroke = Stroke(width = 1.6.dp.toPx())

                    // Touchline
                    drawRect(line, topLeft = Offset(pad, pad), size = Size(pw, ph), style = stroke)
                    // Halfway line
                    drawLine(line, Offset(pad, size.height / 2f), Offset(size.width - pad, size.height / 2f), strokeWidth = 1.5.dp.toPx())
                    // Center circle & spot
                    drawCircle(line, radius = pw * 0.14f, center = Offset(size.width / 2f, size.height / 2f), style = stroke)
                    drawCircle(line, radius = 3.dp.toPx(), center = Offset(size.width / 2f, size.height / 2f))

                    // Top (Opponent) Penalty Box & Goal
                    val penW = pw * 0.54f
                    val penH = ph * 0.16f
                    val sixW = pw * 0.24f
                    val sixH = ph * 0.06f
                    drawRect(line, Offset((size.width - penW) / 2f, pad), Size(penW, penH), style = stroke)
                    drawRect(line, Offset((size.width - sixW) / 2f, pad), Size(sixW, sixH), style = stroke)
                    drawRect(Color.White.copy(alpha = 0.85f), Offset((size.width - pw * 0.16f) / 2f, 2.dp.toPx()), Size(pw * 0.16f, pad - 2.dp.toPx()), style = stroke)

                    // Bottom (Home) Penalty Box & Goal
                    drawRect(line, Offset((size.width - penW) / 2f, size.height - pad - penH), Size(penW, penH), style = stroke)
                    drawRect(line, Offset((size.width - sixW) / 2f, size.height - pad - sixH), Size(sixW, sixH), style = stroke)
                    drawRect(Color.White.copy(alpha = 0.85f), Offset((size.width - pw * 0.16f) / 2f, size.height - pad), Size(pw * 0.16f, pad - 2.dp.toPx()), style = stroke)

                    // Dashed Passing Trail
                    val fromPt = Offset(pad + pw * state.prevBallX, pad + ph * (1f - state.prevBallY))
                    val toPt = Offset(pad + pw * ballAnimX, pad + ph * (1f - ballAnimY))
                    drawLine(
                        color = FloodlightGold.copy(alpha = 0.7f),
                        start = fromPt,
                        end = toPt,
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    // Ball glow + crisp white match ball
                    drawCircle(FloodlightGold.copy(alpha = 0.35f), radius = 11.dp.toPx(), center = toPt)
                    drawCircle(Color.White, radius = 5.5.dp.toPx(), center = toPt)
                    drawCircle(Color.Black.copy(alpha = 0.65f), radius = 5.5.dp.toPx(), center = toPt, style = Stroke(1.2.dp.toPx()))
                }

                // Animated Home & Away Player Discs
                (state.awayDots + state.homeDots).forEach { dot ->
                    AnimatedPlayerToken(
                        dot = dot,
                        awayColor = state.opponent.primaryColor,
                        awayBorder = state.opponent.secondaryColor,
                        pitchWidth = width,
                        pitchHeight = height
                    )
                }

                // Animated Goal Banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.phase == MatchPhase.GOAL_BANNER && state.bannerText != null,
                    enter = scaleIn() + fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (state.bannerIsHomeGoal) PitchEmerald else MatchCoral)
                            .border(2.dp, ChalkWhite, RoundedCornerShape(16.dp))
                            .padding(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = state.bannerText.orEmpty(),
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = StadiumVoid,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Interactive Highlight Decision Overlay!
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.phase == MatchPhase.HIGHLIGHT_CHOICE && state.activeHighlight != null,
                    enter = scaleIn() + fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(14.dp)
                ) {
                    state.activeHighlight?.let { hl ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(StadiumVoid.copy(alpha = 0.94f))
                                .border(2.dp, if (hl.isAttacking) FloodlightGold else PitchCyan, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (hl.isAttacking) Icons.Rounded.Bolt else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (hl.isAttacking) FloodlightGold else PitchCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "KEY HIGHLIGHT · ${hl.minute}'",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hl.isAttacking) FloodlightGold else PitchCyan
                                )
                            }
                            Text(
                                text = hl.headline,
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                color = ChalkWhite
                            )
                            hl.options.forEach { option ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(StadiumSurfaceHigh)
                                        .border(1.dp, if (option.isDefensive) PitchCyan.copy(alpha = 0.55f) else FloodlightGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                        .clickable { onChooseHighlight(option) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("highlight_option_${option.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(option.title, style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
                                        Text(option.subtitle, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                    }
                                    Text(
                                        text = "${option.successChancePct}%",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (option.successChancePct >= 60) PitchEmerald else FloodlightGold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Match Controls Bar
        item {
            when (state.phase) {
                MatchPhase.PRE_MATCH -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onKickoff,
                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = StadiumVoid),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("match_kickoff_button")
                        ) {
                            Icon(Icons.Rounded.SportsSoccer, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("KICK OFF", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        }
                        OutlinedButton(
                            onClick = onInstantSim,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(52.dp).testTag("match_instant_sim_button")
                        ) {
                            Icon(Icons.Rounded.FastForward, contentDescription = "Instant sim")
                            Spacer(Modifier.width(4.dp))
                            Text("Sim")
                        }
                    }
                }
                MatchPhase.FULL_TIME -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(StadiumSurface)
                            .border(1.5.dp, FloodlightGold.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val headline = when {
                            state.homeScore > state.awayScore -> "VICTORY!"
                            state.homeScore == state.awayScore -> "HARD-FOUGHT DRAW"
                            else -> "FULL-TIME DEFEAT"
                        }
                        Text(
                            text = headline,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            color = if (state.homeScore > state.awayScore) PitchEmerald else if (state.homeScore == state.awayScore) FloodlightGold else MatchCoral
                        )
                        Text(
                            text = "MOTM: ${state.manOfTheMatch ?: "Captain"}  ·  +${state.coinsEarned} coins  ·  Rating ${if (state.ratingDelta >= 0) "+" else ""}${state.ratingDelta}",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            color = ChalkWhite,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onExit,
                            colors = ButtonDefaults.buttonColors(containerColor = FloodlightGold, contentColor = StadiumVoid),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("match_finish_button")
                        ) {
                            Text("COLLECT REWARD & RETURN", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Mentality.entries.forEach { m ->
                            FilterChip(
                                selected = state.mentality == m,
                                onClick = { onSetMentality(m) },
                                label = { Text(m.label, fontSize = 11.sp, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PitchEmerald,
                                    selectedLabelColor = StadiumVoid
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedButton(
                            onClick = onToggleSpeed,
                            modifier = Modifier.height(48.dp).testTag("match_speed_button")
                        ) {
                            Text("${state.speedMultiplier}x", fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Live Stats Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StadiumSurface)
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                MiniStat("POSS", "${state.homePossession}% / ${100 - state.homePossession}%")
                MiniStat("SHOTS", "${state.homeShots} – ${state.awayShots}")
                MiniStat("xG", String.format(Locale.US, "%.2f – %.2f", state.homeXg, state.awayXg))
                MiniStat("YC", "${state.homeYellows} – ${state.awayYellows}")
            }
        }

        // Live Match Commentary Feed
        item {
            SectionHeader(title = "Match Commentary")
        }
        items(state.commentary) { evt ->
            val accent = when (evt.type) {
                MatchEventType.GOAL_HOME -> PitchEmerald
                MatchEventType.GOAL_AWAY -> MatchCoral
                MatchEventType.YELLOW -> FloodlightGold
                MatchEventType.TACTIC -> PitchCyan
                else -> SlateMuted
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StadiumSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "${evt.minute}'",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = accent,
                    modifier = Modifier.width(28.dp)
                )
                Text(
                    text = evt.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (evt.type == MatchEventType.GOAL_HOME || evt.type == MatchEventType.GOAL_AWAY) ChalkWhite else SlateMuted
                )
            }
        }
    }
}

@Composable
private fun AnimatedPlayerToken(
    dot: PitchDot,
    awayColor: Color,
    awayBorder: Color,
    pitchWidth: androidx.compose.ui.unit.Dp,
    pitchHeight: androidx.compose.ui.unit.Dp
) {
    val ax by animateFloatAsState(
        targetValue = dot.x,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "dot_x_${dot.id}"
    )
    val ay by animateFloatAsState(
        targetValue = dot.y,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
        label = "dot_y_${dot.id}"
    )

    val fill = if (dot.isHome) PitchEmerald else awayColor
    val ring = if (dot.isHome) ChalkWhite else awayBorder
    val textColor = if (dot.isHome || awayColor == Color(0xFFFDB913) || awayColor == Color.White) StadiumVoid else ChalkWhite

    val px = (pitchWidth * ax) - 11.dp
    val py = (pitchHeight * (1f - ay)) - 11.dp

    Box(
        modifier = Modifier
            .offset(x = px.coerceIn(4.dp, pitchWidth - 26.dp), y = py.coerceIn(4.dp, pitchHeight - 26.dp))
            .size(22.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.4.dp, ring, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = dot.number.toString(),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Text(text = value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ChalkWhite)
    }
}
