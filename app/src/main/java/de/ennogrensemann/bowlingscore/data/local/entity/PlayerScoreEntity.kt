package de.ennogrensemann.bowlingscore.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "player_scores",
    foreignKeys = [
        ForeignKey(
            entity = MatchDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchDayId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("matchDayId")]
)
data class PlayerScoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchDayId: Long,
    val isOpponent: Boolean,
    val slotIndex: Int, // 1..5
    val playerName: String,
    val isSecondTeamSub: Boolean = false,
    val round1: Int? = null,
    val round2: Int? = null,
    val round3: Int? = null
)
