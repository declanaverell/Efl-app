package com.example.data.repository

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.CardRarity
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.PlayerSeasonStats
import com.example.data.model.PositionGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ClubRegistryMeta(
    val clubName: String,
    val clubCode: String,
    val wikiPage: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val baseOvr: Int
)

data class RegistrySyncState(
    val isSyncing: Boolean = false,
    val syncedClubCount: Int = 0,
    val totalClubCount: Int = ChampionshipRosterSync.ALL_CLUBS.size,
    val registeredPlayerCount: Int = 0,
    val lastError: String? = null
)

/**
 * Syncs EVERY registered first-team footballer across all 24 EFL Championship clubs
 * directly from Wikipedia's live club squad wikitext (`{{Fs player|...}}` templates).
 * Persists the parsed roster on-device so all 500–700+ players load instantly on launch
 * with zero API key required.
 */
object ChampionshipRosterSync {
    private const val CACHE_FILE = "efl_championship_registry_v2.json"
    private const val USER_AGENT = "ChampXI/1.0 (https://champ-xi.example; dev@champ-xi.example) Android OkHttp"

    val ALL_CLUBS: List<ClubRegistryMeta> = listOf(
        ClubRegistryMeta("Birmingham City", "BIR", "Birmingham_City_F.C.", 0xFF0048A8, 0xFFFFFFFF, 72),
        ClubRegistryMeta("Blackburn Rovers", "BLB", "Blackburn_Rovers_F.C.", 0xFF009EE0, 0xFFFFFFFF, 72),
        ClubRegistryMeta("Bolton Wanderers", "BOL", "Bolton_Wanderers_F.C.", 0xFFFFFFFF, 0xFF1D3557, 70),
        ClubRegistryMeta("Bristol City", "BRC", "Bristol_City_F.C.", 0xFFE21836, 0xFFFFFFFF, 72),
        ClubRegistryMeta("Burnley", "BUR", "Burnley_F.C.", 0xFF6C1D45, 0xFF99D6EA, 74),
        ClubRegistryMeta("Cardiff City", "CAR", "Cardiff_City_F.C.", 0xFF0070B5, 0xFFFFFFFF, 71),
        ClubRegistryMeta("Charlton Athletic", "CHA", "Charlton_Athletic_F.C.", 0xFFD4021D, 0xFFFFFFFF, 69),
        ClubRegistryMeta("Derby County", "DER", "Derby_County_F.C.", 0xFFFFFFFF, 0xFF121212, 71),
        ClubRegistryMeta("Lincoln City", "LIN", "Lincoln_City_F.C.", 0xFFD3121E, 0xFFFFFFFF, 68),
        ClubRegistryMeta("Middlesbrough", "MID", "Middlesbrough_F.C.", 0xFFD62828, 0xFFFFFFFF, 74),
        ClubRegistryMeta("Millwall", "MIL", "Millwall_F.C.", 0xFF00194A, 0xFFFFFFFF, 71),
        ClubRegistryMeta("Norwich City", "NOR", "Norwich_City_F.C.", 0xFF00A650, 0xFFFFF200, 73),
        ClubRegistryMeta("Portsmouth", "POR", "Portsmouth_F.C.", 0xFF001489, 0xFFFFFFFF, 70),
        ClubRegistryMeta("Preston North End", "PNE", "Preston_North_End_F.C.", 0xFFFFFFFF, 0xFF0F265C, 71),
        ClubRegistryMeta("Queens Park Rangers", "QPR", "Queens_Park_Rangers_F.C.", 0xFF1D5BA4, 0xFFFFFFFF, 71),
        ClubRegistryMeta("Sheffield United", "SHU", "Sheffield_United_F.C.", 0xFFEE2737, 0xFF1F2937, 74),
        ClubRegistryMeta("Southampton", "SOU", "Southampton_F.C.", 0xFFD71920, 0xFFFFFFFF, 74),
        ClubRegistryMeta("Stoke City", "STK", "Stoke_City_F.C.", 0xFFE03A3E, 0xFFFFFFFF, 72),
        ClubRegistryMeta("Swansea City", "SWA", "Swansea_City_A.F.C.", 0xFFFFFFFF, 0xFF121212, 72),
        ClubRegistryMeta("Watford", "WAT", "Watford_F.C.", 0xFFFBEE23, 0xFF111111, 72),
        ClubRegistryMeta("West Brom", "WBA", "West_Bromwich_Albion_F.C.", 0xFF122F67, 0xFFFFFFFF, 73),
        ClubRegistryMeta("West Ham United", "WHU", "West_Ham_United_F.C.", 0xFF7A263A, 0xFF1BB1E7, 75),
        ClubRegistryMeta("Wolves", "WOL", "Wolverhampton_Wanderers_F.C.", 0xFFFDB913, 0xFF231F20, 75),
        ClubRegistryMeta("Wrexham", "WRE", "Wrexham_A.F.C.", 0xFFE4002B, 0xFFFFFFFF, 71)
    )

