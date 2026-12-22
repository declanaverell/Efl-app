package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.CardRarity
import com.example.data.model.ChampionshipPlayer
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.RarityOneOfOneAccent
import com.example.ui.theme.RarityOneOfOneAqua
import com.example.ui.theme.RarityOneOfOneCrimson
import com.example.ui.theme.RarityTotwAccent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun toppsSeriesLabel(rarity: CardRarity): String = when (rarity) {
    CardRarity.COMMON -> "BASE"
    CardRarity.SILVER -> "CHROME"
    CardRarity.GOLD -> "GOLD"
    CardRarity.TOTW -> "TOTW INSERT"
    CardRarity.ICON_HOLO -> "ICON WAVE"
    CardRarity.ONE_OF_ONE -> "1/1 SUPERFRACTOR"
}

/**
 * Draws distinctive Topps Kick / Topps Chrome / Finest / SuperFractor card stock & insert
 * artwork directly behind the isolated player cutout.
 */
fun DrawScope.drawToppsCardArtwork(
    player: ChampionshipPlayer,
    shimmerOffset: Float,
    compact: Boolean
) {
    val w = size.width
    val h = size.height
    val primary = player.clubPrimaryColor
    val secondary = if (player.clubSecondaryColor == Color(0xFFFFFFFF)) Color(0xFFE2E8F0) else player.clubSecondaryColor

    when (player.rarity) {
        CardRarity.COMMON -> drawBaseMatchdayCard(w, h, primary, secondary, compact)
        CardRarity.SILVER -> drawChromeRefractorCard(w, h, primary, shimmerOffset, compact)
        CardRarity.GOLD -> drawStadiumGoldCard(w, h, primary, compact)
        CardRarity.TOTW -> drawTotwSurgeInsert(w, h, primary, shimmerOffset, compact)
        CardRarity.ICON_HOLO -> drawIconWaveInsert(w, h, shimmerOffset, compact)
        CardRarity.ONE_OF_ONE -> drawSuperFractorOneOfOne(w, h, shimmerOffset, compact)
    }

    // Subtle crisp inner Topps card border die-cut frame (distinct bevel per tier)
    val inset = if (compact) 3.dp.toPx() else 4.5.dp.toPx()
    val notch = if (compact) 6.dp.toPx() else 9.dp.toPx()
    val framePath = Path().apply {
        moveTo(inset + notch, inset)
        lineTo(w - inset - notch, inset)
        lineTo(w - inset, inset + notch)
        lineTo(w - inset, h - inset - notch)
        lineTo(w - inset - notch, h - inset)
        lineTo(inset + notch, h - inset)
        lineTo(inset, h - inset - notch)
        lineTo(inset, inset + notch)
        close()
    }
    val frameColor = when (player.rarity) {
        CardRarity.COMMON -> Color.White.copy(alpha = 0.28f)
        CardRarity.SILVER -> Color(0xFFF1F5F9).copy(alpha = 0.55f)
        CardRarity.GOLD -> FloodlightGold.copy(alpha = 0.72f)
        CardRarity.TOTW -> RarityTotwAccent.copy(alpha = 0.72f)
        CardRarity.ICON_HOLO -> Color(0xFFF5D0FE).copy(alpha = 0.72f)
        CardRarity.ONE_OF_ONE -> RarityOneOfOneAccent.copy(alpha = 0.88f)
    }
    drawPath(framePath, color = frameColor, style = Stroke(width = if (player.isOneOfOne) 1.6.dp.toPx() else 1.dp.toPx()))
}

/** Topps Kick BASE: Deep stadium-slate + sharp club-color diagonal pennant ribbons & halftone dots */
private fun DrawScope.drawBaseMatchdayCard(
    w: Float,
    h: Float,
    primary: Color,
    secondary: Color,
    compact: Boolean
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1F2A3C), Color(0xFF141C2A), Color(0xFF0E1420))
        )
    )
    // Dynamic angled club primary ribbon slicing behind the player
    val mainRibbon = Path().apply {
        moveTo(w * 0.26f, 0f)
        lineTo(w, 0f)
        lineTo(w, h * 0.42f)
        lineTo(w * 0.10f, h * 0.64f)
        lineTo(0f, h * 0.52f)
        close()
    }
    drawPath(
        path = mainRibbon,
        brush = Brush.linearGradient(
            colors = listOf(primary.copy(alpha = 0.90f), primary.copy(alpha = 0.52f), Color.Transparent),
            start = Offset(w, 0f),
            end = Offset(0f, h * 0.65f)
        )
    )
    // Crisp secondary accent stripe parallel to main ribbon
    val stripe = Path().apply {
        moveTo(w * 0.22f, 0f)
        lineTo(w * 0.27f, 0f)
        lineTo(0f, h * 0.50f)
        lineTo(0f, h * 0.42f)
        close()
    }
    drawPath(stripe, color = secondary.copy(alpha = 0.68f))

    // Lower geometric wedge anchoring the nameplate & stat plate
    val bottomWedge = Path().apply {
        moveTo(0f, h * 0.62f)
        lineTo(w, h * 0.54f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = bottomWedge,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0B111B).copy(alpha = 0.96f), Color(0xFF101827))
        )
    )

    // Subtle halftone printed card-stock dots along top-left & right margin
    if (!compact) {
        val spacing = 10.dp.toPx()
        var y = spacing
        while (y < h * 0.55f) {
            var x = w * 0.72f
            while (x < w - 4f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(x, y)
                )
                x += spacing
            }
            y += spacing
        }
    }
}

