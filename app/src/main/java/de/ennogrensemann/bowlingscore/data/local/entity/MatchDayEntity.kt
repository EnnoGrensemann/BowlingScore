package de.ennogrensemann.bowlingscore.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "match_days")
data class MatchDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateMillis: Long,
    val opponentTeam: String,
    val lane: Int = 1,
    val ownTeamName: String = "Unser Team",
    val leagueClass: String = "",
    val opponentAbsent: Boolean = false,
    val isTraining: Boolean = false,
    val trainingGameCount: Int = 3
)