    private val _syncState = MutableStateFlow(RegistrySyncState())
    val syncState: StateFlow<RegistrySyncState> = _syncState.asStateFlow()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private val fsTemplateRegex = Regex("""\{\{[Ff]s player\s*\|([^}]+)\}\}""")
    private val wikiLinkRegex = Regex("""\[\[([^|\]]+)(?:\|([^\]]+))?\]\]""")

    fun loadCached(context: Context) {
        val file = File(context.applicationContext.filesDir, CACHE_FILE)
        if (!file.exists()) return
        try {
            val raw = file.readText()
            val arr = JSONArray(raw)
            val parsed = (0 until arr.length()).mapNotNull { i -> decodePlayer(arr.optJSONObject(i)) }
            if (parsed.isNotEmpty()) {
                ChampionshipCatalog.registerSyncedPlayers(parsed)
                _syncState.value = _syncState.value.copy(
                    registeredPlayerCount = ChampionshipCatalog.allRegisteredBasePlayers.size,
                    syncedClubCount = parsed.map { it.clubCode }.distinct().size
                )
            }
        } catch (_: Exception) {
            // Corrupt cache ignored; next sync will refresh
        }
    }

    suspend fun syncAllClubs(context: Context, force: Boolean = false) {
        if (_syncState.value.isSyncing) return
        val file = File(context.applicationContext.filesDir, CACHE_FILE)
        if (!force && file.exists() && ChampionshipCatalog.syncedCount() > 150) {
            _syncState.value = _syncState.value.copy(
                registeredPlayerCount = ChampionshipCatalog.allRegisteredBasePlayers.size
            )
            return
        }

        _syncState.value = RegistrySyncState(
            isSyncing = true,
            syncedClubCount = 0,
            totalClubCount = ALL_CLUBS.size,
            registeredPlayerCount = ChampionshipCatalog.allRegisteredBasePlayers.size
        )

        withContext(Dispatchers.IO) {
            val semaphore = Semaphore(4)
            var doneClubs = 0
            val results = coroutineScope {
                ALL_CLUBS.map { club ->
                    async {
                        semaphore.withPermit {
                            val squad = fetchClubSquad(club)
                            synchronized(this@ChampionshipRosterSync) {
                                doneClubs++
                                _syncState.value = _syncState.value.copy(syncedClubCount = doneClubs)
                            }
                            squad
                        }
                    }
                }.awaitAll()
            }

            val allFetched = results.flatten()
                .distinctBy { it.id }

            if (allFetched.isNotEmpty()) {
                ChampionshipCatalog.registerSyncedPlayers(allFetched)
                persistCache(file, allFetched)
                _syncState.value = RegistrySyncState(
                    isSyncing = false,
                    syncedClubCount = results.count { it.isNotEmpty() },
                    totalClubCount = ALL_CLUBS.size,
                    registeredPlayerCount = ChampionshipCatalog.allRegisteredBasePlayers.size,
                    lastError = null
                )
            } else {
                _syncState.value = _syncState.value.copy(
                    isSyncing = false,
                    registeredPlayerCount = ChampionshipCatalog.allRegisteredBasePlayers.size,
                    lastError = "Could not reach Wikipedia squad registry — showing built-in roster."
                )
            }
        }
    }

