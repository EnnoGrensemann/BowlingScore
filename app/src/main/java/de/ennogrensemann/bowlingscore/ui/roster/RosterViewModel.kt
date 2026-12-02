package de.ennogrensemann.bowlingscore.ui.roster

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.preferences.SettingsDataStore
import de.ennogrensemann.bowlingscore.data.preferences.TeamSettings
import de.ennogrensemann.bowlingscore.data.repository.BowlingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RosterUiState(
    val players: List<PlayerEntity> = emptyList(),
    val settings: TeamSettings = TeamSettings(),
    val importMessage: String? = null
)

class RosterViewModel(
    private val repository: BowlingRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val importMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RosterUiState> = combine(
        repository.observeAllPlayers(),
        settingsDataStore.settings,
        importMessage
    ) { players, settings, msg ->
        RosterUiState(
            players = players,
            settings = settings,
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
        }
    }

    fun updateAppearance(themeMode: de.ennogrensemann.bowlingscore.data.preferences.ThemeMode, useDynamicColor: Boolean) {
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
            val json = repository.exportFullBackupJson()
            onReady(json)
        }
    }

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            val count = runCatching { repository.importFullBackupJson(jsonText) }.getOrElse { -1 }
            importMessage.value = when {
                count > 0 -> "$count Spieltag(e) aus Backup wiederhergestellt."
                count == 0 -> "Backup enthielt keine Spieltage (Kader wurde aktualisiert)."
                else -> "Fehler beim Lesen der Backup-Datei."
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
