package studio.engine

import studio.engine.world.AttemptState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class AttemptsTest {
    @Test
    fun bestEndingWithTheSecondChanceRecordsEveryQuestion() {
        val direct = playEpisodeOne(E1Route.BEST).world
        val complete = playEpisodeOne(E1Route.SECOND_CHANCE).world
        assertEquals(direct.flags, complete.flags)
        val result = assertNotNull(complete.result)
        val choices = sample(referenceId).second.interactions
        assertEquals(ALL, result.attempts.size)
        assertEquals(choices.indices.toList(), result.attempts.map { it.index })
        for (record in result.attempts) {
            val def = choices[record.index]
            val attempt = complete.pending.attempts.getValue(record.index)
            assertEquals(def.present, record.presentation)
            assertEquals(AttemptState.RESOLVED, record.state)
            assertTrue(assertNotNull(record.settled) in def.options.indices)
            assertTrue(record.tries > NONE)
            assertEquals(attempt.tries, record.tries)
            assertEquals(attempt.pins, record.pins)
            assertEquals(attempt.hints, record.hints)
        }
    }

    private companion object {
        const val ALL = 18
        const val NONE = 0
    }
}
