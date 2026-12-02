package de.ennogrensemann.bowlingscore.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bowling_settings")

data class TeamSettings(
    val ownTeamName: String = "Unser Team",
    val leagueClass: String = ""
)

class SettingsDataStore(private val context: Context) {

    private val keyOwnTeamName = stringPreferencesKey("own_team_name")
    private val keyLeagueClass = stringPreferencesKey("league_class")

    val settings: Flow<TeamSettings> = context.dataStore.data.map { prefs ->
        TeamSettings(
            ownTeamName = prefs[keyOwnTeamName] ?: "Unser Team",
            leagueClass = prefs[keyLeagueClass] ?: ""
        )
    }

    suspend fun updateSettings(ownTeamName: String, leagueClass: String) {
        context.dataStore.edit { prefs ->
            prefs[keyOwnTeamName] = ownTeamName.trim().ifEmpty { "Unser Team" }
            prefs[keyLeagueClass] = leagueClass.trim()
        }
    }
}
