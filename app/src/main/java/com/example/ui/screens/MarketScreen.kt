package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.FeaturedMarketOffer
import com.example.data.model.MarketListing
import com.example.data.model.OwnedCard
import com.example.data.model.UserProfile
import com.example.ui.components.CardDetailBottomSheet
import com.example.ui.components.CoinPill
import com.example.ui.components.CollectiblePlayerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RarityChip
import com.example.ui.components.formatCoins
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
import com.example.ui.theme.StadiumVoid

@Composable
fun MarketScreen(
    profile: UserProfile?,
    currentUserId: String,
    ownedCards: List<OwnedCard>,
    activeListings: List<MarketListing>,
    myListings: List<MarketListing>,
    isBusy: Boolean,
    onBuyFeatured: (FeaturedMarketOffer) -> Unit,
    onBuyListing: (MarketListing) -> Unit,
    onCancelListing: (MarketListing) -> Unit,
    onClaimListing: (MarketListing) -> Unit,
    onListCard: (OwnedCard, Int) -> Unit,
    onQuickSell: (OwnedCard, Int) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Featured, 1=Live Trades, 2=My Listings & Sell
    var inspectedPlayer by remember { mutableStateOf<ChampionshipPlayer?>(null) }
    var inspectedOwned by remember { mutableStateOf<OwnedCard?>(null) }
    val coins = profile?.coins ?: 0L

    val communityListings = remember(activeListings, currentUserId) {
        activeListings.filter { it.sellerId != currentUserId }
    }
    val sellableCards = remember(ownedCards) {
        ownedCards.filter { !it.listed }.sortedByDescending { it.overall }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StadiumVoid),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TRANSFER MARKET",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        color = ChalkWhite
                    )
                    Text(
                        text = "Sign stars & trade live with other managers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
                CoinPill(coins)
            }
        }

        // Market Sub-Tabs
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("Transfer Desk", "Live (${communityListings.size})", "My Trades (${myListings.size})")
                tabs.forEachIndexed { idx, title ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(title, maxLines = 1, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FloodlightGold,
                            selectedLabelColor = StadiumVoid
                        ),
                        modifier = Modifier.weight(1f).testTag("market_tab_$idx")
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                items(ChampionshipCatalog.featuredOffers, key = { it.offerId }) { offer ->
                    MarketOfferRow(
                        player = offer.player,
                        subtitle = "${offer.tag} · ${offer.sellerLabel}",
                        price = offer.price.toLong(),
                        canBuy = coins >= offer.price && !isBusy,
                        buttonLabel = "SIGN",
                        onInspect = { inspectedPlayer = offer.player; inspectedOwned = null },
                        onAction = { onBuyFeatured(offer) }
                    )
                }
            }
            1 -> {
                if (communityListings.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Storefront,
                            title = "No live player listings yet",
                            subtitle = "List cards in 'My Trades' or sign featured stars from the Transfer Desk."
                        )
                    }
                } else {
                    items(communityListings, key = { it.id }) { listing ->
                        val player = ChampionshipCatalog.byId[listing.playerId]
                        if (player != null) {
                            MarketOfferRow(
                                player = player,
                                subtitle = "Seller: ${listing.sellerName}",
                                price = listing.price,
                                canBuy = coins >= listing.price && !isBusy,
                                buttonLabel = "BUY",
                                onInspect = { inspectedPlayer = player; inspectedOwned = null },
                                onAction = { onBuyListing(listing) }
                            )
                        }
                    }
                }
            }
            else -> {
                if (myListings.isNotEmpty()) {
                    items(myListings, key = { it.id }) { listing ->
                        val player = ChampionshipCatalog.byId[listing.playerId]
                        if (player != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(StadiumSurface)
                                    .border(
                                        1.dp,
                                        when (listing.status) {
                                            "SOLD" -> if (!listing.claimed) PitchEmerald else StadiumStroke
                                            "ACTIVE" -> FloodlightGold.copy(alpha = 0.5f)
                                            else -> StadiumStroke
                                        },
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CollectiblePlayerCard(player = player, compact = true, modifier = Modifier.width(64.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(player.name, style = MaterialTheme.typography.titleMedium, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${formatCoins(listing.price)} coins · ${listing.status}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        color = if (listing.status == "SOLD") PitchEmerald else FloodlightGold
                                    )
                                    if (listing.status == "SOLD" && listing.claimed) {
                                        Text("Coins claimed", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                    }
                                }
                                when {
                                    listing.status == "SOLD" && !listing.claimed -> {
                                        Button(
                                            onClick = { onClaimListing(listing) },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = StadiumVoid),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("CLAIM")
                                        }
                                    }
                                    listing.status == "ACTIVE" -> {
                                        OutlinedButton(
                                            onClick = { onCancelListing(listing) },
                                            enabled = !isBusy,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Cancel", color = MatchCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "TAP A CARD TO LIST FOR TRADE",
                        style = MaterialTheme.typography.labelSmall,
                        color = PitchCyan
                    )
                }

                items(sellableCards.chunked(3)) { rowCards ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        rowCards.forEach { owned ->
                            val player = ChampionshipCatalog.byId[owned.playerId]
                            if (player != null) {
                                CollectiblePlayerCard(
                                    player = player,
                                    compact = true,
                                    onClick = {
                                        inspectedPlayer = player
                                        inspectedOwned = owned
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        repeat(3 - rowCards.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                if (sellableCards.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Sell,
                            title = "No unlisted cards",
                            subtitle = "Open packs in the Vault to collect more players to trade."
                        )
                    }
                }
            }
        }
    }

    inspectedPlayer?.let { player ->
        CardDetailBottomSheet(
            player = player,
            ownedCard = inspectedOwned,
            onDismiss = { inspectedPlayer = null; inspectedOwned = null },
            onQuickSell = if (inspectedOwned != null) { valAmt -> onQuickSell(inspectedOwned!!, valAmt) } else null,
            onListOnMarket = if (inspectedOwned != null) { price -> onListCard(inspectedOwned!!, price) } else null
        )
    }
}

@Composable
private fun MarketOfferRow(
    player: ChampionshipPlayer,
    subtitle: String,
    price: Long,
    canBuy: Boolean,
    buttonLabel: String,
    onInspect: () -> Unit,
    onAction: () -> Unit
) {
    val isOneOfOne = player.isOneOfOne
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isOneOfOne) androidx.compose.ui.graphics.Color(0xFF1A081E) else StadiumSurface)
            .border(
                width = if (isOneOfOne) 1.6.dp else 1.dp,
                color = if (isOneOfOne) com.example.ui.theme.RarityOneOfOneCrimson.copy(alpha = 0.8f) else StadiumStroke,
                shape = RoundedCornerShape(18.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CollectiblePlayerCard(
            player = player,
            compact = true,
            onClick = onInspect,
            modifier = Modifier.width(72.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            RarityChip(player.rarity)
            Text(
                text = player.name,
                style = MaterialTheme.typography.titleMedium,
                color = ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${player.club} · ${player.position} · ${player.overall} OVR",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = PitchCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = FloodlightGold, modifier = Modifier.size(14.dp))
                Text(
                    text = formatCoins(price),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = FloodlightGold
                )
            }
            Button(
                onClick = onAction,
                enabled = canBuy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PitchEmerald, contentColor = StadiumVoid),
                modifier = Modifier.height(48.dp)
            ) {
                Text(buttonLabel, fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
