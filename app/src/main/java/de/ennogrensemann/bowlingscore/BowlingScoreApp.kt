package de.ennogrensemann.bowlingscore

import android.app.Application
import de.ennogrensemann.bowlingscore.data.local.BowlingDatabase
import de.ennogrensemann.bowlingscore.data.preferences.SettingsDataStore
import de.ennogrensemann.bowlingscore.data.repository.BowlingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BowlingScoreApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { BowlingDatabase.getInstance(this) }
    val repository by lazy { BowlingRepository(database.bowlingDao()) }
    val settingsDataStore by lazy { SettingsDataStore(this) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureDefaultPlayers()
        }
    }
}
