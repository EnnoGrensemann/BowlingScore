package de.ennogrensemann.bowlingscore.ui.matchdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.ennogrensemann.bowlingscore.data.local.MatchDayWithScores
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity
import de.ennogrensemann.bowlingscore.data.preferences.SettingsDataStore
import de.ennogrensemann.bowlingscore.data.preferences.TeamSettings
import de.ennogrensemann.bowlingscore.data.repository.BowlingRepository
import de.ennogrensemann.bowlingscore.domain.BowlingCalculator
import de.ennogrensemann.bowlingscore.domain.MatchCalculation
import de.ennogrensemann.bowlingscore.domain.PlayerRoundInput
import de.ennogrensemann.bowlingscore.domain.SeasonUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MatchDetailUiState(
    val match: MatchDayWithScores? = null,
    val ownScores: List<PlayerScoreEntity> = emptyList(),
    val oppScores: List<PlayerScoreEntity> = emptyList(),
    val calculation: MatchCalculation? = null,
    val rosterPlayers: List<PlayerEntity> = emptyList(),
    val knownOpponents: List<String> = emptyList(),
    val settings: TeamSettings = TeamSettings(),
    val isLoading: Boolean = true
)

class MatchDetailViewModel(
    private val matchId: Long,
    private val repository: BowlingRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    val uiState: StateFlow<MatchDetailUiState> = combine(
        repository.observeMatch(matchId),
        repository.observeAllPlayers(),
        repository.observeAllMatches(),
        settingsDataStore.settings
    ) { match, players, allMatches, settings ->
        if (match == null) {
            MatchDetailUiState(isLoading = false)
        } else {
            val own = match.scores.filter { !it.isOpponent }.sortedBy { it.slotIndex }
            val opp = match.scores.filter { it.isOpponent }.sortedBy { it.slotIndex }
            val calc = BowlingCalculator.calculateMatch(
                ownPlayers = own.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
                oppPlayers = opp.map { PlayerRoundInput(it.slotIndex, it.playerName, it.round1, it.round2, it.round3) },
                opponentAbsent = match.matchDay.opponentAbsent
            )
            MatchDetailUiState(
                match = match,
                ownScores = own,
                oppScores = opp,
                calculation = calc,
                rosterPlayers = players.filter { it.isActive },
                knownOpponents = allMatches.map { it.matchDay.opponentTeam }.distinct().sorted(),
                settings = settings,
                isLoading = false
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MatchDetailUiState()
    )

    fun setOpponentAbsent(absent: Boolean) {
        val current = uiState.value.match?.matchDay ?: return
        viewModelScope.launch {
            repository.updateMatchDay(current.copy(opponentAbsent = absent))
        }
    }

    fun updateMatchDetails(
        dateMillis: Long,
        opponentTeam: String,
        lane: Int,
        ownPlayerNames: List<String>
    ) {
        viewModelScope.launch {
            val seasonKey = SeasonUtils.seasonKeyForDate(dateMillis)
            val leagueClass = uiState.value.settings.leagueClassForSeason(seasonKey)
            repository.updateMatchDetails(
                matchId = matchId,
                dateMillis = dateMillis,
                opponentTeam = opponentTeam,
                lane = lane,
                leagueClass = leagueClass,
                ownPlayerNames = ownPlayerNames
            )
        }
    }

    fun updateTrainingDetails(
        dateMillis: Long,
        title: String,
        lane: Int,
        gameCount: Int,
        playerNames: List<String>
    ) {
        viewModelScope.launch {
            repository.updateTrainingDetails(
                matchId = matchId,
                dateMillis = dateMillis,
                title = title,
                lane = lane,
                gameCount = gameCount,
                playerNames = playerNames
            )
        }
    }

    fun updateRoundScore(score: PlayerScoreEntity, roundNumber: Int, newValue: Int?) {
        val clamped = newValue?.coerceIn(0, 300)
        val updated = score.withRoundScore(roundNumber, clamped)
        viewModelScope.launch {
            repository.updateScore(updated)
        }
    }

    fun updatePlayerName(score: PlayerScoreEntity, newName: String) {
        viewModelScope.launch {
            repository.updateScore(score.copy(playerName = newName))
        }
    }

    fun toggleSecondTeamSub(score: PlayerScoreEntity) {
        viewModelScope.launch {
            repository.updateScore(score.copy(isSecondTeamSub = !score.isSecondTeamSub))
        }
    }

    fun deleteMatch(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteMatchDay(matchId)
            onDeleted()
        }
    }

    class Factory(
        private val matchId: Long,
        private val repository: BowlingRepository,
        private val settingsDataStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MatchDetailViewModel(matchId, repository, settingsDataStore) as T
        }
    }
}
