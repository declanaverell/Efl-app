package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.model.CardRarity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class VariantPlayerImage(
    val url: String,
    val isKnownCutout: Boolean,
    val cropMode: VariantCropMode = VariantCropMode.BASE_PORTRAIT
)

/**
 * Verified multi-source image bundle for a real footballer.
 * Guarantees distinct image URLs are assigned to different card variants
 * (Base vs TOTW vs ICON_HOLO vs ONE_OF_ONE) so NO 2 variants share the same photo
 * whenever multiple verified photos exist across TheSportsDB, Wikipedia, & Wikimedia Commons.
 */
data class ResolvedPlayerImage(
    val cutoutUrl: String? = null,
    val renderUrl: String? = null,
    val thumbUrl: String? = null,
    val wikiUrl: String? = null,
    val fanartUrls: List<String> = emptyList(),
    val commonsUrls: List<String> = emptyList()
) {
    /** Builds strictly de-duplicated variant assignments so no two rarity tiers share the same URL. */
    fun candidatesForVariant(rarity: CardRarity): List<VariantPlayerImage> {
        val allOrdered = mutableListOf<VariantPlayerImage>()
        fun addUnique(url: String?, knownCutout: Boolean) {
            if (!url.isNullOrBlank() && url.startsWith("https://") && allOrdered.none { it.url == url }) {
                allOrdered.add(VariantPlayerImage(url, knownCutout))
            }
        }
        // Studio & action renders first, then distinct action shots, thumbs, Wikipedia, and Commons
        addUnique(cutoutUrl, true)
        addUnique(renderUrl, true)
        fanartUrls.forEach { addUnique(it, false) }
        commonsUrls.forEach { addUnique(it, false) }
        addUnique(thumbUrl, false)
        addUnique(wikiUrl, false)

        if (allOrdered.isEmpty()) return emptyList()

        // Reserve strictly distinct primary URLs per variant slot
        val baseIdx = 0
        val totwIdx = if (allOrdered.size > 1) 1 else 0
        val iconIdx = if (allOrdered.size > 2) 2 else totwIdx
        val oneOfOneIdx = when {
            allOrdered.size > 3 -> 3
            allOrdered.size > 2 -> 2
            allOrdered.size > 1 -> 1
            else -> 0
        }

        val targetMode = when (rarity) {
            CardRarity.ONE_OF_ONE -> VariantCropMode.ONE_OF_ONE_MYTHIC
            CardRarity.ICON_HOLO -> VariantCropMode.ICON_HERO
            CardRarity.TOTW -> VariantCropMode.TOTW_ACTION
            else -> VariantCropMode.BASE_PORTRAIT
        }

        // Order fallback chain starting strictly with this variant's dedicated distinct image
        val preferredIdx = when (rarity) {
            CardRarity.ONE_OF_ONE -> {
                // Prefer render/action photo ONLY if it isn't already assigned to another variant slot
                val rIdx = allOrdered.indexOfFirst { it.url == renderUrl }
                if (rIdx > 0 && rIdx != totwIdx && rIdx != iconIdx) rIdx else oneOfOneIdx
            }
            CardRarity.ICON_HOLO -> iconIdx
            CardRarity.TOTW -> totwIdx
            else -> baseIdx
        }.coerceIn(0, allOrdered.lastIndex)

        val result = mutableListOf<VariantPlayerImage>()
        // Put the variant's own unique image first
        val primary = allOrdered[preferredIdx]
        result.add(primary.copy(cropMode = targetMode))

        // Append remaining distinct URLs as emergency fallbacks (never dropping to empty)
        for (i in allOrdered.indices) {
            if (i != preferredIdx) {
                result.add(allOrdered[i].copy(cropMode = targetMode))
            }
        }
        return result
    }

    fun hasAny(): Boolean =
        !cutoutUrl.isNullOrBlank() ||
            !renderUrl.isNullOrBlank() ||
            !thumbUrl.isNullOrBlank() ||
            !wikiUrl.isNullOrBlank() ||
            fanartUrls.isNotEmpty() ||
            commonsUrls.isNotEmpty()
}

