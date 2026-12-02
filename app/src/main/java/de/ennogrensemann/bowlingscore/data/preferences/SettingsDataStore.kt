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
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bowling_settings")

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

data class TeamSettings(
    val ownTeamName: String = "Unser Team",
    val leagueClass: String = "",
    val seasonLeagueClasses: Map<String, String> = emptyMap(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true
) {
    fun leagueClassForSeason(seasonKey: String): String {
        return seasonLeagueClasses[seasonKey]?.takeIf { it.isNotBlank() } ?: leagueClass
    }
}

class SettingsDataStore(private val context: Context) {

    private val keyOwnTeamName = stringPreferencesKey("own_team_name")
    private val keyLeagueClass = stringPreferencesKey("league_class")
    private val keySeasonLeagueClasses = stringPreferencesKey("season_league_classes")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyUseDynamicColor = booleanPreferencesKey("use_dynamic_color")

    val settings: Flow<TeamSettings> = context.dataStore.data.map { prefs ->
        val mode = runCatching {
            ThemeMode.valueOf(prefs[keyThemeMode] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        val seasonMap = parseSeasonMap(prefs[keySeasonLeagueClasses])

        TeamSettings(
            ownTeamName = prefs[keyOwnTeamName] ?: "Unser Team",
            leagueClass = prefs[keyLeagueClass] ?: "",
            seasonLeagueClasses = seasonMap,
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

    suspend fun updateSeasonLeagueClass(seasonKey: String, leagueClass: String) {
        context.dataStore.edit { prefs ->
            val current = parseSeasonMap(prefs[keySeasonLeagueClasses]).toMutableMap()
            val trimmed = leagueClass.trim()
            if (trimmed.isEmpty()) {
                current.remove(seasonKey)
            } else {
                current[seasonKey] = trimmed
            }
            prefs[keySeasonLeagueClasses] = JSONObject(current as Map<*, *>).toString()
        }
    }

    suspend fun updateAppearance(themeMode: ThemeMode, useDynamicColor: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyThemeMode] = themeMode.name
            prefs[keyUseDynamicColor] = useDynamicColor
        }
    }

    suspend fun restoreAllSettings(settings: TeamSettings) {
        context.dataStore.edit { prefs ->
            prefs[keyOwnTeamName] = settings.ownTeamName.trim().ifEmpty { "Unser Team" }
            prefs[keyLeagueClass] = settings.leagueClass.trim()
            prefs[keySeasonLeagueClasses] = JSONObject(settings.seasonLeagueClasses as Map<*, *>).toString()
            prefs[keyThemeMode] = settings.themeMode.name
            prefs[keyUseDynamicColor] = settings.useDynamicColor
        }
    }

    private fun parseSeasonMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            obj.keys().forEach { key ->
                result[key] = obj.optString(key, "")
            }
            result
        }.getOrDefault(emptyMap())
    }
}
