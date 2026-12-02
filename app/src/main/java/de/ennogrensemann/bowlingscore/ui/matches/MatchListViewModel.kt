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

data class MatchListItemUi(
    val matchId: Long,
    val dateMillis: Long,
    val opponentTeam: String,
    val ownTeamName: String,
    val lane: Int,
    val opponentAbsent: Boolean,
    val calculation: MatchCalculation
)

data class MatchListUiState(
    val matches: List<MatchListItemUi> = emptyList(),
    val searchQuery: String = "",
    val rosterPlayers: List<PlayerEntity> = emptyList(),
    val knownOpponents: List<String> = emptyList(),
    val settings: TeamSettings = TeamSettings()
)

class MatchListViewModel(
    private val repository: BowlingRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<MatchListUiState> = combine(
        repository.observeAllMatches(),
        repository.observeAllPlayers(),
        settingsDataStore.settings,
        searchQuery
    ) { matches, players, settings, query ->
        val filtered = if (query.isBlank()) {
            matches
        } else {
            matches.filter {
                it.matchDay.opponentTeam.contains(query, ignoreCase = true) ||
                    it.matchDay.leagueClass.contains(query, ignoreCase = true)
            }
        }

        val items = filtered.map { m -> m.toUiItem() }
        val opponents = matches.map { it.matchDay.opponentTeam }.distinct().sorted()

        MatchListUiState(
            matches = items,
            searchQuery = query,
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

    fun createMatchDay(
        dateMillis: Long,
        opponentTeam: String,
        lane: Int,
        ownPlayerNames: List<String>,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val id = repository.createMatchDay(
                dateMillis = dateMillis,
                opponentTeam = opponentTeam,
                lane = lane,
                ownTeamName = settings.ownTeamName,
                leagueClass = settings.leagueClass,
                ownPlayerNames = ownPlayerNames
            )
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
        return MatchListItemUi(
            matchId = matchDay.id,
            dateMillis = matchDay.dateMillis,
            opponentTeam = matchDay.opponentTeam,
            ownTeamName = matchDay.ownTeamName,
            lane = matchDay.lane,
            opponentAbsent = matchDay.opponentAbsent,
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
