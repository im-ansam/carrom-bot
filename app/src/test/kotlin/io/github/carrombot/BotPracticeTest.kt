package io.github.carrombot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BotPracticeTest {
    @Test
    fun `bot deterministically clears the fixture with accepted shots`() {
        var board = BotPractice.initialBoard()
        repeat(board.discs.size) {
            val plan = requireNotNull(BotPractice.choose(board))
            val repeated = requireNotNull(BotPractice.choose(board))
            assertEquals(plan.geometry, repeated.geometry)
            assertEquals(plan.simulation.prediction.shot, repeated.simulation.prediction.shot)
            val next =
                plan.simulation.prediction.frames
                    .last()
                    .boardState
            assertTrue(next.discs.size < board.discs.size)
            board = next
        }
        assertTrue(board.discs.isEmpty())
        assertNull(BotPractice.choose(board))
    }
}
