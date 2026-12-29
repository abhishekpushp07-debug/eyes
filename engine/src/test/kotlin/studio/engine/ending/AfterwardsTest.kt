package studio.engine.ending

import org.junit.Test
import studio.engine.ending.Afterwards.CREDITS
import studio.engine.ending.Afterwards.EPILOGUE
import studio.engine.ending.Afterwards.OVER
import studio.engine.ending.Afterwards.STORY
import studio.engine.ending.Afterwards.WAITING
import studio.kernel.EndingId
import studio.script.model.story.EndingTable
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class AfterwardsTest {
    private val ending = EndingTable.Ending(EndingId("one"), "One", listOf(EndingTable.Row()))
    private val told = EndingTable(LAST, listOf(ending), epilogue = true)
    private val plain = EndingTable(LAST, listOf(ending))

    /** Episode, whether it is over, whether the names have run: the way he goes. */
    private val way =
        listOf(
            Triple(LAST.dec(), true, false),
            Triple(LAST, false, false),
            Triple(LAST, true, false),
            Triple(LAST, true, true),
            Triple(LAST.inc(), false, true),
            Triple(LAST.inc(), true, true),
        )

    /** A season without an epilogue has no episode behind its last. */
    private fun EndingTable.walk() =
        way
            .filter { (episode, _, _) -> epilogue || episode <= after }
            .map { (episode, ended, seen) -> afterwards(episode, ended, seen) }

    @Test
    fun itGoesForwardOneStepAtATime() {
        assertEquals(listOf(STORY, STORY, CREDITS, WAITING, EPILOGUE, OVER), told.walk())
        assertEquals(listOf(STORY, STORY, CREDITS, OVER), plain.walk())
        for (table in listOf(told, plain)) {
            table.walk().zipWithNext().forEach { (before, after) -> assertTrue(before <= after, "$before then $after") }
        }
    }

    /** An epilogue that began is never thrown back to the names, whatever the save remembers about them. */
    @Test
    fun aForgottenCreditDoesNotThrowHimBack() {
        assertEquals(EPILOGUE, told.afterwards(LAST.inc(), ended = false, creditsSeen = false))
        assertEquals(OVER, told.afterwards(LAST.inc(), ended = true, creditsSeen = false))
    }

    @Test
    fun aNewEndingChangesNothingButALongerSeasonGoesOn() {
        val more =
            EndingTable(LAST, told.endings + EndingTable.Ending(EndingId("two"), "Two", emptyList()), epilogue = true)
        assertEquals(OVER, more.afterwards(LAST.inc(), ended = true, creditsSeen = true))
        assertEquals(
            OVER,
            plain.afterwards(LAST.inc(), ended = false, creditsSeen = true),
            "one more episode is no epilogue",
        )
        val longer = EndingTable(LAST.inc(), told.endings, epilogue = true)
        assertEquals(STORY, longer.afterwards(LAST, ended = true, creditsSeen = true))
    }

    private companion object {
        const val LAST = 4
    }
}
