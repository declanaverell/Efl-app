package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.model.CardRarity
import com.example.data.model.ChampionshipPlayer
import com.example.data.repository.PlayerBackgroundRemover
import com.example.data.repository.PlayerImageRepository
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.FloodlightGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PitchCyan
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.RarityCommonAccent
import com.example.ui.theme.RarityCommonBottom
import com.example.ui.theme.RarityCommonTop
import com.example.ui.theme.RarityGoldAccent
import com.example.ui.theme.RarityGoldBottom
import com.example.ui.theme.RarityGoldTop
import com.example.ui.theme.RarityIconAccent
import com.example.ui.theme.RarityIconBottom
import com.example.ui.theme.RarityIconMid
import com.example.ui.theme.RarityIconTop
import com.example.ui.theme.RarityOneOfOneAccent
import com.example.ui.theme.RarityOneOfOneAqua
import com.example.ui.theme.RarityOneOfOneBottom
import com.example.ui.theme.RarityOneOfOneCrimson
import com.example.ui.theme.RarityOneOfOneMid
import com.example.ui.theme.RarityOneOfOneTop
import com.example.ui.theme.RaritySilverAccent
import com.example.ui.theme.RaritySilverBottom
import com.example.ui.theme.RaritySilverTop
import com.example.ui.theme.RarityTotwAccent
import com.example.ui.theme.RarityTotwBottom
import com.example.ui.theme.RarityTotwMid
import com.example.ui.theme.RarityTotwTop
import com.example.ui.theme.StadiumVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun rarityGradient(rarity: CardRarity): Brush = when (rarity) {
    CardRarity.COMMON -> Brush.verticalGradient(listOf(RarityCommonTop, RarityCommonBottom))
    CardRarity.SILVER -> Brush.verticalGradient(listOf(RaritySilverTop, RaritySilverBottom))
    CardRarity.GOLD -> Brush.verticalGradient(listOf(RarityGoldTop, Color(0xFF9A5F09), RarityGoldBottom))
    CardRarity.TOTW -> Brush.verticalGradient(listOf(RarityTotwTop, RarityTotwMid, RarityTotwBottom))
    CardRarity.ICON_HOLO -> Brush.linearGradient(
        colors = listOf(RarityIconTop, Color(0xFF8B5CF6), RarityIconMid, RarityIconBottom)
    )
    CardRarity.ONE_OF_ONE -> Brush.linearGradient(
        colors = listOf(
            RarityOneOfOneTop,
            RarityOneOfOneMid,
            Color(0xFF191246),
            RarityOneOfOneBottom
        )
    )
}

fun rarityAccentColor(rarity: CardRarity): Color = when (rarity) {
    CardRarity.COMMON -> RarityCommonAccent
    CardRarity.SILVER -> RaritySilverAccent
    CardRarity.GOLD -> RarityGoldAccent
    CardRarity.TOTW -> RarityTotwAccent
    CardRarity.ICON_HOLO -> RarityIconAccent
    CardRarity.ONE_OF_ONE -> RarityOneOfOneAccent
}

/**
 * Displays ONLY the isolated footballer and their kit on a fully transparent canvas:
 * - Picks variant-specific dynamic real images (`strRender` action renders / fanart for
 *   special & 1/1 variants, `strCutout` studio PNGs for base cards).
 * - Strips away stadium/pitch/crowd/ground backgrounds on-device via [PlayerBackgroundRemover]
 *   whenever a photo is not already a transparent PNG cutout.
 * - Falls back automatically to the next image candidate before showing the kit silhouette.
 */
