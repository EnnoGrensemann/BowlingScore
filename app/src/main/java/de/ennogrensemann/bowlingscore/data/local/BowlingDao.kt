package de.ennogrensemann.bowlingscore.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import de.ennogrensemann.bowlingscore.data.local.entity.MatchDayEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerEntity
import de.ennogrensemann.bowlingscore.data.local.entity.PlayerScoreEntity
import kotlinx.coroutines.flow.Flow

data class MatchDayWithScores(
    @Embedded val matchDay: MatchDayEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "matchDayId"
    )
    val scores: List<PlayerScoreEntity>
)

@Dao
interface BowlingDao {

    @Transaction
    @Query("SELECT * FROM match_days ORDER BY dateMillis DESC, id DESC")
    fun observeAllMatchesWithScores(): Flow<List<MatchDayWithScores>>

    @Transaction
    @Query("SELECT * FROM match_days ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllMatchesWithScores(): List<MatchDayWithScores>

    @Query("SELECT * FROM players ORDER BY name ASC")
    suspend fun getAllPlayers(): List<PlayerEntity>

    @Transaction
    @Query("SELECT * FROM match_days WHERE id = :matchId")
    fun observeMatchWithScores(matchId: Long): Flow<MatchDayWithScores?>

    @Transaction
    @Query("SELECT * FROM match_days WHERE id = :matchId")
    suspend fun getMatchWithScores(matchId: Long): MatchDayWithScores?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchDay(matchDay: MatchDayEntity): Long

    @Update
    suspend fun updateMatchDay(matchDay: MatchDayEntity)

    @Update
    suspend fun updateMatchDays(matchDays: List<MatchDayEntity>)

    @Query("SELECT * FROM match_days")
    suspend fun getAllMatchDays(): List<MatchDayEntity>

    @Query("DELETE FROM match_days WHERE id = :matchId")
    suspend fun deleteMatchDay(matchId: Long)

    @Query("DELETE FROM match_days")
    suspend fun deleteAllMatchDays()

    @Query("DELETE FROM players")
    suspend fun deleteAllPlayers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScores(scores: List<PlayerScoreEntity>)

    @Update
    suspend fun updateScore(score: PlayerScoreEntity)

    @Query("DELETE FROM player_scores WHERE id = :scoreId")
    suspend fun deleteScoreById(scoreId: Long)

    @Query("SELECT * FROM players ORDER BY name ASC")
    fun observeAllPlayers(): Flow<List<PlayerEntity>>

    @Query("SELECT COUNT(*) FROM players")
    suspend fun getPlayerCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlayer(player: PlayerEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlayers(players: List<PlayerEntity>)

    @Update
    suspend fun updatePlayer(player: PlayerEntity)

    @Query("DELETE FROM players WHERE id = :playerId")
    suspend fun deletePlayer(playerId: Long)
}
