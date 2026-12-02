package de.ennogrensemann.bowlingscore.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import de.ennogrensemann.bowlingscore.data.local.entity.MatchDayEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity

@Database(
    entities = [
        PlayerEntity::class,
        MatchDayEntity::class,
        PlayerScoreEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BowlingDatabase : RoomDatabase() {
    abstract fun bowlingDao(): BowlingDao

    companion object {
        @Volatile
        private var INSTANCE: BowlingDatabase? = null

        fun getInstance(context: Context): BowlingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BowlingDatabase::class.java,
                    "bowling_score.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
