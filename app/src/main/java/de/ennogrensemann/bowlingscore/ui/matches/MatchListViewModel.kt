package de.ennogrensemann.bowlingscore.ui.matches

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.ennogrensemann.bowlingscore.data.local.MatchDayWithScores
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.preferences.SettingsDataStore
import de.ennogrensemann.bowlingscore.data.preferences.TeamSettings
import de.ennogrensemann.bowlingscore.data.repository.BowlingRepository
import de.ennogrensemann.bowlingscore.domain.BowlingCalculator
import de.ennogrensemann.bowlingscore.domain.MatchCalculation
import de.ennogrensemann.bowlingscore.domain.PlayerRoundInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import de.ennogrensemann.bowlingscore.domain.SeasonUtils

data class MatchListItemUi(
    val matchId: Long,
    val dateMillis: Long,
    val seasonKey: String,
    val opponentTeam: String,
    val ownTeamName: String,
    val lane: Int,
    val opponentAbsent: Boolean,
    val isTraining: Boolean,
    val trainingGameCount: Int,
    val trainingPlayerCount: Int,
    val trainingTotalPins: Int,
    val calculation: MatchCalculation
)

data class MatchListUiState(
    val matches: List<MatchListItemUi> = emptyList(),
    val searchQuery: String = "",
    val selectedSeason: String = SeasonUtils.currentSeasonKey(),
    val availableSeasons: List<String> = listOf(SeasonUtils.currentSeasonKey()),
    val rosterPlayers: List<PlayerEntity> = emptyList(),
    val knownOpponents: List<String> = emptyList(),
    val settings: TeamSettings = TeamSettings()
)

class MatchListViewModel(
    private val repository: BowlingRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedSeason = MutableStateFlow(SeasonUtils.currentSeasonKey())

    val uiState: StateFlow<MatchListUiState> = combine(
        repository.observeAllMatches(),
        repository.observeAllPlayers(),
        settingsDataStore.settings,
        searchQuery,
        selectedSeason
    ) { matches, players, settings, query, season ->
        val seasons = SeasonUtils.availableSeasons(
            matches.filter { !it.matchDay.isTraining }.map { it.matchDay.dateMillis }
        )
        val bySeason = when (season) {
            "ALLE" -> matches
            "TRAINING" -> matches.filter { it.matchDay.isTraining }
            else -> matches.filter { !it.matchDay.isTraining && SeasonUtils.seasonKeyForDate(it.matchDay.dateMillis) == season }
        }
        val filtered = if (query.isBlank()) {
            bySeason
        } else {
            bySeason.filter {
                it.matchDay.opponentTeam.contains(query, ignoreCase = true) ||
                    it.matchDay.leagueClass.contains(query, ignoreCase = true)
            }
        }

        val items = filtered.map { m -> m.toUiItem() }
        val opponents = matches.filter { !it.matchDay.isTraining }.map { it.matchDay.opponentTeam }.distinct().sorted()

        MatchListUiState(
            matches = items,
            searchQuery = query,
            selectedSeason = season,
            availableSeasons = seasons,
            rosterPlayers = players.filter { it.isActive },
            knownOpponents = opponents,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MatchListUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onSelectSeason(seasonKey: String) {
        selectedSeason.value = seasonKey
    }

    fun createMatchDay(
        dateMillis: Long,
        opponentTeam: String,
        lane: Int,
        ownPlayerNames: List<String>,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val seasonKey = SeasonUtils.seasonKeyForDate(dateMillis)
            val id = repository.createMatchDay(
                dateMillis = dateMillis,
                opponentTeam = opponentTeam,
                lane = lane,
                ownTeamName = settings.ownTeamName,
                leagueClass = settings.leagueClassForSeason(seasonKey),
                ownPlayerNames = ownPlayerNames
            )
            selectedSeason.value = seasonKey
            onCreated(id)
        }
    }

    fun createTrainingSession(
        dateMillis: Long,
        title: String,
        lane: Int,
        gameCount: Int,
        playerNames: List<String>,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val id = repository.createTrainingSession(
                dateMillis = dateMillis,
                title = title,
                lane = lane,
                gameCount = gameCount,
                playerNames = playerNames
            )
            selectedSeason.value = "TRAINING"
            onCreated(id)
        }
    }

    private fun MatchDayWithScores.toUiItem(): MatchListItemUi {
        val own = scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }
        val opp = scores.filter { it.isOpponent }.sortedBy { it.slotIndex }
        val calc = BowlingCalculator.calculateMatch(
            ownPlayers = own.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
            oppPlayers = opp.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
            opponentAbsent = matchDay.opponentAbsent
        )
        val trainingTotal = if (matchDay.isTraining) {
            own.sumOf { it.totalForGames(matchDay.trainingGameCount) }
        } else 0

        return MatchListItemUi(
            matchId = matchDay.id,
            dateMillis = matchDay.dateMillis,
            seasonKey = SeasonUtils.seasonKeyForDate(matchDay.dateMillis),
            opponentTeam = matchDay.opponentTeam,
            ownTeamName = matchDay.ownTeamName,
            lane = matchDay.lane,
            opponentAbsent = matchDay.opponentAbsent,
            isTraining = matchDay.isTraining,
            trainingGameCount = matchDay.trainingGameCount,
            trainingPlayerCount = own.size,
            trainingTotalPins = trainingTotal,
            calculation = calc
        )
    }

    class Factory(
        private val repository: BowlingRepository,
        private val settingsDataStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MatchListViewModel(repository, settingsDataStore) as T
        }
    }
}
