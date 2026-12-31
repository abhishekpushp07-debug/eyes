package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** An open table is worth something only while the story waits for him, the floor is his and the paper is there. */
internal class TableHoursTest : RoadRig() {
    private val until = OPTIONAL.replace("Go on", "So")
    private val yet = "? Yet?\n- [ok] Now => Kit nods."

    private fun table(inside: String) = "$TABLE\n$inside\n* Kit: \"So.\""

    private fun floors(more: String = "") =
        listOf("floors = []" to "floors = [{ from = 'event(\"All rise\")', who = \"kit\" }$more]")

    /** His own line is a breath, but whoever has the floor is not interrupted. A question of the room gives it to him. */
    @Test
    fun nobodyLaysAPaperWhileAnotherHasTheFloor() {
        val line = table("10:07 ME: One moment.")
        assertEquals(emptyList(), problems(RECEIPT, resolve = until, table = line))
        val never = problems(RECEIPT, resolve = until, table = line, changes = floors()).single()
        assertEquals(ProblemCode.BIND_SITTING_INVALID to Severity.ERROR, never.code to never.severity)
        assertContains(never.message, "This question can never be answered: kit has the floor")
        assertContains(never.message, "Add a row to floors that gives it to the player")
        val his = "{ who = \"nell\", role = \"Witness\", side = \"witness\" },"
        val seat = listOf(his to "$his\n  { who = \"ash\", role = \"Counsel\", side = \"ours\" },")
        val back = floors(", { from = 'message(nell, \"I closed\")', who = \"ash\" }")
        assertEquals(emptyList(), problems(RECEIPT, resolve = until, table = line, changes = back + seat))
        assertEquals(emptyList(), problems(RECEIPT, resolve = until, table = table(yet), changes = floors()))
        val turned =
            "floors = [{ from = 'message(nell, \"I closed\")', who = \"ash\" },\n" +
                "  { from = 'event(\"All rise\")', who = \"kit\" }]"
        val rows = seat + ("floors = []" to turned)
        assertEquals(
            emptyList(),
            problems(RECEIPT, resolve = until, table = line, changes = rows),
            "the later line counts",
        )
    }

    /** What stands in the chat since last year is no breath of tonight. */
    @Test
    fun anOldLineOfHisIsNoBreath() {
        val old = problems(RECEIPT, resolve = until, table = table("28 Feb 2028 ME: One moment.")).single()
        assertContains(old.message, "the story runs on to its until without waiting for the player")
    }

    /** The story runs from the last breath to the end of the table without a stop. What comes there comes too late. */
    @Test
    fun aPaperAfterTheLastBreathComesTooLate() {
        assertEquals(emptyList(), problems("* Nell waits.", resolve = until, table = table("$RECEIPT\n$yet")))
        val late = problems("* Nell waits.", resolve = until, table = table("$yet\n$RECEIPT")).single()
        assertContains(late.message, "asks for pin(P01), and no road brings it to the player in time")
        val said =
            problems(
                RECEIPT,
                resolve = until,
                said = "10:06 Nell: Well.",
                table = table("$yet\n$CLAIMED"),
            ).single()
        assertContains(said.message, "\"I closed\" is not on the record")
    }

    /** The one road on which the story does not wait has an open table that nobody ever sees. */
    @Test
    fun aRoadThatRunsPastTheTableIsNamed() {
        val known = "? Is it true?\n- [ok] Yes => Nell nods. {KNOWN}\n- [ok] No => Nell waits."
        val some = "% IF KNOWN | He may wait\n$yet\n% END"
        val lost = problems("$known\n$RECEIPT", resolve = until, table = table(some)).single()
        assertEquals(ProblemCode.STORY_ANSWER_ABSENT to Severity.WARNING, lost.code to lost.severity)
        assertContains(lost.message, "On IF -KNOWN the story runs past \"What do you show?\" without waiting for him")
        assertContains(lost.message, "For example: e1 line 4 > No. Put a question or a line of his own")
        val both = "$some\n% IF -KNOWN | He waits too\n? Still?\n- [ok] Now => Kit nods.\n% END"
        assertEquals(emptyList(), problems("$known\n$RECEIPT", resolve = until, table = table(both)))
    }
}
