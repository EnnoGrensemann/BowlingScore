package de.ennogrensemann.bowlingscore.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bowling_settings")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class TeamSettings(
    val ownTeamName: String = "Unser Team",
    val leagueClass: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true
)

class SettingsDataStore(private val context: Context) {

    private val keyOwnTeamName = stringPreferencesKey("own_team_name")
    private val keyLeagueClass = stringPreferencesKey("league_class")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyUseDynamicColor = booleanPreferencesKey("use_dynamic_color")

    val settings: Flow<TeamSettings> = context.dataStore.data.map { prefs ->
        val mode = runCatching {
            ThemeMode.valueOf(prefs[keyThemeMode] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        TeamSettings(
            ownTeamName = prefs[keyOwnTeamName] ?: "Unser Team",
            leagueClass = prefs[keyLeagueClass] ?: "",
            themeMode = mode,
            useDynamicColor = prefs[keyUseDynamicColor] ?: true
        )
    }

    suspend fun updateSettings(ownTeamName: String, leagueClass: String) {
        context.dataStore.edit { prefs ->
            prefs[keyOwnTeamName] = ownTeamName.trim().ifEmpty { "Unser Team" }
            prefs[keyLeagueClass] = leagueClass.trim()
        }
    }

    suspend fun updateAppearance(themeMode: ThemeMode, useDynamicColor: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyThemeMode] = themeMode.name
            prefs[keyUseDynamicColor] = useDynamicColor
        }
    }
}