/** Topps Chrome SILVER: Brushed platinum steel horizontal grain + diagonal rainbow refractor bars */
private fun DrawScope.drawChromeRefractorCard(
    w: Float,
    h: Float,
    primary: Color,
    shimmerOffset: Float,
    compact: Boolean
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF283241),
                Color(0xFF64748B),
                Color(0xFF334155),
                Color(0xFF94A3B8),
                Color(0xFF1E293B)
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Club-tinted spotlight behind isolated cutout
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.45f), Color.Transparent),
            center = Offset(w * 0.58f, h * 0.34f),
            radius = w * 0.60f
        ),
        radius = w * 0.60f,
        center = Offset(w * 0.58f, h * 0.34f)
    )
    // Brushed chrome horizontal lines
    val step = if (compact) 5.dp.toPx() else 4.dp.toPx()
    var y = 0f
    while (y < h * 0.66f) {
        drawLine(
            color = Color.White.copy(alpha = 0.055f),
            start = Offset(0f, y),
            end = Offset(w, y),
            strokeWidth = 1f
        )
        y += step
    }
    // Signature Topps Chrome diagonal rainbow refractor band
    val sheenX = w * 0.55f + (shimmerOffset * 20f)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFF38BDF8).copy(alpha = 0.22f),
                Color(0xFFE2E8F0).copy(alpha = 0.34f),
                Color(0xFFC084FC).copy(alpha = 0.20f),
                Color(0xFF5EEAD4).copy(alpha = 0.18f),
                Color.Transparent
            ),
            start = Offset(sheenX - w * 0.48f, 0f),
            end = Offset(sheenX + w * 0.48f, h)
        )
    )
    // Metallic corner chevrons
    val chevronColor = Color(0xFFF8FAFC).copy(alpha = 0.52f)
    drawPath(Path().apply { moveTo(0f, 0f); lineTo(w * 0.18f, 0f); lineTo(0f, h * 0.11f); close() }, chevronColor)
    drawPath(Path().apply { moveTo(w, 0f); lineTo(w * 0.82f, 0f); lineTo(w, h * 0.11f); close() }, chevronColor)

    // Lower chrome-framed stat panel
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF0F172A).copy(alpha = 0.90f), Color(0xFF1E293B).copy(alpha = 0.97f))
        ),
        topLeft = Offset(0f, h * 0.57f),
        size = Size(w, h * 0.43f)
    )
}

/** Topps Kick GOLD: Iconic Stadium Gold sunburst fan-rays behind player + brushed champagne gold foil */
private fun DrawScope.drawStadiumGoldCard(
    w: Float,
    h: Float,
    primary: Color,
    compact: Boolean
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF422006), Color(0xFFB45309), Color(0xFF78350F), Color(0xFF1C1003)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Radiant Topps Gold sunburst fan rays originating behind the player
    val origin = Offset(w * 0.56f, h * 0.36f)
    val rayCount = if (compact) 12 else 18
    for (i in 0 until rayCount) {
        val a1 = (i * 2.0 * PI) / rayCount
        val a2 = a1 + (PI / (rayCount * 1.45))
        val radius = h * 0.95f
        val ray = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(origin.x + (cos(a1) * radius).toFloat(), origin.y + (sin(a1) * radius).toFloat())
            lineTo(origin.x + (cos(a2) * radius).toFloat(), origin.y + (sin(a2) * radius).toFloat())
            close()
        }
        drawPath(
            path = ray,
            color = if (i % 2 == 0) Color(0xFFFDE047).copy(alpha = 0.24f) else primary.copy(alpha = 0.14f)
        )
    }
    // Bright golden halo directly behind head/shoulders
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFEF08A).copy(alpha = 0.55f), FloodlightGold.copy(alpha = 0.24f), Color.Transparent),
            center = origin,
            radius = w * 0.56f
        ),
        radius = w * 0.56f,
        center = origin
    )
    // Rich angled obsidian-gold bottom plate
    val basePlate = Path().apply {
        moveTo(0f, h * 0.59f)
        lineTo(w * 0.5f, h * 0.54f)
        lineTo(w, h * 0.59f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = basePlate,
        brush = Brush.verticalGradient(colors = listOf(Color(0xFF1A1104).copy(alpha = 0.96f), Color(0xFF0A0702)))
    )
}

