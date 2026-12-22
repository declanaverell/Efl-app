package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.OwnedCard
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MatchCoral
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumNight
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurfaceHigh
import com.example.ui.theme.StadiumVoid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailBottomSheet(
    player: ChampionshipPlayer,
    ownedCard: OwnedCard? = null,
    inDeck: Boolean = false,
    inXi: Boolean = false,
    onDismiss: () -> Unit,
    onToggleDeck: (() -> Unit)? = null,
    onToggleXi: (() -> Unit)? = null,
    onQuickSell: ((Int) -> Unit)? = null,
    onListOnMarket: ((Int) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val quickSellVal = (player.baseValue * 0.45).toInt().coerceAtLeast(120)
    var priceText by remember(player.id) { mutableStateOf(player.baseValue.toString()) }
    var showSellForm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StadiumNight,
        contentColor = ChalkWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CollectiblePlayerCard(
                    player = player,
                    isListed = ownedCard?.listed == true,
                    inXi = inXi,
                    modifier = Modifier.width(136.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RarityChip(player.rarity)
                        if (player.isOneOfOne) {
                            Text(
                                text = "SERIAL ${player.serialLabel ?: "1/1"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = com.example.ui.theme.RarityOneOfOneAqua,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ChalkWhite
                    )
                    Text(
                        text = "${player.club} · ${player.position} · #${player.shirtNumber} · ${player.nationality}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StadiumSurfaceHigh)
                            .border(
                                1.dp,
                                if (player.isOneOfOne) com.example.ui.theme.RarityOneOfOneCrimson.copy(alpha = 0.7f) else StadiumStroke,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (player.isOneOfOne) "1/1 MYTHIC · 99 OVR UNIQUE" else "2026/27 REAL-WORLD FORM",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (player.isOneOfOne) com.example.ui.theme.RarityOneOfOneAccent else FloodlightGold
                            )
                            Text(
                                text = player.seasonStats.note,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ChalkWhite
                            )
                            val statSummary = if (player.positionGroup.name == "GK") {
                                "${player.seasonStats.appearances} Apps · ${player.seasonStats.cleanSheets} CS · ${player.seasonStats.avgRating} Avg"
                            } else {
                                "${player.seasonStats.appearances} Apps · ${player.seasonStats.goals}G ${player.seasonStats.assists}A · ${player.seasonStats.avgRating} Avg"
                            }
                            Text(
                                text = statSummary,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = PitchEmerald
                            )
                        }
                    }
                }
            }

            // Full Metric Bars
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StadiumSurfaceHigh)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricProgressBar("PAC", player.pace)
                MetricProgressBar("SHO", player.shooting)
                MetricProgressBar("PAS", player.passing)
                MetricProgressBar("DRI", player.dribbling)
                MetricProgressBar("DEF", player.defending)
                MetricProgressBar("PHY", player.physical)
            }

            // Ownership actions
            if (ownedCard != null && !ownedCard.listed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onToggleDeck != null) {
                        OutlinedButton(
                            onClick = { onToggleDeck(); onDismiss() },
                            modifier = Modifier.weight(1f).testTag("card_toggle_deck_button")
                        ) {
                            Icon(
                                if (inDeck) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                contentDescription = null,
                                tint = if (inDeck) PitchEmerald else ChalkWhite
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (inDeck) "In Deck" else "+ Deck")
                        }
                    }
                    if (onToggleXi != null) {
                        Button(
                            onClick = { onToggleXi(); onDismiss() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (inXi) StadiumSurfaceHigh else PitchEmerald,
                                contentColor = if (inXi) ChalkWhite else StadiumVoid
                            ),
                            modifier = Modifier.weight(1f).testTag("card_toggle_xi_button")
                        ) {
                            Text(if (inXi) "Bench XI" else "Start in XI", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (showSellForm) {
                    val parsedPrice = priceText.toIntOrNull()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StadiumSurfaceHigh)
                            .border(1.dp, FloodlightGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LIST ON TRANSFER MARKET (100 – 500,000 coins)",
                            style = MaterialTheme.typography.labelSmall,
                            color = FloodlightGold
                        )
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { input -> priceText = input.filter { it.isDigit() }.take(6) },
                            label = { Text("Buy-now price") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("list_price_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showSellForm = false }, modifier = Modifier.weight(1f)) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    if (parsedPrice != null && parsedPrice in 100..500_000) {
                                        onListOnMarket?.invoke(parsedPrice)
                                        onDismiss()
                                    }
                                },
                                enabled = parsedPrice != null && parsedPrice in 100..500_000,
                                modifier = Modifier.weight(1f).testTag("confirm_list_button")
                            ) {
                                Text("Post Listing")
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (onListOnMarket != null) {
                            OutlinedButton(
                                onClick = { showSellForm = true },
                                modifier = Modifier.weight(1f).testTag("open_list_form_button")
                            ) {
                                Icon(Icons.Rounded.Sell, contentDescription = null, tint = FloodlightGold)
                                Spacer(Modifier.width(6.dp))
                                Text("List Trade", color = FloodlightGold)
                            }
                        }
                        if (onQuickSell != null) {
                            OutlinedButton(
                                onClick = { onQuickSell(quickSellVal); onDismiss() },
                                modifier = Modifier.weight(1f).testTag("quick_sell_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MatchCoral)
                                Spacer(Modifier.width(4.dp))
                                Text("Sell +${formatCoins(quickSellVal.toLong())}", color = MatchCoral)
                            }
                        }
                    }
                }
            } else if (ownedCard?.listed == true) {
                Text(
                    text = "Currently listed on the Transfer Market. Manage it in the Market tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FloodlightGold
                )
            }
        }
    }
}