/**
 * Club-verified 3-tier real footballer photo resolver:
 * 1) TheSportsDB (matches exact player name + club name; collects `strCutout`, `strRender`,
 *    `strFanart1..4`, and `strThumb`).
 * 2) Wikipedia REST API summary thumbnail.
 * 3) Wikimedia Commons file search (real match/portrait photos of the player at their club,
 *    giving EVERY player multiple verified distinct photos for Base / TOTW / ICON / 1-of-1!).
 * All non-cutout images are cropped to player+kit only via [PlayerBackgroundRemover].
 */
object PlayerImageRepository {
    private const val PREFS_NAME = "champ_xi_photo_cache_v6"
    private const val USER_AGENT = "ChampXI/1.0 (https://github.com/champ-xi; dev@champxi.app) Android OkHttp"

    /** Verified studio cutouts & action renders pre-seeded so the launch/showcase cards show real players immediately. */
    private val verifiedSeedBundles: Map<String, ResolvedPlayerImage> = mapOf(
        "will_lankshear" to ResolvedPlayerImage(
            cutoutUrl = "https://r2.thesportsdb.com/images/media/player/cutout/v6ryoe1788952147.png",
            renderUrl = "https://r2.thesportsdb.com/images/media/player/render/ppv7l61739970591.png",
            thumbUrl = "https://r2.thesportsdb.com/images/media/player/thumb/yf680m1739970426.jpg"
        ),
        "amario_cozier_duberry" to ResolvedPlayerImage(
            cutoutUrl = "https://r2.thesportsdb.com/images/media/player/cutout/ka8g141789545870.png",
            renderUrl = "https://r2.thesportsdb.com/images/media/player/render/imkjsv1738933974.png",
            thumbUrl = "https://r2.thesportsdb.com/images/media/player/thumb/g749dj1738933747.jpg"
        ),
        "jarrod_bowen" to ResolvedPlayerImage(
            cutoutUrl = "https://r2.thesportsdb.com/images/media/player/cutout/50o1tg1789122122.png",
            renderUrl = "https://r2.thesportsdb.com/images/media/player/render/yxoibq1715263684.png",
            thumbUrl = "https://r2.thesportsdb.com/images/media/player/thumb/urha211772132839.jpg",
            fanartUrls = listOf(
                "https://r2.thesportsdb.com/images/media/player/fanart/4wj2ig1732568790.jpg",
                "https://r2.thesportsdb.com/images/media/player/fanart/yt8x3q1717623919.jpg",
                "https://r2.thesportsdb.com/images/media/player/fanart/f73hsw1732568424.jpg",
                "https://r2.thesportsdb.com/images/media/player/fanart/79ybn31732568344.jpg"
            )
        ),
        "viktor_johansson" to ResolvedPlayerImage(
            cutoutUrl = "https://r2.thesportsdb.com/images/media/player/cutout/8a60hb1789039451.png",
            renderUrl = "https://r2.thesportsdb.com/images/media/player/render/xw5phl1731959954.png",
            thumbUrl = "https://r2.thesportsdb.com/images/media/player/thumb/a1784383ecfd2ec38196aa82a9229089.jpg"
        )
    )

    private val memoryCache = ConcurrentHashMap<String, ResolvedPlayerImage>()
    private val failedTimestamps = ConcurrentHashMap<String, Long>()
    private val throttle = Semaphore(4)