@Composable
fun RealPlayerPortrait(
    player: ChampionshipPlayer,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    dynamicVariantMotion: Boolean = false
) {
    val context = LocalContext.current
    val cacheKey = player.photoCacheKey
    var resolvedBundle by remember(cacheKey) {
        mutableStateOf(PlayerImageRepository.getCached(cacheKey))
    }
    var candidateIndex by remember(cacheKey, player.rarity) { mutableIntStateOf(0) }

    LaunchedEffect(cacheKey, player.rarity) {
        val needMulti = player.rarity.isHolographic
        if (resolvedBundle == null || needMulti) {
            resolvedBundle = PlayerImageRepository.resolve(
                cacheKey = cacheKey,
                fullName = player.name,
                clubName = player.club,
                wikiSlug = player.wikiSlug,
                needMultipleVariants = needMulti
            )
        }
    }

    val candidates = remember(resolvedBundle, player.rarity) {
        resolvedBundle?.candidatesForVariant(player.rarity).orEmpty()
    }
    val current = candidates.getOrNull(candidateIndex)
    val sizedModifier = if (size != null) modifier.size(size) else modifier
    val imgLoader = remember(context) { PlayerImageRepository.imageLoader(context) }

    val isSpecial = player.rarity.isHolographic && dynamicVariantMotion
    val motionPhase = if (isSpecial) {
        val inf = rememberInfiniteTransition(label = "portrait_${player.id}")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (player.isOneOfOne) 3200 else 4200,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "phase"
        ).value
    } else 0f

    val vividFilter = remember(player.rarity) {
        when (player.rarity) {
            CardRarity.ONE_OF_ONE -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.18f) })
            CardRarity.ICON_HOLO -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.12f) })
            CardRarity.TOTW -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.08f) })
            else -> null
        }
    }

    Box(
        modifier = sizedModifier.then(
            if (isSpecial) {
                Modifier.graphicsLayer {
                    val s = sin(motionPhase)
                    val c = cos(motionPhase)
                    val baseScale = when (player.rarity) {
                        CardRarity.ONE_OF_ONE -> 1.08f + 0.04f * s
                        CardRarity.ICON_HOLO -> 1.05f + 0.03f * s
                        else -> 1.02f + 0.025f * s
                    }
                    scaleX = baseScale
                    scaleY = baseScale
                    translationY = (-3.5f * c)
                    rotationZ = if (player.isOneOfOne) 1.4f * s else if (player.rarity == CardRarity.ICON_HOLO) 0.8f * s else 0f
                }
            } else Modifier
        ),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (current != null) {
            val transformer = remember(current.url, current.isKnownCutout, current.cropMode) {
                PlayerBackgroundRemover(
                    alreadyCutout = current.isKnownCutout,
                    cropMode = current.cropMode
                )
            }
            val request = remember(current.url, current.isKnownCutout, current.cropMode) {
                ImageRequest.Builder(context)
                    .data(current.url)
                    .transformations(transformer)
                    .allowHardware(false)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                imageLoader = imgLoader,
                contentDescription = player.name,
                // Fit + BottomCenter ensures the full isolated player + kit silhouette stands cleanly on the card
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                colorFilter = vividFilter,
                modifier = Modifier.fillMaxSize(),
                loading = { JerseyFallbackAvatar(player) },
                error = {
                    LaunchedEffect(candidateIndex, current.url, current.cropMode) {
                        if (candidateIndex + 1 < candidates.size) {
                            candidateIndex++
                        }
                    }
                    JerseyFallbackAvatar(player)
                }
            )
        } else {
            JerseyFallbackAvatar(player)
        }
    }
}

/**
 * Clean transparent kit-number silhouette avatar shown while a cutout loads
 * or if no isolated player subject is found (never shows a ground/stadium image).
 */
