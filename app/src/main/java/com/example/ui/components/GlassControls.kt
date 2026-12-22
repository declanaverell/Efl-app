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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CardRarity
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StadiumStroke
import com.example.ui.theme.StadiumSurfaceHigh
import com.example.ui.theme.StadiumVoid
import java.text.NumberFormat
import java.util.Locale

fun formatCoins(value: Long): String =
    NumberFormat.getNumberInstance(Locale.US).format(value)

@Composable
fun CoinPill(coins: Long, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(StadiumSurfaceHigh)
            .border(1.dp, FloodlightGold.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.MonetizationOn,
            contentDescription = "Coins",
            tint = FloodlightGold,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = formatCoins(coins),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = FloodlightGold
        )
    }
}

@Composable
fun RarityChip(rarity: CardRarity, modifier: Modifier = Modifier) {
    val accent = rarityAccentColor(rarity)
    val isOneOfOne = rarity == CardRarity.ONE_OF_ONE
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (isOneOfOne) Color(0xFF2B0820) else accent.copy(alpha = 0.16f)
            )
            .border(
                width = if (isOneOfOne) 1.4.dp else 1.dp,
                brush = if (isOneOfOne) Brush.horizontalGradient(
                    listOf(Color(0xFFFF2E63), Color(0xFFFFE58F), Color(0xFF00F5D4))
                ) else Brush.horizontalGradient(listOf(accent.copy(alpha = 0.65f), accent.copy(alpha = 0.65f))),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (isOneOfOne) "★ 1/1" else rarity.badgeLabel,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = if (isOneOfOne) Color(0xFFFFE58F) else accent
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun MetricProgressBar(
    label: String,
    value: Int,
    maxValue: Int = 99,
    barColor: Color = when {
        value >= 95 -> Color(0xFF00F5D4)
        value >= 85 -> FloodlightGold
        value >= 75 -> PitchEmerald
        else -> Color(0xFF38BDF8)
    }
) {
    val fraction = (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = SlateMuted,
            modifier = Modifier.width(38.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(StadiumStroke.copy(alpha = 0.45f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(barColor.copy(alpha = 0.7f), barColor)
                        )
                    )
            )
        }
        Text(
            text = value.toString(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = ChalkWhite,
            modifier = Modifier.width(26.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StadiumSurfaceHigh.copy(alpha = 0.7f))
            .border(1.dp, StadiumStroke, RoundedCornerShape(18.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(StadiumVoid),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(24.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
    }
}
