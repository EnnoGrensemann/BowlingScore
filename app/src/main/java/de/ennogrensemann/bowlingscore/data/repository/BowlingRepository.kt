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

    suspend fun createTrainingSession(
        dateMillis: Long,
        title: String,
        lane: Int,
        gameCount: Int,
        playerNames: List<String>
    ): Long {
        val clampedGames = gameCount.coerceIn(1, 10)
        val cleanNames = playerNames.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        val finalNames = cleanNames.ifEmpty { listOf("Spieler 1") }

        val matchId = dao.insertMatchDay(
            MatchDayEntity(
                dateMillis = dateMillis,
                opponentTeam = title.trim().ifEmpty { "Training" },
                lane = lane,
                ownTeamName = "Training",
                leagueClass = "",
                isTraining = true,
                trainingGameCount = clampedGames
            )
        )

        val scores = finalNames.mapIndexed { idx, name ->
            PlayerScoreEntity(
                matchDayId = matchId,
                isOpponent = false,
                slotIndex = idx + 1,
                playerName = name
            )
        }
        dao.insertScores(scores)
        return matchId
    }

    suspend fun updateMatchDay(matchDay: MatchDayEntity) = dao.updateMatchDay(matchDay)

    suspend fun syncTeamAndLeagueToExistingMatches(settings: de.ennogrensemann.bowlingscore.data.preferences.TeamSettings) {
        val all = dao.getAllMatchDays().filter { !it.isTraining }
        if (all.isEmpty()) return
        val updated = all.map { m ->
            val seasonKey = de.ennogrensemann.bowlingscore.domain.SeasonUtils.seasonKeyForDate(m.dateMillis)
            m.copy(
                ownTeamName = settings.ownTeamName.trim().ifEmpty { "Unser Team" },
                leagueClass = settings.leagueClassForSeason(seasonKey)
            )
        }
        dao.updateMatchDays(updated)
    }

    suspend fun updateTrainingDetails(
        matchId: Long,
        dateMillis: Long,
        title: String,
        lane: Int,
        gameCount: Int,
        playerNames: List<String>
    ) {
        val existing = dao.getMatchWithScores(matchId) ?: return
        val clampedGames = gameCount.coerceIn(1, 10)
        dao.updateMatchDay(
            existing.matchDay.copy(
                dateMillis = dateMillis,
                opponentTeam = title.trim().ifEmpty { "Training" },
                lane = lane,
                trainingGameCount = clampedGames
            )
        )
        val cleanNames = playerNames.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
            .ifEmpty { listOf("Spieler 1") }
        val existingOwn = existing.scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }

        cleanNames.forEachIndexed { idx, name ->
            val slot = idx + 1
            val current = existingOwn.find { it.slotIndex == slot }
            if (current != null) {
                if (current.playerName != name) {
                    dao.updateScore(current.copy(playerName = name))
                }
            } else {
                dao.insertScores(
                    listOf(
                        PlayerScoreEntity(
                            matchDayId = matchId,
                            isOpponent = false,
                            slotIndex = slot,
                            playerName = name
                        )
                    )
                )
            }
        }
        existingOwn.filter { it.slotIndex > cleanNames.size }.forEach { extra ->
            dao.deleteScoreById(extra.id)
        }
    }

    suspend fun updateMatchDetails(
        matchId: Long,
        dateMillis: Long,
        opponentTeam: String,
        lane: Int,
        leagueClass: String,
        ownPlayerNames: List<String>
    ) {
        val existing = dao.getMatchWithScores(matchId) ?: return
        dao.updateMatchDay(
            existing.matchDay.copy(
                dateMillis = dateMillis,
                opponentTeam = opponentTeam.trim(),
                lane = lane,
                leagueClass = leagueClass
            )
        )
        val ownScores = existing.scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }
        ownScores.forEach { score ->
            val newName = ownPlayerNames.getOrNull(score.slotIndex - 1)?.trim().orEmpty()
            val finalName = newName.ifEmpty { "Spieler ${score.slotIndex}" }
            if (score.playerName != finalName) {
                dao.updateScore(score.copy(playerName = finalName))
            }
        }
    }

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
            val opponentAbsent = col("Gegner_Nicht_Angetreten").equals("true", ignoreCase = true) ||
                col("Gegner_Nicht_Angetreten") == "1" ||
                col("Gegner_Nicht_Angetreten").equals("ja", ignoreCase = true)

            val matchId = dao.insertMatchDay(
                MatchDayEntity(
                    dateMillis = dateMillis,
                    opponentTeam = opponent,
                    lane = lane,
                    ownTeamName = defaultOwnTeamName.ifBlank { "Unser Team" },
                    leagueClass = defaultLeagueClass,
                    opponentAbsent = opponentAbsent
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

    suspend fun exportToGoogleSheetCsv(): String {
        val matches = dao.getAllMatchesWithScores()
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)

        fun csvCell(value: Any?): String {
            val str = value?.toString() ?: ""
            return if (str.contains(',') || str.contains('"') || str.contains('\n')) {
                "\"${str.replace("\"", "\"\"")}\""
            } else {
                str
            }
        }

        val header = listOf(
            "ID", "Datum", "Gegnerteam", "Bahn",
            "Spieler1_Name", "Spieler1_Runde1", "Spieler1_Runde2", "Spieler1_Runde3",
            "Spieler2_Name", "Spieler2_Runde1", "Spieler2_Runde2", "Spieler2_Runde3",
            "Spieler3_Name", "Spieler3_Runde1", "Spieler3_Runde2", "Spieler3_Runde3",
            "Spieler4_Name", "Spieler4_Runde1", "Spieler4_Runde2", "Spieler4_Runde3",
            "Spieler5_Name", "Spieler5_Runde1", "Spieler5_Runde2", "Spieler5_Runde3",
            "Gegner1_Runde1", "Gegner1_Runde2", "Gegner1_Runde3",
            "Gegner2_Runde1", "Gegner2_Runde2", "Gegner2_Runde3",
            "Gegner3_Runde1", "Gegner3_Runde2", "Gegner3_Runde3",
            "Gegner4_Runde1", "Gegner4_Runde2", "Gegner4_Runde3",
            "Gegner5_Runde1", "Gegner5_Runde2", "Gegner5_Runde3",
            "Summe_Spieler1", "Summe_Spieler2", "Summe_Spieler3", "Summe_Spieler4", "Summe_Spieler5",
            "Summe_Gegner1", "Summe_Gegner2", "Summe_Gegner3", "Summe_Gegner4", "Summe_Gegner5",
            "Streich_Runde1", "Summe_Runde1", "Streich_Runde2", "Summe_Runde2", "Streich_Runde3", "Summe_Runde3",
            "Streich_Gegner_Runde1", "Summe_Gegner_Runde1",
            "Streich_Gegner_Runde2", "Summe_Gegner_Runde2",
            "Streich_Gegner_Runde3", "Summe_Gegner_Runde3",
            "Summe_Gesamt", "Summe_Gegner_Gesamt",
            "Gegner_Nicht_Angetreten", "Punkte_Team", "Punkte_Gegner"
        )

        return buildString {
            appendLine(header.joinToString(","))
            matches.filter { !it.matchDay.isTraining }.forEach { m ->
                val own = m.scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }
                val opp = m.scores.filter { it.isOpponent }.sortedBy { it.slotIndex }
                val calc = de.ennogrensemann.bowlingscore.domain.BowlingCalculator.calculateMatch(
                    ownPlayers = own.map {
                        de.ennogrensemann.bowlingscore.domain.PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3)
                    },
                    oppPlayers = opp.map {
                        de.ennogrensemann.bowlingscore.domain.PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3)
                    },
                    opponentAbsent = m.matchDay.opponentAbsent
                )

                val row = mutableListOf<Any?>(
                    m.matchDay.id,
                    dateFormat.format(java.util.Date(m.matchDay.dateMillis)),
                    m.matchDay.opponentTeam,
                    m.matchDay.lane
                )
                for (slot in 1..5) {
                    val p = own.find { it.slotIndex == slot }
                    row += p?.playerName ?: ""
                    row += p?.round1 ?: ""
                    row += p?.round2 ?: ""
                    row += p?.round3 ?: ""
                }
                for (slot in 1..5) {
                    val p = opp.find { it.slotIndex == slot }
                    row += p?.round1 ?: ""
                    row += p?.round2 ?: ""
                    row += p?.round3 ?: ""
                }
                for (slot in 1..5) {
                    val p = own.find { it.slotIndex == slot }
                    row += (p?.round1 ?: 0) + (p?.round2 ?: 0) + (p?.round3 ?: 0)
                }
                for (slot in 1..5) {
                    val p = opp.find { it.slotIndex == slot }
                    row += (p?.round1 ?: 0) + (p?.round2 ?: 0) + (p?.round3 ?: 0)
                }
                calc.rounds.forEach { r ->
                    row += r.ownDroppedScore
                    row += r.ownPins
                }
                calc.rounds.forEach { r ->
                    row += r.oppDroppedScore
                    row += r.oppPins
                }
                row += calc.ownTotalPins
                row += calc.oppTotalPins
                row += if (m.matchDay.opponentAbsent) "Ja" else "Nein"
                row += calc.ownTotalPoints
                row += calc.oppTotalPoints

                appendLine(row.joinToString(",") { csvCell(it) })
            }
        }
    }

    data class BackupImportResult(
        val importedMatchesCount: Int,
        val restoredSettings: de.ennogrensemann.bowlingscore.data.preferences.TeamSettings?
    )

    suspend fun exportFullBackupJson(settings: de.ennogrensemann.bowlingscore.data.preferences.TeamSettings): String {
        val matches = dao.getAllMatchesWithScores()
        val players = dao.getAllPlayers()
        val root = org.json.JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val settingsObj = org.json.JSONObject().apply {
            put("ownTeamName", settings.ownTeamName)
            put("leagueClass", settings.leagueClass)
            put("themeMode", settings.themeMode.name)
            put("useDynamicColor", settings.useDynamicColor)
            put("seasonLeagueClasses", org.json.JSONObject(settings.seasonLeagueClasses as Map<*, *>))
        }
        root.put("settings", settingsObj)

        val playersArr = org.json.JSONArray()
        players.forEach { p ->
            playersArr.put(org.json.JSONObject().apply {
                put("name", p.name)
                put("isActive", p.isActive)
            })
        }
        root.put("players", playersArr)

        val matchesArr = org.json.JSONArray()
        matches.forEach { m ->
            val mObj = org.json.JSONObject().apply {
                put("dateMillis", m.matchDay.dateMillis)
                put("opponentTeam", m.matchDay.opponentTeam)
                put("lane", m.matchDay.lane)
                put("ownTeamName", m.matchDay.ownTeamName)
                put("leagueClass", m.matchDay.leagueClass)
                put("opponentAbsent", m.matchDay.opponentAbsent)
                put("isTraining", m.matchDay.isTraining)
                put("trainingGameCount", m.matchDay.trainingGameCount)
            }
            val scoresArr = org.json.JSONArray()
            m.scores.forEach { s ->
                scoresArr.put(org.json.JSONObject().apply {
                    put("isOpponent", s.isOpponent)
                    put("slotIndex", s.slotIndex)
                    put("playerName", s.playerName)
                    put("isSecondTeamSub", s.isSecondTeamSub)
                    if (s.round1 != null) put("round1", s.round1)
                    if (s.round2 != null) put("round2", s.round2)
                    if (s.round3 != null) put("round3", s.round3)
                    if (s.extraRoundsJson.isNotBlank()) put("extraRoundsJson", s.extraRoundsJson)
                })
            }
            mObj.put("scores", scoresArr)
            matchesArr.put(mObj)
        }
        root.put("matches", matchesArr)
        return root.toString(2)
    }

    suspend fun importFullBackupJson(jsonText: String): BackupImportResult {
        val root = org.json.JSONObject(jsonText)
        val playersArr = root.optJSONArray("players")
        val matchesArr = root.optJSONArray("matches")

        val restoredSettings = root.optJSONObject("settings")?.let { sObj ->
            val mode = runCatching {
                de.ennogrensemann.bowlingscore.data.preferences.ThemeMode.valueOf(
                    sObj.optString("themeMode", de.ennogrensemann.bowlingscore.data.preferences.ThemeMode.SYSTEM.name)
                )
            }.getOrDefault(de.ennogrensemann.bowlingscore.data.preferences.ThemeMode.SYSTEM)
            val seasonMap = mutableMapOf<String, String>()
            sObj.optJSONObject("seasonLeagueClasses")?.let { slc ->
                slc.keys().forEach { key -> seasonMap[key] = slc.optString(key, "") }
            }
            de.ennogrensemann.bowlingscore.data.preferences.TeamSettings(
                ownTeamName = sObj.optString("ownTeamName", "Unser Team"),
                leagueClass = sObj.optString("leagueClass", ""),
                seasonLeagueClasses = seasonMap,
                themeMode = mode,
                useDynamicColor = sObj.optBoolean("useDynamicColor", true)
            )
        }

        val parsedPlayers = if (playersArr != null) {
            (0 until playersArr.length()).mapNotNull { i ->
                val obj = playersArr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name").trim()
                if (name.isEmpty()) null else PlayerEntity(name = name, isActive = obj.optBoolean("isActive", true))
            }
        } else {
            emptyList()
        }

        data class ParsedMatch(val entity: MatchDayEntity, val scores: List<PlayerScoreEntity>)
        val parsedMatches = mutableListOf<ParsedMatch>()
        if (matchesArr != null) {
            for (i in 0 until matchesArr.length()) {
                val mObj = matchesArr.optJSONObject(i) ?: continue
                val opponent = mObj.optString("opponentTeam").trim()
                if (opponent.isEmpty()) continue

                val entity = MatchDayEntity(
                    dateMillis = mObj.optLong("dateMillis", System.currentTimeMillis()),
                    opponentTeam = opponent,
                    lane = mObj.optInt("lane", 1),
                    ownTeamName = mObj.optString("ownTeamName", "Unser Team"),
                    leagueClass = mObj.optString("leagueClass", ""),
                    opponentAbsent = mObj.optBoolean("opponentAbsent", false),
                    isTraining = mObj.optBoolean("isTraining", false),
                    trainingGameCount = mObj.optInt("trainingGameCount", 3).coerceIn(1, 10)
                )
                val scoresArr = mObj.optJSONArray("scores")
                val scores = if (scoresArr != null) {
                    (0 until scoresArr.length()).mapNotNull { j ->
                        val sObj = scoresArr.optJSONObject(j) ?: return@mapNotNull null
                        PlayerScoreEntity(
                            matchDayId = 0,
                            isOpponent = sObj.optBoolean("isOpponent", false),
                            slotIndex = sObj.optInt("slotIndex", 1),
                            playerName = sObj.optString("playerName", ""),
                            isSecondTeamSub = sObj.optBoolean("isSecondTeamSub", false),
                            round1 = if (sObj.has("round1")) sObj.optInt("round1") else null,
                            round2 = if (sObj.has("round2")) sObj.optInt("round2") else null,
                            round3 = if (sObj.has("round3")) sObj.optInt("round3") else null,
                            extraRoundsJson = sObj.optString("extraRoundsJson", "")
                        )
                    }
                } else {
                    emptyList()
                }
                parsedMatches += ParsedMatch(entity, scores)
            }
        }

        // Vorhandene In-App-Daten vollständig ersetzen
        dao.deleteAllMatchDays()
        dao.deleteAllPlayers()
        if (parsedPlayers.isNotEmpty()) {
            dao.insertPlayers(parsedPlayers)
        }
        parsedMatches.forEach { pm ->
            val matchId = dao.insertMatchDay(pm.entity)
            if (pm.scores.isNotEmpty()) {
                dao.insertScores(pm.scores.map { it.copy(matchDayId = matchId) })
            }
        }
        return BackupImportResult(parsedMatches.size, restoredSettings)
    }
}
