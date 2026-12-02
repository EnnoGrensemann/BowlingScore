package de.ennogrensemann.bowlingscore.domain

data class PlayerRoundInput(
    val slotIndex: Int,
    val playerName: String,
    val round1: Int?,
    val round2: Int?,
    val round3: Int?
) {
    val totalPins: Int
        get() = (round1 ?: 0) + (round2 ?: 0) + (round3 ?: 0)

    val playedGamesCount: Int
        get() = listOfNotNull(round1, round2, round3).size
}

data class RoundCalculation(
    val roundNumber: Int,
    val ownPins: Int,
    val ownDroppedSlot: Int?,
    val ownDroppedScore: Int,
    val oppPins: Int,
    val oppDroppedSlot: Int?,
    val oppDroppedScore: Int,
    val ownPoints: Int,
    val oppPoints: Int,
    val isEvaluated: Boolean
)

data class MatchCalculation(
    val rounds: List<RoundCalculation>,
    val ownTotalPins: Int,
    val oppTotalPins: Int,
    val ownTotalPoints: Int,
    val oppTotalPoints: Int,
    val ownBonusPoints: Int,
    val oppBonusPoints: Int,
    val isMatchEvaluated: Boolean
)

object BowlingCalculator {

    private const val MAX_COUNTED_PLAYERS = 4

    data class TeamRoundResult(
        val countedPins: Int,
        val droppedSlotIndex: Int?,
        val droppedScore: Int,
        val hasAnyScore: Boolean
    )

    /**
     * Berechnet die Runden-Pins eines Teams.
     * Es werden maximal die besten 4 von bis zu 5 Spielern gewertet.
     * Bei 5 eingetragenen Ergebnissen wird automatisch der niedrigste Wert gestrichen.
     */
    fun calculateTeamRound(scoresBySlot: List<Pair<Int, Int?>>): TeamRoundResult {
        val entered = scoresBySlot.mapNotNull { (slot, value) ->
            value?.let { slot to it }
        }
        if (entered.isEmpty()) {
            return TeamRoundResult(
                countedPins = 0,
                droppedSlotIndex = null,
                droppedScore = 0,
                hasAnyScore = false
            )
        }
        if (entered.size <= MAX_COUNTED_PLAYERS) {
            return TeamRoundResult(
                countedPins = entered.sumOf { it.second },
                droppedSlotIndex = null,
                droppedScore = 0,
                hasAnyScore = true
            )
        }
        // Bei 5 (oder mehr) Spielern wird das niedrigste Ergebnis gestrichen
        val lowest = entered.minBy { it.second }
        val sumWithoutLowest = entered.sumOf { it.second } - lowest.second
        return TeamRoundResult(
            countedPins = sumWithoutLowest,
            droppedSlotIndex = lowest.first,
            droppedScore = lowest.second,
            hasAnyScore = true
        )
    }

    /**
     * Berechnet alle 3 Runden inkl. Streichergebnissen und 8-Punkte-Wertung
     * (2 Punkte pro gewonnener Runde, 2 Punkte für die höhere Gesamtsumme; 1:1 bei Gleichstand).
     */
    fun calculateMatch(
        ownPlayers: List<PlayerRoundInput>,
        oppPlayers: List<PlayerRoundInput>,
        opponentAbsent: Boolean = false
    ): MatchCalculation {
        val rounds = (1..3).map { roundNum ->
            val ownRoundScores = ownPlayers.map { player ->
                val score = when (roundNum) {
                    1 -> player.round1
                    2 -> player.round2
                    else -> player.round3
                }
                player.slotIndex to score
            }
            val oppRoundScores = if (opponentAbsent) {
                emptyList()
            } else {
                oppPlayers.map { player ->
                    val score = when (roundNum) {
                        1 -> player.round1
                        2 -> player.round2
                        else -> player.round3
                    }
                    player.slotIndex to score
                }
            }

            val ownResult = calculateTeamRound(ownRoundScores)
            val oppResult = calculateTeamRound(oppRoundScores)
            val isEvaluated = if (opponentAbsent) {
                ownResult.hasAnyScore
            } else {
                ownResult.hasAnyScore && oppResult.hasAnyScore
            }

            val (ownPts, oppPts) = if (!isEvaluated) {
                0 to 0
            } else if (opponentAbsent) {
                2 to 0
            } else when {
                ownResult.countedPins > oppResult.countedPins -> 2 to 0
                ownResult.countedPins < oppResult.countedPins -> 0 to 2
                else -> 1 to 1
            }

            RoundCalculation(
                roundNumber = roundNum,
                ownPins = ownResult.countedPins,
                ownDroppedSlot = ownResult.droppedSlotIndex,
                ownDroppedScore = ownResult.droppedScore,
                oppPins = oppResult.countedPins,
                oppDroppedSlot = oppResult.droppedSlotIndex,
                oppDroppedScore = oppResult.droppedScore,
                ownPoints = ownPts,
                oppPoints = oppPts,
                isEvaluated = isEvaluated
            )
        }

        val ownTotalPins = rounds.sumOf { it.ownPins }
        val oppTotalPins = rounds.sumOf { it.oppPins }
        val anyRoundEvaluated = rounds.any { it.isEvaluated }

        val (ownBonus, oppBonus) = if (!anyRoundEvaluated) {
            0 to 0
        } else if (opponentAbsent) {
            2 to 0
        } else when {
            ownTotalPins > oppTotalPins -> 2 to 0
            ownTotalPins < oppTotalPins -> 0 to 2
            else -> 1 to 1
        }

        return MatchCalculation(
            rounds = rounds,
            ownTotalPins = ownTotalPins,
            oppTotalPins = oppTotalPins,
            ownTotalPoints = rounds.sumOf { it.ownPoints } + ownBonus,
            oppTotalPoints = rounds.sumOf { it.oppPoints } + oppBonus,
            ownBonusPoints = ownBonus,
            oppBonusPoints = oppBonus,
            isMatchEvaluated = anyRoundEvaluated
        )
    }
}
