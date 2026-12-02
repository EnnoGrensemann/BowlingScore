package de.ennogrensemann.bowlingscore.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BowlingCalculatorTest {

    @Test
    fun `5 players per team drops lowest score per round - matches Google Sheet 09_09_2025`() {
        val own = listOf(
            PlayerRoundInput(1, "Enno", 116, 123, 106),
            PlayerRoundInput(2, "Ingo", 113, 85, 90),
            PlayerRoundInput(3, "Michael", 143, 100, 127),
            PlayerRoundInput(4, "Björn", 82, 95, 120),
            PlayerRoundInput(5, "Alex", 128, 169, 127)
        )
        val opp = listOf(
            PlayerRoundInput(1, "Gegner 1", 148, 135, 176),
            PlayerRoundInput(2, "Gegner 2", 129, 108, 106),
            PlayerRoundInput(3, "Gegner 3", 130, 96, 125),
            PlayerRoundInput(4, "Gegner 4", 138, 125, 141),
            PlayerRoundInput(5, "Gegner 5", 116, 152, 114)
        )

        val result = BowlingCalculator.calculateMatch(own, opp)

        assertEquals(82, result.rounds[0].ownDroppedScore)
        assertEquals(500, result.rounds[0].ownPins)
        assertEquals(85, result.rounds[1].ownDroppedScore)
        assertEquals(487, result.rounds[1].ownPins)
        assertEquals(90, result.rounds[2].ownDroppedScore)
        assertEquals(480, result.rounds[2].ownPins)
        assertEquals(1467, result.ownTotalPins)

        assertEquals(116, result.rounds[0].oppDroppedScore)
        assertEquals(545, result.rounds[0].oppPins)
        assertEquals(96, result.rounds[1].oppDroppedScore)
        assertEquals(520, result.rounds[1].oppPins)
        assertEquals(106, result.rounds[2].oppDroppedScore)
        assertEquals(556, result.rounds[2].oppPins)
        assertEquals(1621, result.oppTotalPins)

        assertTrue(result.isMatchEvaluated)
        assertEquals(0, result.ownTotalPoints)
        assertEquals(8, result.oppTotalPoints)
    }

    @Test
    fun `4 players per team has no drop score - matches Google Sheet 13_01`() {
        val own = listOf(
            PlayerRoundInput(1, "Marek", 91, 111, 149),
            PlayerRoundInput(2, "Ingo", 130, 84, 82),
            PlayerRoundInput(3, "Enno", 112, 131, 96),
            PlayerRoundInput(4, "Georg", 128, 99, 134),
            PlayerRoundInput(5, "Spieler 5", null, null, null)
        )
        val opp = listOf(
            PlayerRoundInput(1, "Gegner 1", 177, 154, 148),
            PlayerRoundInput(2, "Gegner 2", 176, 139, 133),
            PlayerRoundInput(3, "Gegner 3", 136, 139, 147),
            PlayerRoundInput(4, "Gegner 4", 119, 128, 123),
            PlayerRoundInput(5, "Gegner 5", null, null, null)
        )

        val result = BowlingCalculator.calculateMatch(own, opp)

        assertNull(result.rounds[0].ownDroppedSlot)
        assertEquals(461, result.rounds[0].ownPins)
        assertEquals(425, result.rounds[1].ownPins)
        assertEquals(461, result.rounds[2].ownPins)
        assertEquals(1347, result.ownTotalPins)

        assertNull(result.rounds[0].oppDroppedSlot)
        assertEquals(608, result.rounds[0].oppPins)
        assertEquals(560, result.rounds[1].oppPins)
        assertEquals(551, result.rounds[2].oppPins)
        assertEquals(1719, result.oppTotalPins)
    }

    @Test
    fun `8-point system handles ties and split rounds correctly`() {
        val own = listOf(
            PlayerRoundInput(1, "P1", 100, 100, 120),
            PlayerRoundInput(2, "P2", 100, 100, 100),
            PlayerRoundInput(3, "P3", 100, 100, 100),
            PlayerRoundInput(4, "P4", 100, 100, 100)
        )
        val opp = listOf(
            PlayerRoundInput(1, "G1", 100, 110, 100),
            PlayerRoundInput(2, "G2", 100, 100, 100),
            PlayerRoundInput(3, "G3", 100, 100, 100),
            PlayerRoundInput(4, "G4", 100, 100, 100)
        )
        // Own: 400, 400, 420 -> 1220
        // Opp: 400, 410, 400 -> 1210
        // R1: 1:1, R2: 0:2, R3: 2:0, Total: 2:0 => 5:3
        val result = BowlingCalculator.calculateMatch(own, opp)

        assertEquals(1, result.rounds[0].ownPoints)
        assertEquals(1, result.rounds[0].oppPoints)
        assertEquals(0, result.rounds[1].ownPoints)
        assertEquals(2, result.rounds[1].oppPoints)
        assertEquals(2, result.rounds[2].ownPoints)
        assertEquals(0, result.rounds[2].oppPoints)
        assertEquals(5, result.ownTotalPoints)
        assertEquals(3, result.oppTotalPoints)
    }

    @Test
    fun `opponentAbsent awards 8 to 0 points while keeping own team pins and drop score`() {
        val own = listOf(
            PlayerRoundInput(1, "Enno", 120, 130, 140),
            PlayerRoundInput(2, "Michael", 110, 120, 130),
            PlayerRoundInput(3, "Marek", 100, 110, 120),
            PlayerRoundInput(4, "Ingo", 90, 100, 110),
            PlayerRoundInput(5, "Alex", 80, 90, 100)
        )
        val result = BowlingCalculator.calculateMatch(own, emptyList(), opponentAbsent = true)

        assertTrue(result.isMatchEvaluated)
        assertEquals(80, result.rounds[0].ownDroppedScore)
        assertEquals(420, result.rounds[0].ownPins)
        assertEquals(0, result.oppTotalPins)
        assertEquals(8, result.ownTotalPoints)
        assertEquals(0, result.oppTotalPoints)
    }
}
