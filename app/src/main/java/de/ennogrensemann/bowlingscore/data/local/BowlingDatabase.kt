package de.ennogrensemann.bowlingscore.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import de.ennogrensemann.bowlingscore.data.local.entity.MatchDayEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity

@Database(
    entities = [
        PlayerEntity::class,
        MatchDayEntity::class,
        PlayerScoreEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class BowlingDatabase : RoomDatabase() {
    abstract fun bowlingDao(): BowlingDao

    companion object {
        @Volatile
        private var INSTANCE: BowlingDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE match_days ADD COLUMN opponentAbsent INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE match_days ADD COLUMN isTraining INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE match_days ADD COLUMN trainingGameCount INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE player_scores ADD COLUMN extraRoundsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): BowlingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BowlingDatabase::class.java,
                    "bowling_score.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
        }
    }
}
