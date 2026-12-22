package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.UserProfile
import com.example.data.repository.ChampionshipRosterSync
import com.example.ui.components.CardDetailBottomSheet
import com.example.ui.components.RarityChip
import com.example.ui.components.RealPlayerPortrait
import com.example.ui.components.rarityAccentColor
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.RarityOneOfOneAccent
import com.example.ui.theme.RarityOneOfOneAqua
import com.example.ui.theme.RarityOneOfOneCrimson
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumSurfaceHigh
import com.example.ui.theme.StadiumVoid
import kotlinx.coroutines.launch

private enum class RankSort(val label: String, val metric: (ChampionshipPlayer) -> Int) {
    OVR("OVR", { it.overall }),
    GOALS("Goals", { it.seasonStats.goals }),
    ASSISTS("Assists", { it.seasonStats.assists }),
    PAC("PAC", { it.pace }),
    SHO("SHO", { it.shooting }),
    PAS("PAS", { it.passing }),
    DRI("DRI", { it.dribbling }),
    DEF("DEF", { it.defending }),
    PHY("PHY", { it.physical })
}

private data class TableRow(
    val club: String,
    val played: Int,
    val gd: Int,
    val pts: Int,
    val isUserClub: Boolean
)

@Composable
fun RankingsScreen(profile: UserProfile?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rosterVersion by ChampionshipCatalog.rosterVersion.collectAsStateWithLifecycle()
    val syncState by ChampionshipRosterSync.syncState.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) } // 0=All Registered, 1=1/1 (99), 2=League Table
    var sortBy by remember { mutableStateOf(RankSort.OVR) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedClubCode by remember { mutableStateOf<String?>(null) }
    var inspectedPlayer by remember { mutableStateOf<ChampionshipPlayer?>(null) }

    val allClubs = remember(rosterVersion) {
        ChampionshipCatalog.allRegisteredBasePlayers
            .map { it.clubCode to it.club }
            .distinctBy { it.first }
            .sortedBy { it.first }
    }

    val filteredPlayers = remember(rosterVersion, tab, sortBy, searchQuery, selectedClubCode) {
        val pool = if (tab == 1) ChampionshipCatalog.oneOfOnePlayers else ChampionshipCatalog.allRegisteredBasePlayers
        val q = searchQuery.trim().lowercase()
        pool.filter { p ->
            val clubOk = selectedClubCode == null || p.clubCode == selectedClubCode || tab == 1
            val searchOk = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.club.lowercase().contains(q) ||
                p.position.lowercase().contains(q)
            clubOk && searchOk
        }.sortedWith(
            compareByDescending<ChampionshipPlayer> { sortBy.metric(it) }
                .thenByDescending { it.overall }
                .thenBy { it.name }
        )
    }

    val leagueTable = remember(profile) {
        val base = ChampionshipCatalog.opponentClubs.map {
            TableRow(it.clubName, it.played, it.goalDiff, it.leaguePoints, false)
        }
        val userRow = TableRow(
            club = "${profile?.clubName ?: "Champ XI FC"} (You)",
            played = profile?.matchesPlayed ?: 0,
            gd = profile?.goalDifference ?: 0,
            pts = profile?.points ?: 0,
            isUserClub = true
        )
        (base + userRow).sortedWith(compareByDescending<TableRow> { it.pts }.thenByDescending { it.gd })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StadiumVoid),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "CHAMPIONSHIP REGISTRY",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    color = ChalkWhite
                )
                Text(
                    text = "Will Lankshear leads base ratings (92) · 6× 99 OVR 1/1 uniques",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FloodlightGold
                )
            }
        }

        // Live full-league sync pill
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StadiumSurface)
                    .border(1.dp, StadiumStroke, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (syncState.isSyncing) {
                            "SYNCING CLUBS ${syncState.syncedClubCount}/${syncState.totalClubCount}..."
                        } else {
                            "${ChampionshipCatalog.allRegisteredBasePlayers.size} REGISTERED PLAYERS · ${allClubs.size} CLUBS"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (syncState.isSyncing) PitchCyan else PitchEmerald
                    )
                    Text(
                        text = syncState.lastError ?: "Every first-team squad synced with background-free portraits",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (syncState.isSyncing) {
                    CircularProgressIndicator(
                        color = PitchCyan,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StadiumSurfaceHigh,
                        modifier = Modifier
                            .clickable {
                                scope.launch { ChampionshipRosterSync.syncAllClubs(context, force = true) }
                            }
                            .testTag("sync_full_league_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Sync league", tint = FloodlightGold, modifier = Modifier.size(14.dp))
                            Text("Sync", fontSize = 11.sp, color = FloodlightGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text("Players (${ChampionshipCatalog.allRegisteredBasePlayers.size})", maxLines = 1, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FloodlightGold,
                        selectedLabelColor = StadiumVoid
                    ),
                    modifier = Modifier.weight(1.1f)
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("1/1 (99)", maxLines = 1, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RarityOneOfOneCrimson,
                        selectedLabelColor = ChalkWhite
                    ),
                    modifier = Modifier.weight(0.8f)
                )
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text("Table", maxLines = 1, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PitchEmerald,
                        selectedLabelColor = StadiumVoid
                    ),
                    modifier = Modifier.weight(0.7f)
                )
            }
        }

        if (tab != 2) {
            if (tab == 0) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search any Championship player, club, or pos...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SlateMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FloodlightGold,
                            unfocusedBorderColor = StadiumStroke,
                            focusedContainerColor = StadiumSurface,
                            unfocusedContainerColor = StadiumSurface,
                            focusedTextColor = ChalkWhite,
                            unfocusedTextColor = ChalkWhite
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("rankings_search_input")
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedClubCode == null,
                                onClick = { selectedClubCode = null },
                                label = { Text("ALL", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp) }
                            )
                        }
                        items(allClubs, key = { it.first }) { (code, _) ->
                            FilterChip(
                                selected = selectedClubCode == code,
                                onClick = { selectedClubCode = if (selectedClubCode == code) null else code },
                                label = { Text(code, fontFamily = JetBrainsMonoFamily, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FloodlightGold,
                                    selectedLabelColor = StadiumVoid
                                )
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(RankSort.entries) { _, s ->
                        FilterChip(
                            selected = sortBy == s,
                            onClick = { sortBy = s },
                            label = {
                                Text(
                                    text = s.label,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PitchCyan,
                                selectedLabelColor = StadiumVoid
                            )
                        )
                    }
                }
            }

            itemsIndexed(filteredPlayers, key = { _, p -> p.id }) { idx, player ->
                val accent = rarityAccentColor(player.rarity)
                val metricVal = sortBy.metric(player)
                val isOneOfOne = player.isOneOfOne
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            when {
                                isOneOfOne -> Color(0xFF1F0722)
                                idx == 0 && sortBy == RankSort.OVR -> StadiumSurfaceHigh
                                else -> StadiumSurface
                            }
                        )
                        .border(
                            width = if (isOneOfOne || (idx == 0 && sortBy == RankSort.OVR)) 1.5.dp else 1.dp,
                            color = when {
                                isOneOfOne -> RarityOneOfOneCrimson.copy(alpha = 0.85f)
                                idx == 0 && sortBy == RankSort.OVR -> FloodlightGold.copy(alpha = 0.7f)
                                else -> StadiumStroke
                            },
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { inspectedPlayer = player }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "#${idx + 1}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isOneOfOne) RarityOneOfOneAqua else if (idx < 3) FloodlightGold else SlateMuted,
                        modifier = Modifier.width(34.dp)
                    )
                    // Background-free player & kit cutout avatar
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, accent, CircleShape)
                            .background(Color.Transparent)
                    ) {
                        RealPlayerPortrait(player = player, modifier = Modifier.fillMaxSize())
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = player.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isOneOfOne) RarityOneOfOneAccent else ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            RarityChip(player.rarity)
                        }
                        Text(
                            text = "${player.club} · ${player.position} · #${player.shirtNumber} · ${player.nationality}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = metricVal.toString(),
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            color = if (isOneOfOne) RarityOneOfOneAccent else if (idx == 0) FloodlightGold else ChalkWhite
                        )
                        Text(
                            text = sortBy.label,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            color = accent
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#", style = MaterialTheme.typography.labelSmall, color = SlateMuted, modifier = Modifier.width(28.dp))
                    Text("CLUB", style = MaterialTheme.typography.labelSmall, color = SlateMuted, modifier = Modifier.weight(1f))
                    Text("P", style = MaterialTheme.typography.labelSmall, color = SlateMuted, modifier = Modifier.width(28.dp))
                    Text("GD", style = MaterialTheme.typography.labelSmall, color = SlateMuted, modifier = Modifier.width(36.dp))
                    Text("PTS", style = MaterialTheme.typography.labelSmall, color = FloodlightGold, modifier = Modifier.width(36.dp))
                }
            }
            itemsIndexed(leagueTable, key = { _, row -> row.club }) { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (row.isUserClub) PitchEmerald.copy(alpha = 0.16f) else StadiumSurface)
                        .border(
                            1.dp,
                            if (row.isUserClub) PitchEmerald else if (idx < 2) FloodlightGold.copy(alpha = 0.45f) else StadiumStroke,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${idx + 1}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (idx < 2) FloodlightGold else if (row.isUserClub) PitchEmerald else SlateMuted,
                        modifier = Modifier.width(28.dp)
                    )
                    Text(
                        text = row.club,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (row.isUserClub) PitchEmerald else ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${row.played}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = SlateMuted,
                        modifier = Modifier.width(28.dp)
                    )
                    Text(
                        text = if (row.gd >= 0) "+${row.gd}" else "${row.gd}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        color = ChalkWhite,
                        modifier = Modifier.width(36.dp)
                    )
                    Text(
                        text = "${row.pts}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = FloodlightGold,
                        modifier = Modifier.width(36.dp)
                    )
                }
            }
        }
    }

    inspectedPlayer?.let { p ->
        CardDetailBottomSheet(player = p, onDismiss = { inspectedPlayer = null })
    }
}
