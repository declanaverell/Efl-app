package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.MatchRecord
import com.example.data.model.OwnedCard
import com.example.data.model.UserProfile
import com.example.ui.components.CardDetailBottomSheet
import com.example.ui.components.CoinPill
import com.example.ui.components.CollectiblePlayerCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MatchCoral
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumSurfaceHigh
import com.example.ui.theme.StadiumVoid

@Composable
fun HomeScreen(
    profile: UserProfile?,
    cards: List<OwnedCard>,
    matches: List<MatchRecord>,
    teamOverall: Int,
    onNavigatePacks: () -> Unit,
    onNavigateSquad: () -> Unit,
    onNavigateMatch: () -> Unit,
    onNavigateMarket: () -> Unit,
    onNavigateRankings: () -> Unit,
    onSignOut: () -> Unit
) {
    val lankshear = remember { ChampionshipCatalog.byId.getValue("will_lankshear") }
    val topPlayers = remember { ChampionshipCatalog.basePlayers.sortedByDescending { it.overall }.take(8) }
    val mythicCards = remember { ChampionshipCatalog.oneOfOnePlayers }
    var inspectedPlayer by remember { mutableStateOf<ChampionshipPlayer?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StadiumVoid),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Club Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.clubName?.uppercase() ?: "CHAMP XI FC",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        color = ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "OVR $teamOverall · ${profile?.formation ?: "4-3-3"} · ${cards.size} Cards",
                        style = MaterialTheme.typography.labelMedium,
                        color = PitchEmerald
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CoinPill(profile?.coins ?: 0L)
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = SlateMuted
                        )
                    }
                }
            }
        }

        // Hero Banner: Will Lankshear 92 Spotlight
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.5.dp, FloodlightGold.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .clickable { inspectedPlayer = lankshear }
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_auth_hero_1797923977467),
                    contentDescription = "Championship stadium night",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    StadiumVoid.copy(alpha = 0.94f),
                                    StadiumVoid.copy(alpha = 0.78f),
                                    StadiumVoid.copy(alpha = 0.55f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(FloodlightGold.copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "HIGHEST RATED · 92 OVR",
                                style = MaterialTheme.typography.labelSmall,
                                color = FloodlightGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "WILL\nLANKSHEAR",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            lineHeight = 32.sp,
                            color = ChalkWhite
                        )
                        Text(
                            text = "Middlesbrough · 16 Goals in 18\nGolden Boot Leader",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    CollectiblePlayerCard(
                        player = lankshear,
                        compact = true,
                        modifier = Modifier.width(114.dp)
                    )
                }
            }
        }

        // Club Stats Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClubStatBox("RECORD", "${profile?.wins ?: 0}-${profile?.draws ?: 0}-${profile?.losses ?: 0}", PitchEmerald, Modifier.weight(1f))
                ClubStatBox("RATING", "${profile?.rating ?: 1000}", FloodlightGold, Modifier.weight(1f))
                ClubStatBox("DECK", "${profile?.deckCardIds?.size ?: 0}/23", PitchCyan, Modifier.weight(1f))
                ClubStatBox("PACKS", "${profile?.packsOpened ?: 0}", ChalkWhite, Modifier.weight(1f))
            }
        }

        // Primary Action Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile(
                        title = "Play 2D Match",
                        subtitle = "Live highlights & tactics",
                        icon = Icons.Rounded.PlayArrow,
                        accent = PitchEmerald,
                        onClick = onNavigateMatch,
                        modifier = Modifier.weight(1f).testTag("home_play_match_tile")
                    )
                    ActionTile(
                        title = "Open Packs",
                        subtitle = "Pull Icon Holo stars",
                        icon = Icons.Rounded.AutoAwesome,
                        accent = FloodlightGold,
                        onClick = onNavigatePacks,
                        modifier = Modifier.weight(1f).testTag("home_open_packs_tile")
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile(
                        title = "Draft 23 & XI",
                        subtitle = "Swap & set formation",
                        icon = Icons.Rounded.Groups,
                        accent = PitchCyan,
                        onClick = onNavigateSquad,
                        modifier = Modifier.weight(1f).testTag("home_squad_tile")
                    )
                    ActionTile(
                        title = "Transfer Market",
                        subtitle = "Buy, sell & claim trades",
                        icon = Icons.Rounded.Storefront,
                        accent = Color(0xFFA855F7),
                        onClick = onNavigateMarket,
                        modifier = Modifier.weight(1f).testTag("home_market_tile")
                    )
                }
            }
        }

        // Championship Top Stars Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Top Rated Stars",
                    subtitle = "2026/27 EFL Championship Power Rankings",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StadiumSurfaceHigh,
                            modifier = Modifier.clickable(onClick = onNavigateRankings)
                        ) {
                            Text(
                                text = "ALL →",
                                style = MaterialTheme.typography.labelSmall,
                                color = FloodlightGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(topPlayers, key = { it.id }) { player ->
                        CollectiblePlayerCard(
                            player = player,
                            compact = true,
                            onClick = { inspectedPlayer = player },
                            modifier = Modifier.width(126.dp)
                        )
                    }
                }
            }
        }

        // 1/1 99 OVR Mythic Vault Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "1/1 Mythic Vault · 99 OVR",
                    subtitle = "One-of-one unique cards with dynamic renders",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF2B0820),
                            modifier = Modifier
                                .border(1.dp, Color(0xFFFF2E63).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onNavigatePacks)
                        ) {
                            Text(
                                text = "VAULT →",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFE58F),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(mythicCards, key = { it.id }) { player ->
                        CollectiblePlayerCard(
                            player = player,
                            compact = true,
                            onClick = { inspectedPlayer = player },
                            modifier = Modifier.width(132.dp)
                        )
                    }
                }
            }
        }

        // Recent Results
        if (matches.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Recent Form", subtitle = "Latest head-to-head results")
                    matches.take(4).forEach { m ->
                        val color = when (m.outcome) {
                            "WIN" -> PitchEmerald
                            "LOSS" -> MatchCoral
                            else -> FloodlightGold
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(StadiumSurface)
                                .border(1.dp, StadiumStroke, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(color.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = m.outcome.first().toString(),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = color
                                    )
                                }
                                Column {
                                    Text(
                                        text = "vs ${m.opponentClub}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ChalkWhite
                                    )
                                    Text(
                                        text = "${m.opponentName} · ${m.opponentRating} OVR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMuted
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${m.homeScore} – ${m.awayScore}",
                                    fontFamily = BarlowCondensedFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = ChalkWhite
                                )
                                Text(
                                    text = "+${m.coinsEarned} coins",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp,
                                    color = FloodlightGold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedPlayer?.let { p ->
        CardDetailBottomSheet(player = p, onDismiss = { inspectedPlayer = null })
    }
}

@Composable
private fun ClubStatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(StadiumSurface)
            .border(1.dp, StadiumStroke, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = color
        )
    }
}

@Composable
private fun ActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(StadiumSurface)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