@Composable
fun JerseyFallbackAvatar(player: ChampionshipPlayer, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            // Soft radial club glow behind player silhouette (no ground/stadium image)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        player.clubPrimaryColor.copy(alpha = 0.52f),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.58f),
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = Offset(cx, h * 0.58f)
            )
            // Head + neck silhouette
            drawCircle(
                color = player.clubSecondaryColor.copy(alpha = 0.28f),
                radius = w * 0.16f,
                center = Offset(cx, h * 0.29f)
            )
            // Crisp kit shoulders & jersey body path
            val kitPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx - w * 0.11f, h * 0.45f)
                lineTo(cx - w * 0.34f, h * 0.56f)
                lineTo(cx - w * 0.41f, h * 0.78f)
                lineTo(cx - w * 0.27f, h * 0.80f)
                lineTo(cx - w * 0.24f, h * 0.67f)
                lineTo(cx - w * 0.24f, h * 0.99f)
                lineTo(cx + w * 0.24f, h * 0.99f)
                lineTo(cx + w * 0.24f, h * 0.67f)
                lineTo(cx + w * 0.27f, h * 0.80f)
                lineTo(cx + w * 0.41f, h * 0.78f)
                lineTo(cx + w * 0.34f, h * 0.56f)
                lineTo(cx + w * 0.11f, h * 0.45f)
                quadraticTo(cx, h * 0.52f, cx - w * 0.11f, h * 0.45f)
                close()
            }
            drawPath(path = kitPath, color = player.clubPrimaryColor.copy(alpha = 0.92f))
            drawPath(
                path = kitPath,
                color = player.clubSecondaryColor.copy(alpha = 0.68f),
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Subtle center accent sash / trim
            drawLine(
                color = player.clubSecondaryColor.copy(alpha = 0.40f),
                start = Offset(cx, h * 0.50f),
                end = Offset(cx, h * 0.98f),
                strokeWidth = 2.dp.toPx()
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 18.dp)
        ) {
            Text(
                text = "#${player.shirtNumber}",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = player.clubSecondaryColor.copy(alpha = 0.92f),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = player.initials,
                fontFamily = BarlowCondensedFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = ChalkWhite,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
fun CollectiblePlayerCard(
    player: ChampionshipPlayer,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    badgeText: String? = null,
    isSelected: Boolean = false,
    isListed: Boolean = false,
    inXi: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val accent = rarityAccentColor(player.rarity)
    val isHolo = player.rarity.isHolographic
    val isOneOfOne = player.isOneOfOne
    val corner = if (compact) 14.dp else 18.dp
    val shape = RoundedCornerShape(corner)

    val hasSheen = isHolo || (!compact && player.rarity == CardRarity.SILVER)
    val shimmerOffset = if (hasSheen) {
        val transition = rememberInfiniteTransition(label = "holo_${player.id}")
        transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (player.rarity) {
                        CardRarity.ONE_OF_ONE -> 2100
                        CardRarity.ICON_HOLO -> 2600
                        CardRarity.TOTW -> 3200
                        else -> 4400
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer"
        ).value
    } else 0f

    val borderBrush = when {
        isSelected -> Brush.linearGradient(listOf(PitchEmerald, PitchCyan))
        isOneOfOne -> Brush.sweepGradient(
            listOf(
                RarityOneOfOneCrimson,
                RarityOneOfOneAccent,
                RarityOneOfOneAqua,
                PrismViolet,
                RarityOneOfOneCrimson
            )
        )
        player.rarity == CardRarity.ICON_HOLO -> Brush.linearGradient(
            listOf(FloodlightGold, Color(0xFFF472B6), PitchCyan, PrismViolet, FloodlightGold)
        )
        player.rarity == CardRarity.TOTW -> Brush.linearGradient(
            listOf(RarityTotwAccent, PitchEmerald, PitchCyan)
        )
        player.rarity == CardRarity.GOLD -> Brush.linearGradient(
            listOf(Color(0xFFFEF08A), FloodlightGold, Color(0xFFB45309), FloodlightGold)
        )
        player.rarity == CardRarity.SILVER -> Brush.linearGradient(
            listOf(Color(0xFFF8FAFC), Color(0xFF38BDF8), Color(0xFFCBD5E1), Color(0xFFC084FC))
        )
        else -> Brush.linearGradient(
            listOf(player.clubPrimaryColor.copy(alpha = 0.95f), Color(0xFF475569), player.clubPrimaryColor.copy(alpha = 0.65f))
        )
    }

    Surface(
        shape = shape,
        color = StadiumVoid,
        shadowElevation = if (isOneOfOne) 14.dp else if (isHolo) 10.dp else 5.dp,
        modifier = modifier
            .aspectRatio(0.68f)
            .border(
                width = if (isSelected || isOneOfOne) 2.6.dp else if (isHolo) 2.2.dp else 1.5.dp,
                brush = borderBrush,
                shape = shape
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Topps Kick / Chrome / Finest / SuperFractor card stock & insert artwork
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawToppsCardArtwork(player = player, shimmerOffset = shimmerOffset, compact = compact)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 6.dp else 8.dp)
            ) {
                // Top Row: Topps OVR Shield + Isolated Player & Kit Cutout floating on the card stock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.56f),
                    verticalAlignment = Alignment.Top
                ) {
                    // Angled Topps-style Rating Shield Badge
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 10.dp, bottomEnd = 12.dp, bottomStart = 4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = when (player.rarity) {
                                        CardRarity.ONE_OF_ONE -> listOf(RarityOneOfOneCrimson.copy(alpha = 0.92f), Color(0xFF1A0710).copy(alpha = 0.94f))
                                        CardRarity.ICON_HOLO -> listOf(Color(0xFF4C1D95).copy(alpha = 0.92f), Color(0xFF0F172A).copy(alpha = 0.92f))
                                        CardRarity.TOTW -> listOf(Color(0xFF072B3F).copy(alpha = 0.92f), Color(0xFF04121C).copy(alpha = 0.92f))
                                        CardRarity.GOLD -> listOf(Color(0xFF78350F).copy(alpha = 0.92f), Color(0xFF1C1003).copy(alpha = 0.92f))
                                        CardRarity.SILVER -> listOf(Color(0xFF334155).copy(alpha = 0.92f), Color(0xFF0F172A).copy(alpha = 0.92f))
                                        CardRarity.COMMON -> listOf(player.clubPrimaryColor.copy(alpha = 0.92f), Color(0xFF0B111B).copy(alpha = 0.92f))
                                    }
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = accent.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 10.dp, bottomEnd = 12.dp, bottomStart = 4.dp)
                            )
                            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 3.dp else 4.dp)
                    ) {
                        Text(
                            text = player.overall.toString(),
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 21.sp else 30.sp,
                            lineHeight = if (compact) 20.sp else 27.sp,
                            color = when {
                                isOneOfOne -> RarityOneOfOneAccent
                                player.rarity == CardRarity.GOLD -> Color(0xFFFEF08A)
                                else -> ChalkWhite
                            }
                        )
                        Text(
                            text = player.position,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 8.sp else 10.sp,
                            color = accent
                        )
                        Spacer(Modifier.height(2.dp))
                        // Club mini badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(player.clubPrimaryColor)
                                .border(0.7.dp, player.clubSecondaryColor.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = player.clubCode,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = if (compact) 6.5.sp else 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (player.clubCode in setOf("SWA", "BOL", "WAT", "WOL", "DER", "PNE")) Color.Black else Color.White
                            )
                        }
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = player.nationality,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = if (compact) 6.5.sp else 7.5.sp,
                            color = ChalkWhite.copy(alpha = 0.86f)
                        )
                    }

                    Spacer(Modifier.width(2.dp))

                    // Pure player + kit cutout floating directly over Topps Kick insert artwork
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        RealPlayerPortrait(
                            player = player,
                            dynamicVariantMotion = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))

                // Topps Kick Nameplate Ribbon Banner
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (compact) 5.dp else 7.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = when (player.rarity) {
                                    CardRarity.ONE_OF_ONE -> listOf(RarityOneOfOneCrimson, Color(0xFF28102A), RarityOneOfOneAqua.copy(alpha = 0.85f))
                                    CardRarity.ICON_HOLO -> listOf(Color(0xFF6D28D9), Color(0xFF1E1B4B), Color(0xFFBE185D))
                                    CardRarity.TOTW -> listOf(Color(0xFF0284C7), Color(0xFF06253A), PitchEmerald.copy(alpha = 0.90f))
                                    CardRarity.GOLD -> listOf(Color(0xFFB45309), Color(0xFF451A03), Color(0xFFD97706))
                                    CardRarity.SILVER -> listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF64748B))
                                    CardRarity.COMMON -> listOf(player.clubPrimaryColor, Color(0xFF0F172A), player.clubPrimaryColor.copy(alpha = 0.82f))
                                }
                            )
                        )
                        .border(
                            0.8.dp,
                            accent.copy(alpha = 0.72f),
                            RoundedCornerShape(if (compact) 5.dp else 7.dp)
                        )
                        .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 2.dp else 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (compact) player.shortName.uppercase() else player.name.uppercase(),
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 12.sp else 16.sp,
                        lineHeight = if (compact) 12.sp else 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isOneOfOne) RarityOneOfOneAccent else ChalkWhite,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (compact) toppsSeriesLabel(player.rarity) else "${player.club.uppercase()} · ${toppsSeriesLabel(player.rarity)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = if (compact) 6.sp else 7.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = when {
                            isOneOfOne -> RarityOneOfOneAqua
                            player.rarity == CardRarity.GOLD -> Color(0xFFFEF08A)
                            player.rarity == CardRarity.TOTW -> Color(0xFFE0F2FE)
                            else -> ChalkWhite.copy(alpha = 0.82f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(if (compact) 3.dp else 5.dp))

                // Topps / Match Attax Structured 2x3 Stat Pill Grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.28f),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp, Alignment.CenterVertically)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
                    ) {
                        StatTile("PAC", player.pace, accent, compact, isOneOfOne, Modifier.weight(1f))
                        StatTile("SHO", player.shooting, accent, compact, isOneOfOne, Modifier.weight(1f))
                        StatTile("PAS", player.passing, accent, compact, isOneOfOne, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
                    ) {
                        StatTile("DRI", player.dribbling, accent, compact, isOneOfOne, Modifier.weight(1f))
                        StatTile("DEF", player.defending, accent, compact, isOneOfOne, Modifier.weight(1f))
                        StatTile("PHY", player.physical, accent, compact, isOneOfOne, Modifier.weight(1f))
                    }
                }
            }

            // Corner Serial / Status Pills
            when {
                isListed -> CornerStatusPill("LISTED", FloodlightGold, Icons.Rounded.Sell, Modifier.align(Alignment.TopEnd).padding(4.dp))
                inXi -> CornerStatusPill("XI", PitchEmerald, Icons.Rounded.CheckCircle, Modifier.align(Alignment.TopEnd).padding(4.dp))
                badgeText != null -> CornerStatusPill(badgeText, accent, null, Modifier.align(Alignment.TopEnd).padding(4.dp))
                isOneOfOne -> CornerStatusPill(player.serialLabel ?: "1/1", RarityOneOfOneAqua, Icons.Rounded.AutoAwesome, Modifier.align(Alignment.TopEnd).padding(if (compact) 4.dp else 6.dp))
                isHolo -> Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (compact) 4.dp else 6.dp)
                        .clip(CircleShape)
                        .background(StadiumVoid.copy(alpha = 0.78f))
                        .border(0.8.dp, accent.copy(alpha = 0.8f), CircleShape)
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Insert parallel",
                        tint = accent,
                        modifier = Modifier.size(if (compact) 10.dp else 13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CornerStatusPill(
    label: String,
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(StadiumVoid.copy(alpha = 0.90f))
            .border(1.dp, tint.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(9.dp))
        }
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = tint
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: Int,
    accent: Color,
    compact: Boolean,
    isMythic: Boolean,
    modifier: Modifier = Modifier
) {
    val valColor = when {
        isMythic && value >= 95 -> RarityOneOfOneAqua
        value >= 90 -> FloodlightGold
        else -> ChalkWhite
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 3.dp else 5.dp))
            .background(Color.Black.copy(alpha = 0.56f))
            .border(0.6.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(if (compact) 3.dp else 5.dp))
            .padding(vertical = if (compact) 1.5.dp else 2.5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 8.5.sp else 10.5.sp,
            lineHeight = if (compact) 9.sp else 11.sp,
            color = valColor
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = if (compact) 5.5.sp else 7.sp,
            lineHeight = if (compact) 6.sp else 7.5.sp,
            color = ChalkWhite.copy(alpha = 0.68f)
        )
    }
}

