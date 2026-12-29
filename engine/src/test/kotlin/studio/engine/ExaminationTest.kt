package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.phone.Examination
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.story.Exam
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Story minutes written where they are read.
class ExaminationTest {
    private val since = StoryInstant(1_000)

    private fun examination(
        given: Int?,
        spent: Int,
    ) = Examination(Exam(PhoneId("spare")), since, given, spent, persistentListOf(), locked = false)

    @Test
    fun theClockOnTheTableWalksWithTheLooksAndThePurseNeverOwes() {
        val open = examination(40, 39)
        assertEquals(1, open.left)
        assertFalse(open.over)
        assertEquals(StoryInstant(1_039), open.now)
        val last = examination(40, 42)
        assertEquals(0, last.left)
        assertTrue(last.over)
        val free = examination(null, 500)
        assertNull(free.left)
        assertFalse(free.over)
    }
}
