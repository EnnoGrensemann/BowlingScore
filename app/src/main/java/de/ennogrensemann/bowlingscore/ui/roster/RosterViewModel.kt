package de.ennogrensemann.bowlingscore.ui.roster

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.preferences.SettingsDataStore
import de.ennogrensemann.bowlingscore.data.preferences.TeamSettings
import de.ennogrensemann.bowlingscore.data.preferences.ThemeMode
import de.ennogrensemann.bowlingscore.data.repository.BowlingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import de.ennogrensemann.bowlingscore.domain.SeasonUtils

data class RosterUiState(
    val players: List<PlayerEntity> = emptyList(),
    val settings: TeamSettings = TeamSettings(),
    val availableSeasons: List<String> = listOf(SeasonUtils.currentSeasonKey()),
    val importMessage: String? = null
)

class RosterViewModel(
    private val repository: BowlingRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val importMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RosterUiState> = combine(
        repository.observeAllPlayers(),
        repository.observeAllMatches(),
        settingsDataStore.settings,
        importMessage
    ) { players, matches, settings, msg ->
        val seasons = SeasonUtils.availableSeasons(matches.map { it.matchDay.dateMillis })
        RosterUiState(
            players = players,
            settings = settings,
            availableSeasons = seasons,
            importMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RosterUiState()
    )

    fun saveSettings(ownTeamName: String, leagueClass: String) {
        viewModelScope.launch {
            settingsDataStore.updateSettings(ownTeamName, leagueClass)
            val updated = uiState.value.settings.copy(
                ownTeamName = ownTeamName.trim().ifEmpty { "Unser Team" },
                leagueClass = leagueClass.trim()
            )
            repository.syncTeamAndLeagueToExistingMatches(updated)
        }
    }

    fun saveSeasonLeagueClass(seasonKey: String, leagueClass: String) {
        viewModelScope.launch {
            settingsDataStore.updateSeasonLeagueClass(seasonKey, leagueClass)
            val currentMap = uiState.value.settings.seasonLeagueClasses.toMutableMap()
            val trimmed = leagueClass.trim()
            if (trimmed.isEmpty()) currentMap.remove(seasonKey) else currentMap[seasonKey] = trimmed
            val updated = uiState.value.settings.copy(seasonLeagueClasses = currentMap)
            repository.syncTeamAndLeagueToExistingMatches(updated)
        }
    }

    fun updateAppearance(themeMode: ThemeMode, useDynamicColor: Boolean) {
        viewModelScope.launch {
            settingsDataStore.updateAppearance(themeMode, useDynamicColor)
        }
    }

    fun addPlayer(name: String) {
        viewModelScope.launch {
            repository.addPlayer(name)
        }
    }

    fun deletePlayer(playerId: Long) {
        viewModelScope.launch {
            repository.deletePlayer(playerId)
        }
    }

    fun importCsv(csvText: String) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val count = repository.importFromGoogleSheetCsv(
                csvText = csvText,
                defaultOwnTeamName = settings.ownTeamName,
                defaultLeagueClass = settings.leagueClass
            )
            importMessage.value = if (count > 0) {
                "$count Spieltag(e) aus CSV importiert."
            } else {
                "Keine gültigen Spieltage in der CSV-Datei gefunden."
            }
        }
    }

    fun exportCsv(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val csv = repository.exportToGoogleSheetCsv()
            onReady(csv)
        }
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportFullBackupJson(uiState.value.settings)
            onReady(json)
        }
    }

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            val result = runCatching { repository.importFullBackupJson(jsonText) }.getOrNull()
            if (result == null) {
                importMessage.value = "Fehler beim Lesen der Backup-Datei."
                return@launch
            }
            result.restoredSettings?.let { settingsDataStore.restoreAllSettings(it) }
            importMessage.value = when {
                result.importedMatchesCount > 0 -> "${result.importedMatchesCount} Spieltag(e) & Einstellungen wiederhergestellt."
                else -> "Kader & Einstellungen aus Backup wiederhergestellt."
            }
        }
    }

    fun clearImportMessage() {
        importMessage.value = null
    }

    class Factory(
        private val repository: BowlingRepository,
        private val settingsDataStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RosterViewModel(repository, settingsDataStore) as T
        }
    }
}
