package com.example.data.repository

import android.content.Context
import com.example.data.catalog.ChampionshipCatalog
import com.example.data.model.ChampionshipPlayer
import com.example.data.model.MatchRecord
import com.example.data.model.OwnedCard
import com.example.data.model.TacticalFormation
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local SharedPreferences-backed store for Guest / Offline play mode.
 * Keeps coins, 23-card deck, Starting XI, formation, cards, and match history
 * completely on-device with zero Firestore calls when not signed in.
 */
class LocalClubStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class LocalSnapshot(
        val profile: UserProfile,
        val cards: List<OwnedCard>,
        val matches: List<MatchRecord>
    )

    fun loadOrSeed(): LocalSnapshot {
        val raw = prefs.getString(KEY_DATA, null)
        if (raw != null) {
            try {
                return deserialize(raw)
            } catch (_: Exception) {
                // Corrupt cache -> reseed cleanly
            }
        }
        val seeded = createStarterSnapshot()
        save(seeded)
        return seeded
    }

    fun save(snapshot: LocalSnapshot) {
        prefs.edit().putString(KEY_DATA, serialize(snapshot)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_DATA).apply()
    }

    private fun createStarterSnapshot(): LocalSnapshot {
        val now = Timestamp.now()
        val cards = mutableListOf<OwnedCard>()
        val deckIds = mutableListOf<String>()
        val pairs = mutableListOf<Pair<String, ChampionshipPlayer>>()

        ChampionshipCatalog.starterDeckPlayerIds.take(23).forEachIndexed { idx, pid ->
            val p = ChampionshipCatalog.byId[pid] ?: return@forEachIndexed
            val cardId = "local_starter_$idx"
            deckIds.add(cardId)
            pairs.add(cardId to p)
            cards.add(
                OwnedCard(
                    id = cardId,
                    playerId = p.id,
                    rarity = p.rarity.name,
                    overall = p.overall.toLong(),
                    listed = false,
                    acquiredFrom = "STARTER",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val xiIds = autoPickXiIds(pairs)
        val profile = UserProfile(
            id = "guest",
            userId = "guest",
            managerName = "Gaffer",
            clubName = "Champ XI FC",
            coins = 2500L,
            wins = 0L,
            draws = 0L,
            losses = 0L,
            goalsFor = 0L,
            goalsAgainst = 0L,
            packsOpened = 0L,
            rating = 1000L,
            formation = TacticalFormation.F433.code,
            deckCardIds = deckIds,
            startingXiIds = xiIds,
            createdAt = now,
            updatedAt = now
        )
        return LocalSnapshot(profile = profile, cards = cards, matches = emptyList())
    }

    private fun autoPickXiIds(pairs: List<Pair<String, ChampionshipPlayer>>): List<String> {
        val picked = mutableListOf<String>()
        fun pickTop(count: Int, pred: (ChampionshipPlayer) -> Boolean) {
            pairs.filter { it.first !in picked && pred(it.second) }
                .sortedByDescending { it.second.overall }
                .take(count)
                .forEach { picked.add(it.first) }
        }
        pickTop(1) { it.positionGroup.name == "GK" }
        pickTop(4) { it.positionGroup.name == "DEF" }
        pickTop(3) { it.positionGroup.name == "MID" }
        pickTop(3) { it.positionGroup.name == "FWD" }
        if (picked.size < 11) {
            pairs.filter { it.first !in picked }
                .sortedByDescending { it.second.overall }
                .take(11 - picked.size)
                .forEach { picked.add(it.first) }
        }
        return picked.take(11)
    }

    fun newCardId(): String = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun serialize(snapshot: LocalSnapshot): String {
        val p = snapshot.profile
        val root = JSONObject().apply {
            put("profile", JSONObject().apply {
                put("managerName", p.managerName)
                put("clubName", p.clubName)
                put("coins", p.coins)
                put("wins", p.wins)
                put("draws", p.draws)
                put("losses", p.losses)
                put("goalsFor", p.goalsFor)
                put("goalsAgainst", p.goalsAgainst)
                put("packsOpened", p.packsOpened)
                put("rating", p.rating)
                put("formation", p.formation)
                put("deckCardIds", JSONArray(p.deckCardIds))
                put("startingXiIds", JSONArray(p.startingXiIds))
            })
            put("cards", JSONArray().apply {
                snapshot.cards.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("playerId", c.playerId)
                        put("rarity", c.rarity)
                        put("overall", c.overall)
                        put("listed", c.listed)
                        put("acquiredFrom", c.acquiredFrom)
                        put("createdAtSec", c.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                    })
                }
            })
            put("matches", JSONArray().apply {
                snapshot.matches.take(40).forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("opponentName", m.opponentName)
                        put("opponentClub", m.opponentClub)
                        put("opponentRating", m.opponentRating)
                        put("homeScore", m.homeScore)
                        put("awayScore", m.awayScore)
                        put("outcome", m.outcome)
                        put("coinsEarned", m.coinsEarned)
                        put("ratingDelta", m.ratingDelta)
                        put("createdAtSec", m.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                    })
                }
            })
        }
        return root.toString()
    }

    private fun deserialize(raw: String): LocalSnapshot {
        val root = JSONObject(raw)
        val pj = root.getJSONObject("profile")
        val deckArr = pj.optJSONArray("deckCardIds") ?: JSONArray()
        val xiArr = pj.optJSONArray("startingXiIds") ?: JSONArray()
        val profile = UserProfile(
            id = "guest",
            userId = "guest",
            managerName = pj.optString("managerName", "Gaffer"),
            clubName = pj.optString("clubName", "Champ XI FC"),
            coins = pj.optLong("coins", 2500L),
            wins = pj.optLong("wins", 0L),
            draws = pj.optLong("draws", 0L),
            losses = pj.optLong("losses", 0L),
            goalsFor = pj.optLong("goalsFor", 0L),
            goalsAgainst = pj.optLong("goalsAgainst", 0L),
            packsOpened = pj.optLong("packsOpened", 0L),
            rating = pj.optLong("rating", 1000L),
            formation = pj.optString("formation", "4-3-3"),
            deckCardIds = (0 until deckArr.length()).map { deckArr.getString(it) },
            startingXiIds = (0 until xiArr.length()).map { xiArr.getString(it) }
        )

        val cardsArr = root.optJSONArray("cards") ?: JSONArray()
        val cards = (0 until cardsArr.length()).map { i ->
            val cj = cardsArr.getJSONObject(i)
            val sec = cj.optLong("createdAtSec", System.currentTimeMillis() / 1000L)
            OwnedCard(
                id = cj.getString("id"),
                playerId = cj.getString("playerId"),
                rarity = cj.optString("rarity", "COMMON"),
                overall = cj.optLong("overall", 72L),
                listed = cj.optBoolean("listed", false),
                acquiredFrom = cj.optString("acquiredFrom", "STARTER"),
                createdAt = Timestamp(sec, 0),
                updatedAt = Timestamp(sec, 0)
            )
        }

        val matchesArr = root.optJSONArray("matches") ?: JSONArray()
        val matches = (0 until matchesArr.length()).map { i ->
            val mj = matchesArr.getJSONObject(i)
            val sec = mj.optLong("createdAtSec", System.currentTimeMillis() / 1000L)
            MatchRecord(
                id = mj.optString("id", "local_match_$i"),
                opponentName = mj.optString("opponentName", "Rival XI"),
                opponentClub = mj.optString("opponentClub", "Championship FC"),
                opponentRating = mj.optLong("opponentRating", 75L),
                homeScore = mj.optLong("homeScore", 0L),
                awayScore = mj.optLong("awayScore", 0L),
                outcome = mj.optString("outcome", "DRAW"),
                coinsEarned = mj.optLong("coinsEarned", 0L),
                ratingDelta = mj.optLong("ratingDelta", 0L),
                createdAt = Timestamp(sec, 0)
            )
        }

        return LocalSnapshot(profile = profile, cards = cards, matches = matches)
    }

    private companion object {
        const val PREFS_NAME = "champ_xi_guest_store"
        const val KEY_DATA = "snapshot_v1"
    }
}