    private fun fetchClubSquad(club: ClubRegistryMeta): List<ChampionshipPlayer> {
        return try {
            val encodedTitle = URLEncoder.encode(club.wikiPage, "UTF-8")
            val url = "https://en.wikipedia.org/w/api.php?action=parse&page=$encodedTitle&prop=wikitext&format=json&redirects=1"
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val body = res.body?.string() ?: return emptyList()
                val wikitext = JSONObject(body)
                    .optJSONObject("parse")
                    ?.optJSONObject("wikitext")
                    ?.optString("*")
                    ?: return emptyList()

                parseSquadWikitext(club, wikitext)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseSquadWikitext(club: ClubRegistryMeta, wikitext: String): List<ChampionshipPlayer> {
        // Scope to the Current squad / First-team squad section so we don't accidentally parse reserves/staff
        val sectionIdx = Regex("""==\s*(Players|Current squad|First-team squad)\s*=""", RegexOption.IGNORE_CASE)
            .find(wikitext)?.range?.first ?: 0
        val after = wikitext.substring(sectionIdx)
        val outOnLoanIdx = Regex("""===\s*(Out on loan|Loaned out|Former players|Transfers)\s*===""", RegexOption.IGNORE_CASE)
            .find(after)?.range?.first
        val scoped = if (outOnLoanIdx != null) after.substring(0, outOnLoanIdx) else after

        val list = mutableListOf<ChampionshipPlayer>()
        val seenIds = mutableSetOf<String>()

        fsTemplateRegex.findAll(scoped).forEach { match ->
            val paramsRaw = match.groupValues[1]
            val params = mutableMapOf<String, String>()
            paramsRaw.split("|").forEach { part ->
                val eq = part.indexOf('=')
                if (eq > 0) {
                    params[part.substring(0, eq).trim().lowercase()] = part.substring(eq + 1).trim()
                }
            }

            val rawNameField = params["name"] ?: return@forEach
            val linkMatch = wikiLinkRegex.find(rawNameField)
            val wikiSlug = (linkMatch?.groupValues?.get(1) ?: rawNameField)
                .replace(Regex("<.*?>"), "")
                .trim()
                .replace(" ", "_")
            val displayName = (linkMatch?.groupValues?.get(2)?.takeIf { it.isNotBlank() }
                ?: linkMatch?.groupValues?.get(1)
                ?: rawNameField)
                .replace(Regex("<.*?>|\\{\\{.*?\\}\\}|\\(.*?\\)"), "")
                .trim()

            if (displayName.length < 3 || displayName.length > 48) return@forEach
            if (displayName.contains("Template:", ignoreCase = true)) return@forEach

            val shirt = params["no"]?.filter { it.isDigit() }?.toIntOrNull()?.coerceIn(1, 99) ?: 0
            val nat = params["nat"]?.uppercase()?.take(3)?.ifBlank { "ENG" } ?: "ENG"
            val posRaw = params["pos"]?.uppercase()?.take(2) ?: "MF"

            val id = makeSafeId(club.clubCode, displayName)
            if (!seenIds.add(id)) return@forEach

            list.add(
                buildPlayerFromRegistry(
                    id = id,
                    displayName = displayName,
                    wikiSlug = wikiSlug,
                    club = club,
                    shirt = if (shirt == 0) (10 + list.size % 40) else shirt,
                    nat = nat,
                    posCode = posRaw
                )
            )
        }
        return list.take(36)
    }

    private fun buildPlayerFromRegistry(
        id: String,
        displayName: String,
        wikiSlug: String,
        club: ClubRegistryMeta,
        shirt: Int,
        nat: String,
        posCode: String
    ): ChampionshipPlayer {
        val hash = abs(id.hashCode())
        val (position, group) = when (posCode) {
            "GK" -> "GK" to PositionGroup.GK
            "DF" -> listOf("CB", "LB", "RB", "CB")[hash % 4] to PositionGroup.DEF
            "FW" -> listOf("ST", "LW", "RW", "ST")[hash % 4] to PositionGroup.FWD
            else -> listOf("CM", "CDM", "CAM", "RM")[hash % 4] to PositionGroup.MID
        }

        // First-team low numbers tend to be slightly higher rated, capped cleanly below curated stars & Will Lankshear (92)
        val starterBoost = when {
            shirt in 1..11 -> 3
            shirt in 12..22 -> 1
            else -> -2
        }
        val ovr = (club.baseOvr + starterBoost + (hash % 5) - 2).coerceIn(64, 79)
        val rarity = if (ovr >= 77) CardRarity.SILVER else CardRarity.COMMON

        fun stat(base: Int, spread: Int, salt: Int): Int =
            (base + ((hash ushr salt) % spread) - spread / 2).coerceIn(42, 86)

        val stats = when (group) {
            PositionGroup.GK -> listOf(stat(ovr, 8, 1), stat(ovr - 2, 8, 2), stat(ovr - 4, 10, 3), stat(ovr + 2, 8, 4), stat(48, 12, 5), stat(ovr + 1, 8, 6))
            PositionGroup.DEF -> listOf(stat(ovr - 2, 14, 1), stat(52, 16, 2), stat(ovr - 5, 12, 3), stat(ovr - 7, 12, 4), stat(ovr + 2, 6, 5), stat(ovr + 3, 8, 6))
            PositionGroup.MID -> listOf(stat(ovr, 12, 1), stat(ovr - 6, 12, 2), stat(ovr + 2, 8, 3), stat(ovr + 1, 8, 4), stat(ovr - 6, 14, 5), stat(ovr - 2, 12, 6))
            PositionGroup.FWD -> listOf(stat(ovr + 3, 12, 1), stat(ovr + 2, 8, 2), stat(ovr - 6, 10, 3), stat(ovr + 1, 8, 4), stat(44, 12, 5), stat(ovr - 1, 14, 6))
        }
        val pac = stats[0]
        val sho = stats[1]
        val pas = stats[2]
        val dri = stats[3]
        val def = stats[4]
        val phy = stats[5]

        val parts = displayName.split(" ").filter { it.isNotBlank() }
        val shortName = parts.lastOrNull() ?: displayName
        val baseValue = when (rarity) {
            CardRarity.SILVER -> 650 + (ovr - 76) * 140
            else -> 220 + (ovr - 64) * 28
        }

        return ChampionshipPlayer(
            id = id,
            name = displayName,
            shortName = shortName,
            club = club.clubName,
            clubCode = club.clubCode,
            clubPrimaryColor = Color(club.primaryColorHex),
            clubSecondaryColor = Color(club.secondaryColorHex),
            nationality = nat,
            position = position,
            positionGroup = group,
            shirtNumber = shirt,
            overall = ovr,
            pace = pac,
            shooting = sho,
            passing = pas,
            dribbling = dri,
            defending = def,
            physical = phy,
            rarity = rarity,
            baseValue = baseValue.coerceAtLeast(180),
            wikiSlug = wikiSlug,
            seasonStats = PlayerSeasonStats(
                appearances = 8 + (hash % 12),
                goals = if (group == PositionGroup.FWD) (hash % 6) else if (group == PositionGroup.MID) (hash % 3) else 0,
                assists = if (group == PositionGroup.GK) 0 else (hash % 4),
                cleanSheets = if (group == PositionGroup.GK || group == PositionGroup.DEF) (1 + hash % 5) else 0,
                avgRating = (64 + (ovr - 64) * 0.45).coerceIn(6.3, 7.2),
                note = "Registered 2026/27 ${club.clubName} squad member"
            )
        )
    }

    private fun makeSafeId(clubCode: String, name: String): String {
        val norm = Normalizer.normalize(name, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return "${clubCode.lowercase()}_$norm".take(60)
    }

    private fun persistCache(file: File, list: List<ChampionshipPlayer>) {
        try {
            val arr = JSONArray()
            list.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("shortName", p.shortName)
                    put("club", p.club)
                    put("clubCode", p.clubCode)
                    put("pCol", p.clubPrimaryColor.value.toLong())
                    put("sCol", p.clubSecondaryColor.value.toLong())
                    put("nat", p.nationality)
                    put("pos", p.position)
                    put("grp", p.positionGroup.name)
                    put("no", p.shirtNumber)
                    put("ovr", p.overall)
                    put("pac", p.pace)
                    put("sho", p.shooting)
                    put("pas", p.passing)
                    put("dri", p.dribbling)
                    put("def", p.defending)
                    put("phy", p.physical)
                    put("rar", p.rarity.name)
                    put("val", p.baseValue)
                    put("wiki", p.wikiSlug)
                    put("apps", p.seasonStats.appearances)
                    put("g", p.seasonStats.goals)
                    put("a", p.seasonStats.assists)
                    put("cs", p.seasonStats.cleanSheets)
                    put("avg", p.seasonStats.avgRating)
                    put("note", p.seasonStats.note)
                })
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
            // Non-fatal cache write error
        }
    }

    private fun decodePlayer(j: JSONObject?): ChampionshipPlayer? {
        j ?: return null
        return try {
            val grp = runCatching { PositionGroup.valueOf(j.getString("grp")) }.getOrDefault(PositionGroup.MID)
            val rar = CardRarity.fromRaw(j.optString("rar", "COMMON"))
            ChampionshipPlayer(
                id = j.getString("id"),
                name = j.getString("name"),
                shortName = j.optString("shortName", j.getString("name")),
                club = j.getString("club"),
                clubCode = j.getString("clubCode"),
                clubPrimaryColor = Color(j.optLong("pCol", Color(0xFF334155L).value.toLong()).toULong()),
                clubSecondaryColor = Color(j.optLong("sCol", Color.White.value.toLong()).toULong()),
                nationality = j.optString("nat", "ENG"),
                position = j.optString("pos", "CM"),
                positionGroup = grp,
                shirtNumber = j.optInt("no", 10),
                overall = j.optInt("ovr", 70),
                pace = j.optInt("pac", 70),
                shooting = j.optInt("sho", 65),
                passing = j.optInt("pas", 68),
                dribbling = j.optInt("dri", 68),
                defending = j.optInt("def", 60),
                physical = j.optInt("phy", 68),
                rarity = rar,
                baseValue = j.optInt("val", 300),
                wikiSlug = j.optString("wiki", ""),
                seasonStats = PlayerSeasonStats(
                    appearances = j.optInt("apps", 10),
                    goals = j.optInt("g", 0),
                    assists = j.optInt("a", 0),
                    cleanSheets = j.optInt("cs", 0),
                    avgRating = j.optDouble("avg", 6.8),
                    note = j.optString("note", "Registered 2026/27 EFL Championship player")
                )
            )
        } catch (_: Exception) {
            null
        }
    }
}
