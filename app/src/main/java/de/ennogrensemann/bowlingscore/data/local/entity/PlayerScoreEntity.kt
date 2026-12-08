package de.ennogrensemann.bowlingscore.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import org.json.JSONObject

@Entity(
    tableName = "player_scores",
    foreignKeys = [
        ForeignKey(
            entity = MatchDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchDayId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("matchDayId")]
)
data class PlayerScoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchDayId: Long,
    val isOpponent: Boolean,
    val slotIndex: Int, // 1..5 (oder 1..6 im Training)
    val playerName: String,
    val isSecondTeamSub: Boolean = false,
    val round1: Int? = null,
    val round2: Int? = null,
    val round3: Int? = null,
    val extraRoundsJson: String = ""
) {
    fun getRoundScore(roundNumber: Int): Int? = when (roundNumber) {
        1 -> round1
        2 -> round2
        3 -> round3
        else -> parseExtraRounds()[roundNumber]
    }

    fun withRoundScore(roundNumber: Int, value: Int?): PlayerScoreEntity = when (roundNumber) {
        1 -> copy(round1 = value)
        2 -> copy(round2 = value)
        3 -> copy(round3 = value)
        else -> {
            val map = parseExtraRounds().toMutableMap()
            if (value == null) map.remove(roundNumber) else map[roundNumber] = value
            val json = if (map.isEmpty()) "" else JSONObject(map.mapKeys { it.key.toString() }).toString()
            copy(extraRoundsJson = json)
        }
    }

    fun totalForGames(gameCount: Int): Int {
        var sum = 0
        for (r in 1..gameCount) {
            sum += getRoundScore(r) ?: 0
        }
        return sum
    }

    fun playedCountForGames(gameCount: Int): Int {
        var count = 0
        for (r in 1..gameCount) {
            if (getRoundScore(r) != null) count++
        }
        return count
    }

    private fun parseExtraRounds(): Map<Int, Int> {
        if (extraRoundsJson.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(extraRoundsJson)
            val result = mutableMapOf<Int, Int>()
            obj.keys().forEach { k ->
                val round = k.toIntOrNull()
                if (round != null && !obj.isNull(k)) {
                    result[round] = obj.optInt(k)
                }
            }
            result
        }.getOrDefault(emptyMap())
    }
}
