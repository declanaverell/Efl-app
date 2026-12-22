package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.OwnedCard
import com.example.data.model.PositionGroup
import com.example.data.model.TacticalFormation
import com.example.data.model.UserProfile
import com.example.ui.components.CardDetailBottomSheet
import com.example.ui.components.CollectiblePlayerCard
import com.example.ui.components.RealPlayerPortrait
import com.example.ui.components.SectionHeader
import com.example.ui.components.rarityAccentColor
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumVoid

@Composable
fun SquadScreen(
    profile: UserProfile?,
    cards: List<OwnedCard>,
    teamOverall: Int,
    onSetFormation: (String) -> Unit,
    onAutoPick: () -> Unit,
    onToggleDeck: (OwnedCard) -> Unit,
    onToggleXi: (OwnedCard) -> Unit,
    onSwapXi: (String, String) -> Unit,
    onQuickSell: (OwnedCard, Int) -> Unit,
    onListOnMarket: (OwnedCard, Int) -> Unit,
    onPlayMatch: () -> Unit
) {
    val formation = TacticalFormation.fromCode(profile?.formation)
    val cardById = remember(cards) { cards.associateBy { it.id } }
    val xiCards = remember(profile, cardById) {
        profile?.startingXiIds.orEmpty().mapNotNull { cardById[it] }
    }
    val deckIds = remember(profile) { profile?.deckCardIds.orEmpty().toSet() }
    val xiIds = remember(profile) { profile?.startingXiIds.orEmpty().toSet() }

    var selectedPosFilter by remember { mutableStateOf<PositionGroup?>(null) }
    var swapSlotCardId by remember { mutableStateOf<String?>(null) }
    var inspectedCard by remember { mutableStateOf<OwnedCard?>(null) }

    val filteredCards = remember(cards, selectedPosFilter) {
        cards.filter { owned ->
            val p = ChampionshipCatalog.byId[owned.playerId] ?: return@filter false
            selectedPosFilter == null || p.positionGroup == selectedPosFilter
        }.sortedWith(
            compareByDescending<OwnedCard> { it.id in xiIds }
                .thenByDescending { it.id in deckIds }
                .thenByDescending { it.overall }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StadiumVoid),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SQUAD & 23-DECK",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        color = ChalkWhite
                    )
                    Text(
                        text = "XI ${xiIds.size}/11 · Deck ${deckIds.size}/23 · Team OVR $teamOverall",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = PitchEmerald
                    )
                }
                OutlinedButton(
                    onClick = onAutoPick,
                    modifier = Modifier.height(48.dp).testTag("auto_pick_xi_button")
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = FloodlightGold)
                    Spacer(Modifier.width(4.dp))
                    Text("Best XI", color = FloodlightGold)
                }
            }
        }

        // Formation selector pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TacticalFormation.entries, key = { it.code }) { f ->
                    FilterChip(
                        selected = f.code == formation.code,
                        onClick = { onSetFormation(f.code) },
                        label = {
                            Text(
                                text = f.code,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FloodlightGold,
                            selectedLabelColor = StadiumVoid
                        )
                    )
                }
            }
        }

        // Interactive Starting XI Pitch
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, PitchEmerald.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            ) {
                val width = maxWidth
                val height = maxHeight

                Image(
                    painter = painterResource(id = R.drawable.img_pitch_texture_1797923976348),
                    contentDescription = "Tactical pitch",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Crisp minimal pitch lines overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.Center)
                        .background(Color.White.copy(alpha = 0.4f))
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.Center)
                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                )

                formation.slots.forEachIndexed { idx, slot ->
                    val owned = xiCards.getOrNull(idx)
                    val player = owned?.let { ChampionshipCatalog.byId[it.playerId] }
                    val isSelectedForSwap = owned != null && owned.id == swapSlotCardId
                    val px = width * slot.x - 32.dp
                    val py = height * (1f - slot.y) - 28.dp

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset(x = px.coerceIn(4.dp, width - 68.dp), y = py.coerceIn(4.dp, height - 64.dp))
                            .width(64.dp)
                            .clickable {
                                if (owned != null) {
                                    if (swapSlotCardId == null) {
                                        swapSlotCardId = owned.id
                                    } else if (swapSlotCardId == owned.id) {
                                        inspectedCard = owned
                                        swapSlotCardId = null
                                    } else {
                                        onSwapXi(swapSlotCardId!!, owned.id)
                                        swapSlotCardId = null
                                    }
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (player != null) StadiumVoid.copy(alpha = 0.85f)
                                        else StadiumVoid.copy(alpha = 0.45f)
                                    )
                                    .border(
                                        width = if (isSelectedForSwap) 2.5.dp else 1.6.dp,
                                        color = if (isSelectedForSwap) PitchCyan
                                        else if (player != null) rarityAccentColor(player.rarity)
                                        else Color.White.copy(alpha = 0.4f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (player != null) {
                                    RealPlayerPortrait(
                                        player = player,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = slot.role,
                                        fontFamily = BarlowCondensedFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = SlateMuted
                                    )
                                }
                            }
                            if (player != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(StadiumVoid.copy(alpha = 0.95f))
                                        .border(0.8.dp, rarityAccentColor(player.rarity), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 3.dp, vertical = 0.5.dp)
                                ) {
                                    Text(
                                        text = player.overall.toString(),
                                        fontFamily = BarlowCondensedFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = ChalkWhite
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(StadiumVoid.copy(alpha = 0.85f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = player?.shortName ?: slot.role,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 8.sp,
                                color = if (isSelectedForSwap) PitchCyan else ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (swapSlotCardId != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PitchCyan.copy(alpha = 0.14f))
                        .border(1.dp, PitchCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tap another starter or binder card to swap in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PitchCyan,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "CLEAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite,
                        modifier = Modifier
                            .clickable { swapSlotCardId = null }
                            .padding(8.dp)
                    )
                }
            }
        }

        item {
            Button(
                onClick = onPlayMatch,
                colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = StadiumVoid),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("squad_kickoff_button")
            ) {
                Icon(Icons.Rounded.SportsSoccer, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "TAKE THIS XI INTO 2D MATCH",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }

        // Club Binder Header + Position Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Club Card Binder",
                    subtitle = "${cards.size} collected · Tap a card to inspect, draft, or trade"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedPosFilter == null,
                            onClick = { selectedPosFilter = null },
                            label = { Text("ALL") }
                        )
                    }
                    items(PositionGroup.entries) { pg ->
                        FilterChip(
                            selected = selectedPosFilter == pg,
                            onClick = { selectedPosFilter = if (selectedPosFilter == pg) null else pg },
                            label = { Text(pg.label) }
                        )
                    }
                }
            }
        }

        // 3-Column Card Grid rows inside LazyColumn
        items(filteredCards.chunked(3)) { rowCards ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowCards.forEach { owned ->
                    val player = ChampionshipCatalog.byId[owned.playerId]
                    if (player != null) {
                        CollectiblePlayerCard(
                            player = player,
                            compact = true,
                            isSelected = owned.id == swapSlotCardId,
                            isListed = owned.listed,
                            inXi = owned.id in xiIds,
                            badgeText = if (owned.id in deckIds && owned.id !in xiIds) "23" else null,
                            onClick = {
                                if (swapSlotCardId != null && !owned.listed) {
                                    onSwapXi(swapSlotCardId!!, owned.id)
                                    swapSlotCardId = null
                                } else {
                                    inspectedCard = owned
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                repeat(3 - rowCards.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    inspectedCard?.let { owned ->
        val player = ChampionshipCatalog.byId[owned.playerId]
        if (player != null) {
            CardDetailBottomSheet(
                player = player,
                ownedCard = owned,
                inDeck = owned.id in deckIds,
                inXi = owned.id in xiIds,
                onDismiss = { inspectedCard = null },
                onToggleDeck = { onToggleDeck(owned) },
                onToggleXi = { onToggleXi(owned) },
                onQuickSell = { valAmt -> onQuickSell(owned, valAmt) },
                onListOnMarket = { price -> onListOnMarket(owned, price) }
            )
        }
    }
}
