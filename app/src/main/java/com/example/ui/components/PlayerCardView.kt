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

    val shimmerOffset = if (isHolo) {
        val transition = rememberInfiniteTransition(label = "holo_${player.id}")
        transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (player.rarity) {
                        CardRarity.ONE_OF_ONE -> 2100
                        CardRarity.ICON_HOLO -> 2600
                        else -> 3600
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
            listOf(FloodlightGold, PitchCyan, PrismViolet, FloodlightGold)
        )
        player.rarity == CardRarity.TOTW -> Brush.linearGradient(
            listOf(RarityTotwAccent, PitchCyan, Color(0xFF6366F1))
        )
        else -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.9f), accent.copy(alpha = 0.35f)))
    }

    Surface(
        shape = shape,
        color = StadiumVoid,
        shadowElevation = if (isOneOfOne) 14.dp else if (isHolo) 10.dp else 4.dp,
        modifier = modifier
            .aspectRatio(0.69f)
            .border(
                width = if (isSelected || isOneOfOne) 2.4.dp else if (isHolo) 2.dp else 1.2.dp,
                brush = borderBrush,
                shape = shape
            )
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(rarityGradient(player.rarity))
        ) {
            // Dynamic variant artwork & holographic aura behind the isolated player+kit cutout
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Soft club-kit color ambient aura directly behind player silhouette (no ground/stadium image)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            when {
                                isOneOfOne -> RarityOneOfOneCrimson.copy(alpha = 0.42f)
                                player.rarity == CardRarity.ICON_HOLO -> FloodlightGold.copy(alpha = 0.34f)
                                player.rarity == CardRarity.TOTW -> RarityTotwAccent.copy(alpha = 0.30f)
                                else -> player.clubPrimaryColor.copy(alpha = 0.28f)
                            },
                            Color.Transparent
                        ),
                        center = Offset(w * 0.62f, h * 0.34f),
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = Offset(w * 0.62f, h * 0.34f)
                )

                if (isOneOfOne) {
                    val pulse = (shimmerOffset + 0.6f) / 2.2f
                    val ringRadius = w * (0.28f + 0.36f * pulse)
                    // Pulsing mythic shockwave rings radiating behind the 1/1 player
                    drawCircle(
                        color = RarityOneOfOneAqua.copy(alpha = ((1f - pulse) * 0.48f).coerceIn(0f, 1f)),
                        radius = ringRadius,
                        center = Offset(w * 0.60f, h * 0.34f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = RarityOneOfOneAccent.copy(alpha = ((1f - (pulse + 0.5f) % 1f) * 0.40f).coerceIn(0f, 1f)),
                        radius = w * (0.24f + 0.34f * ((pulse + 0.5f) % 1f)),
                        center = Offset(w * 0.60f, h * 0.34f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    // Prismatic diagonal light beams
                    val sx = w * shimmerOffset
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                RarityOneOfOneCrimson.copy(alpha = 0.26f),
                                RarityOneOfOneAccent.copy(alpha = 0.36f),
                                RarityOneOfOneAqua.copy(alpha = 0.30f),
                                PrismViolet.copy(alpha = 0.26f),
                                Color.Transparent
                            ),
                            start = Offset(sx - w * 0.48f, 0f),
                            end = Offset(sx + w * 0.48f, h)
                        )
                    )
                    // Diamond sparkle burst
                    for (i in 0..11) {
                        val angle = shimmerOffset * PI * 2 + i * 0.62
                        val px = w * (0.08f + ((i * 31) % 84) / 100f)
                        val py = h * (0.06f + ((i * 23) % 78) / 100f)
                        val r = (1.6f + sin(angle).toFloat().coerceAtLeast(0f) * 3.0f).dp.toPx()
                        val starColor = when (i % 3) {
                            0 -> RarityOneOfOneAccent
                            1 -> RarityOneOfOneAqua
                            else -> RarityOneOfOneCrimson
                        }
                        drawCircle(
                            color = starColor.copy(alpha = (0.38f + 0.58f * cos(angle).toFloat()).coerceIn(0f, 1f)),
                            radius = r,
                            center = Offset(px, py)
                        )
                    }
                } else if (isHolo) {
                    val sx = w * shimmerOffset
                    if (player.rarity == CardRarity.TOTW) {
                        // Crisp electric speed lines for Team of the Week variant
                        for (k in 0..2) {
                            val startY = h * (0.14f + k * 0.16f)
                            drawLine(
                                color = RarityTotwAccent.copy(alpha = 0.22f),
                                start = Offset(0f, startY + 24f),
                                end = Offset(w, startY - 36f),
                                strokeWidth = (1.8f + k).dp.toPx()
                            )
                        }
                    }
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                PitchCyan.copy(alpha = 0.24f),
                                FloodlightGold.copy(alpha = 0.28f),
                                PrismViolet.copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            start = Offset(sx - w * 0.4f, 0f),
                            end = Offset(sx + w * 0.4f, h)
                        )
                    )
                    // Floating sparkle stars for Icon Holo
                    if (player.rarity == CardRarity.ICON_HOLO) {
                        for (i in 0..7) {
                            val angle = shimmerOffset * PI * 2 + i * 0.85
                            val px = w * (0.12f + ((i * 37) % 76) / 100f)
                            val py = h * (0.08f + ((i * 29) % 72) / 100f)
                            val r = (1.5f + sin(angle).toFloat().coerceAtLeast(0f) * 2.5f).dp.toPx()
                            drawCircle(
                                color = RarityIconAccent.copy(alpha = (0.35f + 0.55f * cos(angle).toFloat()).coerceIn(0f, 1f)),
                                radius = r,
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 7.dp else 9.dp)
            ) {
                // Top Row: Rating + Position + Isolated Player & Kit Cutout (NO background box!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.57f),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = player.overall.toString(),
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 23.sp else 33.sp,
                            lineHeight = if (compact) 22.sp else 30.sp,
                            color = if (isOneOfOne) RarityOneOfOneAccent else ChalkWhite
                        )
                        Text(
                            text = player.position,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 9.sp else 11.sp,
                            color = accent
                        )
                        Spacer(Modifier.height(4.dp))
                        // Club mini pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(player.clubPrimaryColor)
                                .border(0.8.dp, player.clubSecondaryColor.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = player.clubCode,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = if (compact) 7.sp else 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (player.clubCode == "SWA" || player.clubCode == "BOL" || player.clubCode == "WAT" || player.clubCode == "WOL") Color.Black else Color.White
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = player.nationality,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = if (compact) 7.sp else 8.sp,
                            color = ChalkWhite.copy(alpha = 0.85f)
                        )
                        if (isOneOfOne) {
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(RarityOneOfOneCrimson)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = player.serialLabel ?: "1/1",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = if (compact) 7.sp else 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ChalkWhite
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(2.dp))

                    // Pure player + kit silhouette floating straight on the holographic card canvas
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        RealPlayerPortrait(
                            player = player,
                            dynamicVariantMotion = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.height(if (compact) 3.dp else 5.dp))

                // Player Name Plate
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (compact) player.shortName.uppercase() else player.name.uppercase(),
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 13.sp else 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isOneOfOne) RarityOneOfOneAccent else ChalkWhite,
                        textAlign = TextAlign.Center
                    )
                    if (!compact) {
                        val subLabel = when {
                            isOneOfOne -> "${player.club} · 1/1 GENESIS"
                            player.rarity == CardRarity.ICON_HOLO -> "${player.club} · ICON HOLO"
                            player.rarity == CardRarity.TOTW -> "${player.club} · ACTION TOTW"
                            else -> player.club
                        }
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOneOfOne) RarityOneOfOneAqua else ChalkWhite.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Accent Divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (compact) 3.dp else 4.dp)
                        .height(if (isOneOfOne) 1.5.dp else 1.dp)
                        .background(
                            if (isOneOfOne) Brush.horizontalGradient(
                                listOf(RarityOneOfOneCrimson, RarityOneOfOneAccent, RarityOneOfOneAqua)
                            ) else Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.75f), accent.copy(alpha = 0.35f))
                            )
                        )
                )

                // 6-Stat Matrix
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.31f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StatPair("PAC", player.pace, compact, isOneOfOne)
                        StatPair("SHO", player.shooting, compact, isOneOfOne)
                        StatPair("PAS", player.passing, compact, isOneOfOne)
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(if (compact) 28.dp else 38.dp)
                            .background(Color.White.copy(alpha = 0.16f))
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StatPair("DRI", player.dribbling, compact, isOneOfOne)
                        StatPair("DEF", player.defending, compact, isOneOfOne)
                        StatPair("PHY", player.physical, compact, isOneOfOne)
                    }
                }
            }

            // Corner Status Chips
            if (isHolo && badgeText == null && !isListed && !inXi) {
                if (isOneOfOne) {
                    CornerStatusPill(
                        label = "1/1",
                        tint = RarityOneOfOneAqua,
                        icon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.align(Alignment.TopEnd).padding(if (compact) 4.dp else 6.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(if (compact) 4.dp else 6.dp)
                            .clip(CircleShape)
                            .background(StadiumVoid.copy(alpha = 0.75f))
                            .padding(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Holographic card",
                            tint = accent,
                            modifier = Modifier.size(if (compact) 11.dp else 14.dp)
                        )
                    }
                }
            }

            when {
                isListed -> CornerStatusPill("LISTED", FloodlightGold, Icons.Rounded.Sell, Modifier.align(Alignment.TopEnd).padding(4.dp))
                inXi -> CornerStatusPill("XI", PitchEmerald, Icons.Rounded.CheckCircle, Modifier.align(Alignment.TopEnd).padding(4.dp))
                badgeText != null -> CornerStatusPill(badgeText, accent, null, Modifier.align(Alignment.TopEnd).padding(4.dp))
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
private fun StatPair(label: String, value: Int, compact: Boolean, isMythic: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
    ) {
        Text(
            text = value.toString(),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 9.sp else 11.sp,
            color = if (isMythic && value >= 95) RarityOneOfOneAqua else ChalkWhite
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = if (compact) 7.sp else 9.sp,
            color = ChalkWhite.copy(alpha = 0.72f)
        )
    }
}