/** Topps Kick TOTW INSERT: Electric "Surge" diagonal shard panels + high-voltage speed rails */
private fun DrawScope.drawTotwSurgeInsert(
    w: Float,
    h: Float,
    primary: Color,
    shimmerOffset: Float,
    compact: Boolean
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF030B1A), Color(0xFF072B3F), Color(0xFF0A1D29), Color(0xFF030712)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Bold electric diagonal shards slicing the insert background
    val shardA = Path().apply {
        moveTo(w * 0.18f, 0f)
        lineTo(w * 0.62f, 0f)
        lineTo(w * 0.14f, h * 0.62f)
        lineTo(0f, h * 0.54f)
        close()
    }
    drawPath(shardA, color = PitchEmerald.copy(alpha = 0.36f))

    val shardB = Path().apply {
        moveTo(w * 0.62f, 0f)
        lineTo(w, 0f)
        lineTo(w, h * 0.34f)
        lineTo(w * 0.36f, h * 0.60f)
        close()
    }
    drawPath(
        shardB,
        brush = Brush.linearGradient(
            colors = listOf(PitchCyan.copy(alpha = 0.58f), primary.copy(alpha = 0.25f), Color.Transparent)
        )
    )

    // Animated diagonal electric lightning rail pulse
    val railCount = if (compact) 3 else 5
    for (k in 0 until railCount) {
        val y0 = h * (0.14f + k * 0.10f)
        drawLine(
            color = if (k % 2 == 0) RarityTotwAccent.copy(alpha = 0.62f) else PitchEmerald.copy(alpha = 0.45f),
            start = Offset(-12f, y0 + 40f),
            end = Offset(w + 12f, y0 - 52f),
            strokeWidth = (if (k == 1) 2.6f else 1.4f).dp.toPx()
        )
    }
    // Sweeping cyan prism glare
    val sx = w * shimmerOffset
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, PitchCyan.copy(alpha = 0.26f), PitchEmerald.copy(alpha = 0.20f), Color.Transparent),
            start = Offset(sx - w * 0.42f, 0f),
            end = Offset(sx + w * 0.42f, h)
        )
    )
    // Jagged dark carbon base wedge
    val bottom = Path().apply {
        moveTo(0f, h * 0.56f)
        lineTo(w * 0.32f, h * 0.59f)
        lineTo(w * 0.66f, h * 0.54f)
        lineTo(w, h * 0.59f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(bottom, color = Color(0xFF050A14).copy(alpha = 0.96f))
}

/** Topps Finest ICON WAVE INSERT: Concentric prism wave-refractor arcs + holo foil stars */
private fun DrawScope.drawIconWaveInsert(
    w: Float,
    h: Float,
    shimmerOffset: Float,
    compact: Boolean
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF1F0A38), Color(0xFF4C1D95), Color(0xFF0F2C4C), Color(0xFF110722)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Signature Topps Finest concentric wave-refractor arcs behind the player cutout
    val center = Offset(w * 0.58f, h * 0.36f)
    val rings = if (compact) 6 else 9
    val pulseShift = (shimmerOffset + 0.6f) * 8f
    for (rIdx in 1..rings) {
        val radius = w * (0.14f + rIdx * 0.085f) + (pulseShift % 10f)
        val arcColor = when (rIdx % 3) {
            0 -> PitchCyan.copy(alpha = 0.32f)
            1 -> Color(0xFFF472B6).copy(alpha = 0.30f)
            else -> FloodlightGold.copy(alpha = 0.32f)
        }
        drawCircle(
            color = arcColor,
            radius = radius,
            center = center,
            style = Stroke(width = (if (rIdx % 2 == 0) 2.2f else 1.2f).dp.toPx())
        )
    }
    // Sweeping rainbow prism beam
    val sx = w * shimmerOffset
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFF472B6).copy(alpha = 0.25f),
                FloodlightGold.copy(alpha = 0.28f),
                PitchCyan.copy(alpha = 0.25f),
                PrismViolet.copy(alpha = 0.24f),
                Color.Transparent
            ),
            start = Offset(sx - w * 0.45f, 0f),
            end = Offset(sx + w * 0.45f, h)
        )
    )
    // Twinkling holo foil diamond pips
    val stars = if (compact) 5 else 8
    for (i in 0 until stars) {
        val angle = shimmerOffset * PI * 2 + i * 0.88
        val px = w * (0.10f + ((i * 37) % 80) / 100f)
        val py = h * (0.08f + ((i * 23) % 48) / 100f)
        val rad = (1.6f + sin(angle).toFloat().coerceAtLeast(0f) * 2.8f).dp.toPx()
        drawCircle(
            color = FloodlightGold.copy(alpha = (0.35f + 0.6f * cos(angle).toFloat()).coerceIn(0f, 1f)),
            radius = rad,
            center = Offset(px, py)
        )
    }
    // Deep velvet-obsidian bottom pedestal
    val pedestal = Path().apply {
        moveTo(0f, h * 0.59f)
        quadraticTo(w * 0.5f, h * 0.52f, w, h * 0.59f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(pedestal, color = Color(0xFF0A0518).copy(alpha = 0.96f))
}

/** Topps SUPERFRACTOR 1/1: Authentic golden-obsidian spiral vinyl grooves + crimson/gold/aqua prism beams */
private fun DrawScope.drawSuperFractorOneOfOne(
    w: Float,
    h: Float,
    shimmerOffset: Float,
    compact: Boolean
) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF1A0710), Color(0xFF432106), Color(0xFF1B1040), Color(0xFF09050B)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Iconic Topps SuperFractor concentric brushed gold-crimson vinyl rings
    val center = Offset(w * 0.56f, h * 0.35f)
    val ringCount = if (compact) 10 else 15
    val phase = (shimmerOffset + 0.6f) / 2.2f
    for (i in 1..ringCount) {
        val radius = w * (0.08f + i * 0.058f)
        val col = when (i % 4) {
            0 -> RarityOneOfOneAccent.copy(alpha = 0.42f)
            1 -> RarityOneOfOneCrimson.copy(alpha = 0.30f)
            2 -> RarityOneOfOneAqua.copy(alpha = 0.30f)
            else -> Color(0xFFFDE047).copy(alpha = 0.22f)
        }
        drawCircle(
            color = col,
            radius = radius,
            center = center,
            style = Stroke(width = (if (i % 3 == 0) 2.2f else 1.1f).dp.toPx())
        )
    }
    // Radiating SuperFractor gold sunburst sheen behind the mythic player
    val rays = if (compact) 8 else 14
    for (i in 0 until rays) {
        val rot = phase * 2.0 * PI + (i * 2.0 * PI) / rays
        val endPt = Offset(center.x + (cos(rot) * h * 0.85f).toFloat(), center.y + (sin(rot) * h * 0.85f).toFloat())
        drawLine(
            color = if (i % 2 == 0) RarityOneOfOneAccent.copy(alpha = 0.28f) else RarityOneOfOneAqua.copy(alpha = 0.20f),
            start = center,
            end = endPt,
            strokeWidth = 2.dp.toPx()
        )
    }
    // Pulsing shockwave ring
    drawCircle(
        color = RarityOneOfOneAqua.copy(alpha = ((1f - phase) * 0.58f).coerceIn(0f, 1f)),
        radius = w * (0.24f + 0.44f * phase),
        center = center,
        style = Stroke(width = 2.4.dp.toPx())
    )
    // Prismatic sweeping diagonal beams
    val sx = w * shimmerOffset
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                RarityOneOfOneCrimson.copy(alpha = 0.28f),
                RarityOneOfOneAccent.copy(alpha = 0.40f),
                RarityOneOfOneAqua.copy(alpha = 0.32f),
                PrismViolet.copy(alpha = 0.28f),
                Color.Transparent
            ),
            start = Offset(sx - w * 0.50f, 0f),
            end = Offset(sx + w * 0.50f, h)
        )
    )
    // Diamond corner sparkles
    val sparkleCount = if (compact) 7 else 12
    for (i in 0 until sparkleCount) {
        val ang = shimmerOffset * PI * 2 + i * 0.65
        val px = w * (0.07f + ((i * 31) % 86) / 100f)
        val py = h * (0.06f + ((i * 23) % 52) / 100f)
        val r = (1.6f + sin(ang).toFloat().coerceAtLeast(0f) * 3.2f).dp.toPx()
        val starCol = when (i % 3) {
            0 -> RarityOneOfOneAccent
            1 -> RarityOneOfOneAqua
            else -> RarityOneOfOneCrimson
        }
        drawCircle(starCol.copy(alpha = (0.4f + 0.6f * cos(ang).toFloat()).coerceIn(0f, 1f)), r, Offset(px, py))
    }
    // Lower chamfered championship pedestal
    val base = Path().apply {
        moveTo(0f, h * 0.58f)
        lineTo(w * 0.16f, h * 0.54f)
        lineTo(w * 0.84f, h * 0.54f)
        lineTo(w, h * 0.58f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(base, color = Color(0xFF07040B).copy(alpha = 0.96f))
}
