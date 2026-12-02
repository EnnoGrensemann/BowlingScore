package de.ennogrensemann.bowlingscore.data.repository

import de.ennogrensemann.bowlingscore.data.local.BowlingDao
import de.ennogrensemann.bowlingscore.data.local.MatchDayWithScores
import de.ennogrensemann.bowlingscore.data.local.entity.MatchDayEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Locale

class BowlingRepository(private val dao: BowlingDao) {

    fun observeAllMatches(): Flow<List<MatchDayWithScores>> = dao.observeAllMatchesWithScores()

    fun observeMatch(matchId: Long): Flow<MatchDayWithScores?> = dao.observeMatchWithScores(matchId)

    fun observeAllPlayers(): Flow<List<PlayerEntity>> = dao.observeAllPlayers()

    suspend fun ensureDefaultPlayers() {
        if (dao.getPlayerCount() == 0) {
            val defaults = listOf("Michael", "Enno", "Marek", "Ingo", "Alex", "Georg", "Björn")
            dao.insertPlayers(defaults.map { PlayerEntity(name = it, isActive = true) })
        }
    }

    suspend fun createMatchDay(
        dateMillis: Long,
        opponentTeam: String,
        lane: Int,
        ownTeamName: String,
        leagueClass: String,
        ownPlayerNames: List<String>
    ): Long {
        val matchId = dao.insertMatchDay(
            MatchDayEntity(
                dateMillis = dateMillis,
                opponentTeam = opponentTeam.trim(),
                lane = lane,
                ownTeamName = ownTeamName.trim().ifEmpty { "Unser Team" },
                leagueClass = leagueClass.trim()
            )
        )

        val ownScores = (1..5).map { slot ->
            val name = ownPlayerNames.getOrNull(slot - 1)?.trim().orEmpty()
            PlayerScoreEntity(
                matchDayId = matchId,
                isOpponent = false,
                slotIndex = slot,
                playerName = name.ifEmpty { "Spieler $slot" }
            )
        }
        val oppScores = (1..5).map { slot ->
            PlayerScoreEntity(
                matchDayId = matchId,
                isOpponent = true,
                slotIndex = slot,
                playerName = "Gegner $slot"
            )
        }
        dao.insertScores(ownScores + oppScores)
        return matchId
    }

    suspend fun updateMatchDay(matchDay: MatchDayEntity) = dao.updateMatchDay(matchDay)

    suspend fun deleteMatchDay(matchId: Long) = dao.deleteMatchDay(matchId)

    suspend fun updateScore(score: PlayerScoreEntity) = dao.updateScore(score)

    suspend fun addPlayer(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            dao.insertPlayer(PlayerEntity(name = trimmed, isActive = true))
        }
    }

    suspend fun updatePlayer(player: PlayerEntity) = dao.updatePlayer(player)

    suspend fun deletePlayer(playerId: Long) = dao.deletePlayer(playerId)

    /**
     * Importiert Spieltage aus einer CSV-Datei im Format des Google Sheets ("Spiele").
     * Erwartet Spalten: ID, Datum, Gegnerteam, Bahn, Spieler1_Name..Spieler5_Runde3, Gegner1_Runde1..Gegner5_Runde3
     */
    suspend fun importFromGoogleSheetCsv(csvText: String, defaultOwnTeamName: String, defaultLeagueClass: String): Int {
        val lines = csvText.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return 0

        val separator = if (lines.first().count { it == ';' } > lines.first().count { it == ',' }) ';' else ','
        val headers = lines.first().split(separator).map { it.trim().trim('"') }
        val indexMap = headers.withIndex().associate { it.value to it.index }

        val dateFormatFull = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)
        val dateFormatShort = SimpleDateFormat("dd.MM", Locale.GERMANY)
        var importedCount = 0

        for (line in lines.drop(1)) {
            val cols = line.split(separator).map { it.trim().trim('"') }
            fun col(name: String): String = indexMap[name]?.let { cols.getOrNull(it) }.orEmpty()

            val opponent = col("Gegnerteam")
            if (opponent.isBlank()) continue

            val rawDate = col("Datum")
            val dateMillis = runCatching {
                dateFormatFull.parse(rawDate)?.time
            }.getOrNull() ?: runCatching {
                dateFormatShort.parse(rawDate)?.time
            }.getOrNull() ?: System.currentTimeMillis()

            val lane = col("Bahn").toIntOrNull() ?: 1

            val matchId = dao.insertMatchDay(
                MatchDayEntity(
                    dateMillis = dateMillis,
                    opponentTeam = opponent,
                    lane = lane,
                    ownTeamName = defaultOwnTeamName.ifBlank { "Unser Team" },
                    leagueClass = defaultLeagueClass
                )
            )

            val scores = mutableListOf<PlayerScoreEntity>()
            for (slot in 1..5) {
                val pName = col("Spieler${slot}_Name").ifBlank { "Spieler $slot" }
                scores += PlayerScoreEntity(
                    matchDayId = matchId,
                    isOpponent = false,
                    slotIndex = slot,
                    playerName = pName,
                    round1 = col("Spieler${slot}_Runde1").toIntOrNull(),
                    round2 = col("Spieler${slot}_Runde2").toIntOrNull(),
                    round3 = col("Spieler${slot}_Runde3").toIntOrNull()
                )
                scores += PlayerScoreEntity(
                    matchDayId = matchId,
                    isOpponent = true,
                    slotIndex = slot,
                    playerName = "Gegner $slot",
                    round1 = col("Gegner${slot}_Runde1").toIntOrNull(),
                    round2 = col("Gegner${slot}_Runde2").toIntOrNull(),
                    round3 = col("Gegner${slot}_Runde3").toIntOrNull()
                )
            }
            dao.insertScores(scores)
            importedCount++
        }
        return importedCount
    }
}
