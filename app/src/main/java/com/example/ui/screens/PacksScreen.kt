package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.PackDefinition
import com.example.data.model.UserProfile
import com.example.ui.components.CoinPill
import com.example.ui.components.CollectiblePlayerCard
import com.example.ui.components.RarityChip
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatCoins
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumVoid
import com.example.ui.viewmodel.PackRevealState

@Composable
fun PacksScreen(
    profile: UserProfile?,
    isBusy: Boolean,
    packReveal: PackRevealState?,
    onOpenPack: (String) -> Unit,
    onRevealNext: () -> Unit,
    onRevealAll: () -> Unit,
    onDismissReveal: () -> Unit
) {
    val coins = profile?.coins ?: 0L

    Box(modifier = Modifier.fillMaxSize().background(StadiumVoid)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PACK VAULT",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            color = ChalkWhite
                        )
                        Text(
                            text = "${profile?.packsOpened ?: 0} opened · Chase 99 OVR 1/1 & Will Lankshear (92)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                    CoinPill(coins)
                }
            }

            items(ChampionshipCatalog.packs, key = { it.id }) { pack ->
                PackStoreCard(
                    pack = pack,
                    canAfford = coins >= pack.costCoins && !isBusy,
                    onOpen = { onOpenPack(pack.id) }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Featured Walkouts", subtitle = "99 OVR 1/1 uniques & highest rated Championship stars")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val showcase = ChampionshipCatalog.oneOfOnePlayers.take(4) +
                            ChampionshipCatalog.basePlayers.sortedByDescending { it.overall }.take(4)
                        items(showcase, key = { it.id }) { player ->
                            CollectiblePlayerCard(
                                player = player,
                                compact = true,
                                modifier = Modifier.width(120.dp)
                            )
                        }
                    }
                }
            }
        }

        // Dramatic Animated Pack Opening & Holographic Card Reveal Overlay
        if (packReveal != null) {
            PackRevealOverlay(
                state = packReveal,
                onRevealNext = onRevealNext,
                onRevealAll = onRevealAll,
                onDismiss = onDismissReveal
            )
        }
    }
}

@Composable
private fun PackStoreCard(
    pack: PackDefinition,
    canAfford: Boolean,
    onOpen: () -> Unit
) {
    val accent = when {
        pack.isOneOfOnePack -> Color(0xFFFF2E63)
        pack.isMythic -> FloodlightGold
        pack.id == "pro_emerald" -> PitchEmerald
        else -> PitchCyan
    }
    val packRes = if (pack.isMythic) R.drawable.img_pack_mythic_1797923976887 else R.drawable.img_pack_pro_soccer_1797923992298

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(StadiumSurface, if (pack.isMythic) Color(0xFF231736) else Color(0xFF0E2522))
                )
            )
            .border(1.4.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Image(
            painter = painterResource(id = packRes),
            contentDescription = pack.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(96.dp)
                .height(132.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pack.isMythic) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FloodlightGold, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = pack.title.uppercase(),
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = ChalkWhite
                )
            }
            Text(
                text = pack.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${pack.cardCount} CARDS · ${pack.guaranteeLabel}",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onOpen,
                enabled = canAfford,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = StadiumVoid
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_pack_${pack.id}")
            ) {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "OPEN · ${formatCoins(pack.costCoins.toLong())}",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
    }
}

@Composable
private fun PackRevealOverlay(
    state: PackRevealState,
    onRevealNext: () -> Unit,
    onRevealAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pack_rip")
    val shake by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(90), RepeatMode.Reverse),
        label = "shake"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "pulse"
    )

    val activeIndex = (state.revealedCount - 1).coerceIn(0, (state.cards.size - 1).coerceAtLeast(0))
    val spotlight = if (!state.isRipping) state.cards.getOrNull(activeIndex) else null
    val isOneOfOneWalkout = spotlight?.isOneOfOne == true || (state.isRipping && state.isOneOfOnePack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        when {
                            isOneOfOneWalkout -> Color(0xFFFF2E63).copy(alpha = 0.50f)
                            state.isMythic -> PrismViolet.copy(alpha = 0.42f)
                            else -> PitchEmerald.copy(alpha = 0.35f)
                        },
                        StadiumVoid.copy(alpha = 0.97f),
                        StadiumVoid
                    )
                )
            )
            .clickable(enabled = false) {}
            .padding(20.dp)
    ) {
        if (!state.isRipping) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).testTag("close_pack_reveal_button")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close reveal", tint = ChalkWhite)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = when {
                    state.isRipping -> "RIPPING ${state.packTitle.uppercase()}..."
                    spotlight?.isOneOfOne == true -> "★ 1 OF 1 · 99 OVR WALKOUT ★"
                    else -> state.packTitle.uppercase()
                },
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (spotlight?.isOneOfOne == true) 30.sp else 32.sp,
                color = when {
                    spotlight?.isOneOfOne == true -> Color(0xFFFFE58F)
                    state.isMythic -> FloodlightGold
                    else -> PitchEmerald
                },
                textAlign = TextAlign.Center
            )

            if (state.isRipping) {
                Image(
                    painter = painterResource(
                        id = if (state.isMythic) R.drawable.img_pack_mythic_1797923976887 else R.drawable.img_pack_pro_soccer_1797923992298
                    ),
                    contentDescription = "Opening pack",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(190.dp)
                        .height(260.dp)
                        .scale(pulse)
                        .rotate(shake)
                        .clip(RoundedCornerShape(18.dp))
                        .border(2.dp, if (state.isOneOfOnePack) Color(0xFFFF2E63) else FloodlightGold, RoundedCornerShape(18.dp))
                )
                Text(
                    text = if (state.isOneOfOnePack) "Scanning for 1/1 99 OVR uniques..." else "Scanning EFL Championship stars...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
            } else {
                if (spotlight != null) {
                    RarityChip(spotlight.rarity)
                    AnimatedVisibility(
                        visible = true,
                        enter = scaleIn(spring()) + fadeIn()
                    ) {
                        CollectiblePlayerCard(
                            player = spotlight,
                            modifier = Modifier.width(if (spotlight.isOneOfOne) 230.dp else 214.dp)
                        )
                    }
                    Text(
                        text = spotlight.seasonStats.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (spotlight.isOneOfOne) Color(0xFF00F5D4) else ChalkWhite,
                        textAlign = TextAlign.Center
                    )
                }

                // Thumbnail strip of revealed cards
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    itemsIndexed(state.cards) { idx, card ->
                        if (idx < state.revealedCount) {
                            CollectiblePlayerCard(
                                player = card,
                                compact = true,
                                isSelected = idx == activeIndex,
                                modifier = Modifier.width(74.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(107.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StadiumSurface)
                                    .border(1.dp, StadiumStroke, RoundedCornerShape(10.dp))
                                    .clickable { onRevealNext() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("?", fontFamily = BarlowCondensedFamily, fontSize = 28.sp, color = FloodlightGold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.revealedCount < state.cards.size) {
                        OutlinedButton(
                            onClick = onRevealAll,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Reveal All")
                        }
                        Button(
                            onClick = onRevealNext,
                            colors = ButtonDefaults.buttonColors(containerColor = FloodlightGold, contentColor = StadiumVoid),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("reveal_next_card_button")
                        ) {
                            Text("Next Card (${state.revealedCount}/${state.cards.size})", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = StadiumVoid),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("collect_cards_button")
                        ) {
                            Text(
                                text = "ADDED TO CLUB · DONE",
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
