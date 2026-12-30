package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Severity
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What he hears in a sitting and does not find on its record. The writer reads it, the player never does. */
internal class RecordGapsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun room(
        story: String = STORY,
        sitting: String = SITTING,
    ) = Room.of(temp.newFolder().toPath(), story, sitting)

    /** The testimony comes as messages. Without an anchor among them the record of this very story stayed empty. */
    @Test
    fun aConversationWithoutAnAnchorIsNotOnTheRecord() {
        val told = room().problems.single()
        assertEquals(Severity.WARNING, told.severity)
        assertContains(told.message, "not on the record: \"First sitting\" has nothing in this conversation")
        assertEquals("10:02 Nell: I closed at noon.", STORY.lines()[assertNotNull(told.ref).line.dec()])
        val floor = "floors = [{ from = 'message(nell, \"I closed\")', who = \"nell\" }]"
        assertEquals(emptyList(), room(sitting = SITTING.replace("floors = []", floor)).problems)
        val ours = SITTING.replace("side = \"theirs\"", "side = \"ours\"")
        assertEquals(emptyList(), room(sitting = ours).problems, "his own side")
        val longer = room(STORY.replace("closed at noon.", "closed at noon.\n10:03 Nell: I went home."))
        assertEquals(
            told.ref,
            longer.problems.single().ref,
            "one floor takes all of it in, so only the first line is named",
        )
    }

    @Test
    fun aQuotationWithoutANameIsNotOnTheRecord() {
        for (heard in listOf(
            "Kit: \"Begin.\" He waits. \"Now.\"",
            "A pause. You: \"Yes.\"",
            "The sign says \"shut\".",
        )) {
            assertEquals(emptyList(), told(RISE, "$RISE\n* $heard"), heard)
        }
        for (lost in listOf("A stranger: \"Begin.\"", "Nell turns to Kit: \"Begin.\"", "\"Begin.\"")) {
            assertEquals(listOf("\"Begin.\""), told(RISE, "$RISE\n* Kit: \"Hush.\"\n* $lost"), lost)
        }
        val moved = "$RISE\n* 10:01 · You are at Room One · A stranger: \"Begin.\""
        assertEquals(listOf("\"Begin.\""), told(RISE, moved), "said while they come in")
        assertEquals(emptyList(), told(RISE, "* The sign reads: \"shut\".\n$RISE"), "before it begins")
    }

    @Test
    fun withinOneAnswerASpeechGoesOnUntilAMessageComes() {
        for ((answer, lost) in listOf(
            "Kit writes: \"Two.\"" to listOf("\"Two.\""),
            "Kit: \"One.\" · \"Two.\"" to emptyList(),
            "Kit: \"One.\" · Nell: \"Stop.\" · Kit nods. \"Two.\"" to listOf("\"Two.\""),
        )) {
            assertEquals(lost, told("Kit writes.", answer), answer)
            assertEquals(lost, told("Nell waits.", answer), "$answer, to the second answer")
        }
    }

    @Test
    fun whoeverSpeaksWithoutASeatIsToldOnce() {
        val story =
            STORY.replace(
                RISE,
                "* Kit: \"Hush.\"\n$RISE\n* A pause. Kit: \"Begin.\"\n* You: \"Yes.\" Kit: \"Now.\"",
            )
        val ours = SITTING.replace("\"theirs\"", "\"ours\"")
        val told = room(story, ours.replace(KIT, "").replace(ASH, "")).problems
        assertEquals(listOf(Severity.WARNING, Severity.WARNING), told.map { it.severity })
        assertEquals(
            listOf("* A pause. Kit: \"Begin.\"", "* You: \"Yes.\" Kit: \"Now.\""),
            told.map { story.lines()[assertNotNull(it.ref).line.dec()] },
        )
        assertContains(told.first().message, "\"Kit\" speaks here without a seat, so it is not on the record")
        assertContains(told.first().message, "Add who = \"kit\" to seats, or leave it")
        assertContains(told.last().message, "Add who = \"ash\" to seats")
        assertEquals(emptyList(), room(story, ours).problems)
    }

    /** The words that are not on the record when [line] of the story is [other]. */
    private fun told(
        line: String,
        other: String,
    ): List<String> {
        val problems = room(STORY.replace(line, other), SITTING.replace("\"theirs\"", "\"ours\"")).problems
        assertTrue(problems.all { it.severity == Severity.WARNING && it.ref?.file?.endsWith("e1.story") == true })
        return problems.map { it.message.substringBefore(" is not") }
    }

    private companion object {
        const val RISE = "* All rise"
        const val KIT = "{ who = \"kit\", role = \"Chair\", side = \"bench\" },"
        const val ASH = "{ who = \"ash\", role = \"Friend\", side = \"ours\" },"
        val STORY =
            """
            = EP 1 | One | 29 Feb 2028 | A dull loan and a clerk who says that she had closed.
            * 09:58 · You are at Room One · two chairs
            $RISE
            @ Nell
            10:02 Nell: I closed at noon.
            ? Is that all?
            - [ok] Yes => Kit writes.
            - [ok] No => Nell waits.
            * The bench rises
            ! 10:09 · Chats · One new message.
            """.trimIndent()
        val SITTING =
            """
            [sittings.first]
            name = "First sitting"
            kind = "hearing"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            seats = [
              $KIT
              { who = "nell", role = "Witness", side = "theirs" },
              $ASH
            ]
            floors = []
            moves = []
            degrees = [{ id = "open", words = "Put off." }]
            """.trimIndent()
    }
}
