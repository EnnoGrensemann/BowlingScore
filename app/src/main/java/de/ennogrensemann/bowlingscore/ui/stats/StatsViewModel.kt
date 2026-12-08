package de.ennogrensemann.bowlingscore.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.ennogrensemann.bowlingscore.data.repository.BowlingRepository
import de.ennogrensemann.bowlingscore.domain.BowlingCalculator
import de.ennogrensemann.bowlingscore.domain.PlayerRoundInput
import de.ennogrensemann.bowlingscore.domain.SeasonUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PlayerStatsUi(
    val name: String,
    val gamesPlayed: Int,
    val averagePins: Double,
    val highGame: Int,
    val bestSeries: Int,
    val droppedCount: Int
)

data class TeamTrendPoint(
    val label: String,
    val round1Pins: Int,
    val round2Pins: Int,
    val round3Pins: Int,
    val ownTotalPins: Int,
    val oppTotalPins: Int
)

data class StatsUiState(
    val selectedSeason: String = SeasonUtils.currentSeasonKey(),
    val availableSeasons: List<String> = listOf(SeasonUtils.currentSeasonKey()),
    val totalMatches: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val totalPointsFor: Int = 0,
    val totalPointsAgainst: Int = 0,
    val avgTeamGamePins: Double = 0.0,
    val trendPoints: List<TeamTrendPoint> = emptyList(),
    val playerStats: List<PlayerStatsUi> = emptyList()
)

class StatsViewModel(repository: BowlingRepository) : ViewModel() {

    private val selectedSeason = MutableStateFlow(SeasonUtils.currentSeasonKey())

    fun onSelectSeason(seasonKey: String) {
        selectedSeason.value = seasonKey
    }

    val uiState: StateFlow<StatsUiState> = combine(
        repository.observeAllMatches(),
        selectedSeason
    ) { allMatches, season ->
        val leagueMatches = allMatches.filter { !it.matchDay.isTraining }
        val seasons = SeasonUtils.availableSeasons(leagueMatches.map { it.matchDay.dateMillis })
        val matches = if (season == "ALLE") {
            leagueMatches
        } else {
            leagueMatches.filter { SeasonUtils.seasonKeyForDate(it.matchDay.dateMillis) == season }
        }

        if (matches.isEmpty()) {
            StatsUiState(
                selectedSeason = season,
                availableSeasons = seasons
            )
        } else {
            var wins = 0
            var draws = 0
            var losses = 0
            var ptsFor = 0
            var ptsAgainst = 0
            var teamGamePinsSum = 0
            var evaluatedGamesCount = 0
            var evaluatedMatches = 0

            val trend = mutableListOf<TeamTrendPoint>()

            data class MutablePlayerAcc(
                var games: Int = 0,
                var pinsSum: Int = 0,
                var highGame: Int = 0,
                var bestSeries: Int = 0,
                var dropped: Int = 0
            )
            val playerMap = mutableMapOf<String, MutablePlayerAcc>()

            matches.sortedBy { it.matchDay.dateMillis }.forEach { match ->
                val own = match.scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }
                val opp = match.scores.filter { it.isOpponent }.sortedBy { it.slotIndex }
                val calc = BowlingCalculator.calculateMatch(
                    ownPlayers = own.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
                    oppPlayers = opp.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
                    opponentAbsent = match.matchDay.opponentAbsent
                )

                if (calc.isMatchEvaluated) {
                    evaluatedMatches++
                    ptsFor += calc.ownTotalPoints
                    ptsAgainst += calc.oppTotalPoints
                    calc.rounds.filter { it.isEvaluated }.forEach { r ->
                        teamGamePinsSum += r.ownPins
                        evaluatedGamesCount++
                    }
                    when {
                        calc.ownTotalPoints > calc.oppTotalPoints -> wins++
                        calc.ownTotalPoints < calc.oppTotalPoints -> losses++
                        else -> draws++
                    }
                    trend += TeamTrendPoint(
                        label = match.matchDay.opponentTeam.take(8),
                        round1Pins = calc.rounds[0].ownPins,
                        round2Pins = calc.rounds[1].ownPins,
                        round3Pins = calc.rounds[2].ownPins,
                        ownTotalPins = calc.ownTotalPins,
                        oppTotalPins = calc.oppTotalPins
                    )
                }

                own.forEach { p ->
                    val games = listOfNotNull(p.round1, p.round2, p.round3)
                    if (games.isNotEmpty() && p.playerName.isNotBlank() && !p.playerName.startsWith("Spieler ")) {
                        val acc = playerMap.getOrPut(p.playerName.trim()) { MutablePlayerAcc() }
                        acc.games += games.size
                        acc.pinsSum += games.sum()
                        acc.highGame = maxOf(acc.highGame, games.max())
                        if (games.size == 3) {
                            acc.bestSeries = maxOf(acc.bestSeries, games.sum())
                        }
                        if (calc.rounds[0].ownDroppedSlot == p.slotIndex) acc.dropped++
                        if (calc.rounds[1].ownDroppedSlot == p.slotIndex) acc.dropped++
                        if (calc.rounds[2].ownDroppedSlot == p.slotIndex) acc.dropped++
                    }
                }
            }

            val leaderboard = playerMap.map { (name, acc) ->
                PlayerStatsUi(
                    name = name,
                    gamesPlayed = acc.games,
                    averagePins = if (acc.games > 0) acc.pinsSum.toDouble() / acc.games else 0.0,
                    highGame = acc.highGame,
                    bestSeries = acc.bestSeries,
                    droppedCount = acc.dropped
                )
            }.sortedByDescending { it.averagePins }

            StatsUiState(
                selectedSeason = season,
                availableSeasons = seasons,
                totalMatches = evaluatedMatches,
                wins = wins,
                draws = draws,
                losses = losses,
                totalPointsFor = ptsFor,
                totalPointsAgainst = ptsAgainst,
                avgTeamGamePins = if (evaluatedGamesCount > 0) teamGamePinsSum.toDouble() / evaluatedGamesCount else 0.0,
                trendPoints = trend.takeLast(12),
                playerStats = leaderboard
            )
        }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState()
        )

    class Factory(private val repository: BowlingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StatsViewModel(repository) as T
        }
    }
}