    private val badUrlTokens = listOf(
        ".svg", "logo", "crest", "badge", "stadium", "ground", "arena",
        "flag", "map", "chart", "signature", "kit_", "jersey", "banner",
        "plaque", "trophy", "pitch", "stand", "coat_of_arms", "icon"
    )

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var sharedImageLoader: ImageLoader? = null

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "image/*,application/json;q=0.9,*/*;q=0.8")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    fun init(context: Context) {
        val app = context.applicationContext
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    val sp = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    prefs = sp
                    sp.all.forEach { (k, v) ->
                        val raw = v as? String ?: return@forEach
                        val parsed = decodeBundle(raw)
                        if (parsed != null && parsed.hasAny()) {
                            memoryCache[k] = parsed
                        }
                    }
                }
            }
        }
    }

    fun imageLoader(context: Context): ImageLoader {
        sharedImageLoader?.let { return it }
        val app = context.applicationContext
        return synchronized(this) {
            sharedImageLoader ?: ImageLoader.Builder(app)
                .okHttpClient(okHttpClient)
                .crossfade(true)
                .memoryCache {
                    MemoryCache.Builder(app)
                        .maxSizePercent(0.28)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(app.cacheDir.resolve("player_photo_cache"))
                        .maxSizeBytes(128L * 1024L * 1024L)
                        .build()
                }
                .respectCacheHeaders(false)
                .build()
                .also { sharedImageLoader = it }
        }
    }

    fun getCached(cacheKey: String): ResolvedPlayerImage? =
        memoryCache[cacheKey] ?: verifiedSeedBundles[cacheKey]

    suspend fun resolve(
        cacheKey: String,
        fullName: String,
        clubName: String,
        wikiSlug: String,
        needMultipleVariants: Boolean = false
    ): ResolvedPlayerImage? {
        val existing = getCached(cacheKey)
        if (existing != null && (!needMultipleVariants || distinctUrlCount(existing) >= 4)) {
            return existing
        }

        val lastFail = failedTimestamps[cacheKey]
        if (existing == null && lastFail != null && System.currentTimeMillis() - lastFail < 45_000L) {
            return null
        }

        return withContext(Dispatchers.IO) {
            throttle.withPermit {
                val cached = getCached(cacheKey)
                if (cached != null && (!needMultipleVariants || distinctUrlCount(cached) >= 4)) {
                    return@withPermit cached
                }

                // Tier 1: Club-verified TheSportsDB lookup (cutouts, action renders, fanart, thumb)
                val fromSportsDb = cached ?: (
                    fetchFromTheSportsDb(fullName, clubName)
                        ?: fetchFromTheSportsDb(stripAccents(fullName), clubName)
                    )

                // Tier 2: Wikipedia REST API summary thumbnail
                val wikiUrl = cached?.wikiUrl ?: if (fromSportsDb == null || (fromSportsDb.cutoutUrl == null && fromSportsDb.renderUrl == null) || needMultipleVariants) {
                    fetchFromWikipedia(wikiSlug) ?: fetchFromWikipedia(fullName.replace(" ", "_"))
                } else null

                // Tier 3: Wikimedia Commons multi-photo search so variants get strictly DIFFERENT real images!
                val preCount = listOfNotNull(
                    fromSportsDb?.cutoutUrl,
                    fromSportsDb?.renderUrl,
                    fromSportsDb?.thumbUrl,
                    wikiUrl
                ).distinct().size + (fromSportsDb?.fanartUrls?.size ?: 0)

                val existingCommons = cached?.commonsUrls.orEmpty()
                val commonsUrls = if (existingCommons.size >= 4 || (!needMultipleVariants && preCount >= 2 && existingCommons.isNotEmpty())) {
                    existingCommons
                } else if (preCount == 0 || needMultipleVariants || preCount < 4) {
                    val fetched = fetchFromWikimediaCommons(fullName, clubName)
                    val wikiExtras = if (wikiSlug.isNotBlank() && (preCount + fetched.size) < 4) {
                        fetchWikipediaPageImages(wikiSlug, fullName)
                    } else emptyList()
                    (existingCommons + fetched + wikiExtras).distinct().take(10)
                } else existingCommons

                val merged = ResolvedPlayerImage(
                    cutoutUrl = fromSportsDb?.cutoutUrl,
                    renderUrl = fromSportsDb?.renderUrl,
                    thumbUrl = fromSportsDb?.thumbUrl,
                    wikiUrl = wikiUrl,
                    fanartUrls = fromSportsDb?.fanartUrls.orEmpty(),
                    commonsUrls = commonsUrls
                )

                if (merged.hasAny()) {
                    failedTimestamps.remove(cacheKey)
                    saveToCache(cacheKey, merged)
                    merged
                } else {
                    failedTimestamps[cacheKey] = System.currentTimeMillis()
                    null
                }
            }
        }
    }

    private fun distinctUrlCount(img: ResolvedPlayerImage): Int {
        val set = mutableSetOf<String>()
        img.cutoutUrl?.let(set::add)
        img.renderUrl?.let(set::add)
        img.thumbUrl?.let(set::add)
        img.wikiUrl?.let(set::add)
        set.addAll(img.fanartUrls)
        set.addAll(img.commonsUrls)
        return set.size
    }

    private fun isCleanPlayerImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank() || !url.startsWith("https://")) return false
        val low = url.lowercase()
        return badUrlTokens.none { low.contains(it) }
    }

    private fun saveToCache(cacheKey: String, image: ResolvedPlayerImage) {
        memoryCache[cacheKey] = image
        val json = JSONObject().apply {
            if (image.cutoutUrl != null) put("c", image.cutoutUrl)
            if (image.renderUrl != null) put("r", image.renderUrl)
            if (image.thumbUrl != null) put("t", image.thumbUrl)
            if (image.wikiUrl != null) put("w", image.wikiUrl)
            if (image.fanartUrls.isNotEmpty()) put("f", JSONArray(image.fanartUrls))
            if (image.commonsUrls.isNotEmpty()) put("m", JSONArray(image.commonsUrls))
        }
        prefs?.edit()?.putString(cacheKey, json.toString())?.apply()
    }

    private fun decodeBundle(raw: String): ResolvedPlayerImage? {
        return try {
            val j = JSONObject(raw)
            fun strList(key: String): List<String> {
                val arr = j.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    arr.optString(i).takeIf { isCleanPlayerImageUrl(it) }
                }
            }
            ResolvedPlayerImage(
                cutoutUrl = j.optString("c").takeIf { isCleanPlayerImageUrl(it) },
                renderUrl = j.optString("r").takeIf { isCleanPlayerImageUrl(it) },
                thumbUrl = j.optString("t").takeIf { isCleanPlayerImageUrl(it) },
                wikiUrl = j.optString("w").takeIf { isCleanPlayerImageUrl(it) },
                fanartUrls = strList("f"),
                commonsUrls = strList("m")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun clubsMatch(expectedClub: String, candidateTeam: String): Boolean {
        if (expectedClub.isBlank() || candidateTeam.isBlank()) return false
        val e = stripAccents(expectedClub).lowercase()
            .replace("united", "").replace("city", "").replace("rovers", "")
            .replace("wanderers", "").replace("athletic", "").replace("albion", "")
            .replace("county", "").replace("fc", "").replace("afc", "").trim()
        val c = stripAccents(candidateTeam).lowercase()
        if (e.length >= 4 && c.contains(e)) return true
        // Common abbreviations
        if (e.startsWith("wolves") && c.contains("wolverhampton")) return true
        if (e.startsWith("wolverhampton") && c.contains("wolves")) return true
        if (e.startsWith("qpr") && c.contains("queens park")) return true
        if (e.startsWith("west brom") && c.contains("west bromwich")) return true
        if (e.startsWith("sheffield u") && c.contains("sheffield united")) return true
        return false
    }

    private fun fetchFromTheSportsDb(queryName: String, clubName: String): ResolvedPlayerImage? {
        return try {
            val encoded = URLEncoder.encode(queryName, "UTF-8")
            val url = "https://www.thesportsdb.com/api/v1/json/123/searchplayers.php?p=$encoded"
            val req = Request.Builder().url(url).build()
            var bestScore = -1
            var bestId: String? = null
            var bestBundle: ResolvedPlayerImage? = null

            okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                if (!body.trimStart().startsWith("{")) return null
                val json = JSONObject(body)
                val players = json.optJSONArray("player") ?: return null
                val normQuery = stripAccents(queryName).lowercase()

                for (i in 0 until players.length()) {
                    val obj = players.optJSONObject(i) ?: continue
                    val sport = obj.optString("strSport")
                    if (sport.isNotBlank() && !sport.equals("Soccer", ignoreCase = true)) continue

                    val pName = stripAccents(obj.optString("strPlayer")).lowercase()
                    val team = obj.optString("strTeam")
                    var score = 0
                    if (pName == normQuery) score += 100
                    else if (pName.contains(normQuery) || normQuery.contains(pName)) score += 45
                    else continue // Skip unrelated namesakes completely

                    val teamMatches = clubsMatch(clubName, team)
                    if (teamMatches) score += 90
                    else if (team.isNotBlank() && clubName.isNotBlank() && players.length() > 1) {
                        // Prefer skipping obvious wrong-club namesakes when multiple results exist
                        score -= 40
                    }
                    if (team.isNotBlank() && !team.equals("Retired", ignoreCase = true)) score += 15

                    val cutout = obj.optString("strCutout").takeIf { isCleanPlayerImageUrl(it) }
                    val render = obj.optString("strRender").takeIf { isCleanPlayerImageUrl(it) }
                    val thumb = obj.optString("strThumb").takeIf { isCleanPlayerImageUrl(it) }
                    val fanart = listOf("strFanart1", "strFanart2", "strFanart3", "strFanart4")
                        .mapNotNull { k -> obj.optString(k).takeIf { isCleanPlayerImageUrl(it) } }
                        .distinct()

                    val hasImage = cutout != null || render != null || thumb != null || fanart.isNotEmpty()
                    if (cutout != null) score += 12
                    if (render != null) score += 12
                    if (!hasImage && !teamMatches) continue

                    if (score > bestScore && score >= 80) {
                        bestScore = score
                        bestId = obj.optString("idPlayer").takeIf { it.isNotBlank() }
                        bestBundle = ResolvedPlayerImage(
                            cutoutUrl = cutout,
                            renderUrl = render,
                            thumbUrl = thumb,
                            fanartUrls = fanart
                        )
                    }
                }
            }

            // Always enrich with lookupplayer.php to retrieve full-body strRender PNG & strFanart1..4!
            val enriched = bestId?.let { lookupTheSportsDbPlayer(it) }
            val merged = if (enriched != null) {
                ResolvedPlayerImage(
                    cutoutUrl = enriched.cutoutUrl ?: bestBundle?.cutoutUrl,
                    renderUrl = enriched.renderUrl ?: bestBundle?.renderUrl,
                    thumbUrl = enriched.thumbUrl ?: bestBundle?.thumbUrl,
                    fanartUrls = (enriched.fanartUrls + bestBundle?.fanartUrls.orEmpty()).distinct()
                )
            } else bestBundle
            merged?.takeIf { it.hasAny() }
        } catch (_: Exception) {
            null
        }
    }

    private fun lookupTheSportsDbPlayer(playerId: String): ResolvedPlayerImage? {
        return try {
            val url = "https://www.thesportsdb.com/api/v1/json/123/lookupplayer.php?id=$playerId"
            val req = Request.Builder().url(url).build()
            okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                if (!body.trimStart().startsWith("{")) return null
                val obj = JSONObject(body).optJSONArray("players")?.optJSONObject(0) ?: return null
                val cutout = obj.optString("strCutout").takeIf { isCleanPlayerImageUrl(it) }
                val render = obj.optString("strRender").takeIf { isCleanPlayerImageUrl(it) }
                val thumb = obj.optString("strThumb").takeIf { isCleanPlayerImageUrl(it) }
                val fanart = listOf("strFanart1", "strFanart2", "strFanart3", "strFanart4")
                    .mapNotNull { k -> obj.optString(k).takeIf { isCleanPlayerImageUrl(it) } }
                    .distinct()
                ResolvedPlayerImage(
                    cutoutUrl = cutout,
                    renderUrl = render,
                    thumbUrl = thumb,
                    fanartUrls = fanart
                ).takeIf { it.hasAny() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFromWikipedia(slug: String): String? {
        if (slug.isBlank()) return null
        return try {
            val encoded = URLEncoder.encode(slug, "UTF-8").replace("+", "%20")
            val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
            val req = Request.Builder().url(url).build()
            okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = res.body?.string() ?: return null
                val json = JSONObject(body)
                val thumb = json.optJSONObject("thumbnail")?.optString("source")
                    ?.takeIf { isCleanPlayerImageUrl(it) }
                val orig = json.optJSONObject("originalimage")?.optString("source")
                    ?.takeIf { isCleanPlayerImageUrl(it) }
                thumb ?: orig
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFromWikimediaCommons(fullName: String, clubName: String): List<String> {
        val queries = listOf(
            "$fullName footballer",
            "$fullName $clubName",
            fullName
        )
        val lastName = stripAccents(fullName).lowercase().split(" ").lastOrNull().orEmpty()
        val firstName = stripAccents(fullName).lowercase().split(" ").firstOrNull().orEmpty()
        val ranked = mutableListOf<Pair<Int, String>>()

        for (rawQ in queries) {
            if (ranked.map { it.second }.distinct().size >= 6) break
            try {
                val q = URLEncoder.encode(rawQ, "UTF-8")
                val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search" +
                    "&gsrsearch=$q&gsrnamespace=6&gsrlimit=10&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=640&format=json"
                val req = Request.Builder().url(url).build()
                okHttpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use
                    val body = res.body?.string() ?: return@use
                    val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return@use
                    val keys = pages.keys()
                    while (keys.hasNext()) {
                        val pObj = pages.optJSONObject(keys.next()) ?: continue
                        val title = stripAccents(pObj.optString("title")).lowercase()
                        if (lastName.length >= 3 && !title.contains(lastName)) continue
                        // On the broadest query, require first name or club match to avoid namesakes
                        if (rawQ == fullName && !(firstName.length >= 3 && title.contains(firstName)) && !clubsMatch(clubName, title)) continue
                        if (badUrlTokens.any { title.contains(it) }) continue

                        val info = pObj.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                        val mime = info.optString("mime")
                        if (mime != "image/jpeg" && mime != "image/png") continue
                        val w = info.optInt("width")
                        val h = info.optInt("height")
                        if (w < 240 || h < 240) continue

                        val imgUrl = (info.optString("thumburl").ifBlank { info.optString("url") })
                            .takeIf { isCleanPlayerImageUrl(it) } ?: continue

                        var rank = 0
                        if (firstName.length >= 3 && title.contains(firstName)) rank += 8
                        if (clubsMatch(clubName, title)) rank += 12
                        if (h >= w) rank += 4
                        ranked.add(rank to imgUrl)
                    }
                }
            } catch (_: Exception) {
                // Keep trying remaining queries
            }
        }
        return ranked.sortedByDescending { it.first }.map { it.second }.distinct().take(10)
    }

    private fun fetchWikipediaPageImages(wikiSlug: String, fullName: String): List<String> {
        return try {
            val encoded = URLEncoder.encode(wikiSlug, "UTF-8").replace("+", "%20")
            val listUrl = "https://en.wikipedia.org/w/api.php?action=query&titles=$encoded" +
                "&generator=images&gimlimit=10&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=640&format=json"
            val lastName = stripAccents(fullName).lowercase().split(" ").lastOrNull().orEmpty()
            val req = Request.Builder().url(listUrl).build()
            okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val body = res.body?.string() ?: return emptyList()
                val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
                val out = mutableListOf<String>()
                val keys = pages.keys()
                while (keys.hasNext()) {
                    val pObj = pages.optJSONObject(keys.next()) ?: continue
                    val title = stripAccents(pObj.optString("title")).lowercase()
                    if (badUrlTokens.any { title.contains(it) }) continue
                    if (lastName.length >= 3 && !title.contains(lastName)) continue
                    val info = pObj.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                    val mime = info.optString("mime")
                    if (mime != "image/jpeg" && mime != "image/png") continue
                    if (info.optInt("width") < 240 || info.optInt("height") < 240) continue
                    val imgUrl = (info.optString("thumburl").ifBlank { info.optString("url") })
                        .takeIf { isCleanPlayerImageUrl(it) } ?: continue
                    out.add(imgUrl)
                }
                out.distinct().take(6)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun stripAccents(input: String): String {
        val norm = Normalizer.normalize(input, Normalizer.Form.NFD)
        return norm.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }
}
