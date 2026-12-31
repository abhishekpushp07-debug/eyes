package studio.script.compiler.check

import org.junit.Test
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.shown
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Small seasons by a tester who hopes that the check says yes too early. */
@Suppress("MagicNumber") // Eighteen flags are more roads than one walk can hold.
internal class LastSceneTrapsTest {
    /** A flag on the right answer settles the question, and so does the writer's file. The wrong one is still wrong. */
    @Test
    fun anAnswerMarkedAsWrongIsATrapHoweverTheQuestionEnds() {
        assertEquals(listOf(TRAP), asked("- [ok] The letter => Yes. {TOLD}\n- [x] A ticket => No.").faults())
        for (way in listOf("commit", "optional", "retry")) {
            val title = asked("- [ok] The letter => Yes.\n- [x] A ticket => No.", "resolve = \"$way\"\n")
            assertEquals(listOf(TRAP), title.faults(), way)
        }
    }

    /** On his day page he can put a wrong word into every gap. */
    @Test
    fun aPageWithGapsIsATrap() {
        val diary = "[[apps]]\nid = \"diary\"\nkind = \"ledger\"\nlabel = \"Diary\"\n"
        val title =
            scene("* Diary · your day page\nK | I kept [the letter]. It was [Friday].")
                .change("title.toml", RADIO to diary + RADIO)
        assertEquals(listOf(TRAP.replace(":16", ":17")), title.faults())
    }

    /** An action has no buttons: he has to find what he shall touch. One that he may leave alone holds nobody up. */
    @Test
    fun anActionThatWaitsForHimIsATrap() {
        val thing = "[[choice.option]]\nat = \"The letter\"\ntargets = [\"thread(lodd)\"]\n"
        val action = "present = \"action\"\n"
        val options = "- [ok] The letter => There it is."
        assertEquals(listOf(TRAP), asked(options, action + thing).faults())
        assertEquals(emptyList(), asked(options, "${action}resolve = \"optional\"\n$thing").faults())
    }

    /** Only an error stops the build. */
    @Test
    fun aTrapAndAnEndWithoutASceneStopTheBuild() {
        val trap = asked("- [ok] The letter => Yes.\n- [x] A ticket => No.")
        val bare = WrittenTitle("p73").change(EVENING, MUSEUM to "")
        for (title in listOf(trap, bare)) {
            assertEquals(
                Severity.ERROR,
                title
                    .season()
                    .problems
                    .single { "Failed hook" !in it.shown() }
                    .severity,
            )
        }
    }

    /** Eighteen things that he may have said, each remembered on the last evening, beside an end without a scene. */
    @Test
    fun manyOtherBranchesHideNoEndWithoutAScene() {
        val title = remembering { "% IF N$it | Number $it\n@ Brae\n23:32 Brae: I still think of number $it.\n% END\n" }
        assertEquals(emptyList(), title.faults())
        val bare = title.change(EVENING, MUSEUM to "").faults()
        assertEquals(
            listOf("endings.toml:17 \"In a museum\" is only a name here"),
            bare.map { it.substringBefore(": the last") },
        )
    }

    /** One end has more last scenes than anybody can count roads for. A draft says so, and a release waits (NotCheckedTest). */
    @Test
    fun whatIsTooMuchToWalkIsSaidAloud() {
        val title =
            remembering {
                "% IF WROTE-KEPT+N$it | Number $it\n@ Lodd\n23:33 Lodd: I still think of number $it.\n% END\n"
            }.change(EVENING, MUSEUM to "")
        val found = title.season().problems.single { it.code == ProblemCode.STORY_NOT_CHECKED }
        assertEquals(Severity.WARNING, found.severity)
        assertContains(found.message, "Does each ending show a scene of its own")
    }

    private fun remembering(rows: (Int) -> String): WrittenTitle {
        val asks = many { asks("N$it") }
        return WrittenTitle("p73")
            .change("seasons/s1/e1.story", FENN to asks + FENN)
            .change(EVENING, NAMES to many(rows) + NAMES)
    }

    /** What he says weeks later cannot change what the last evening was. */
    @Test
    fun theEpilogueComesTooLateForALastScene() {
        val title =
            WrittenTitle("p73")
                .change("seasons/s1/e1.story", "Good.\"" to "Good.\" {BACK}")
                .change("seasons/s1/e5.story", "! 09:40" to "@ Brae\n${asks("BACK")}! 09:40")
                .change("book/endings.toml", "WROTE-KEPT" to "BACK+WROTE")
        assertEquals(emptyList(), title.faults())
    }

    private fun asks(flag: String) =
        "? Reply\n- [ok] Say: \"Now.\" => Brae: \"Good.\" {$flag}\n- [ok] Say: \"No.\" => Brae: \"Oh.\"\n"

    private fun many(row: (Int) -> String) = (1..18).joinToString("", transform = row)

    private fun asked(
        options: String,
        binding: String = "",
    ) = scene("? What was in the pocket?\n$options")
        .write("seasons/s1/e4.bind.toml", "[[choice]]\nat = \"What was in the pocket\"\n$binding")

    /** Fenn's scene with more rows in it. */
    private fun scene(rows: String) = WrittenTitle("p73").change(EVENING, WAITS to "$WAITS\n$rows")

    private companion object {
        const val EVENING = "seasons/s1/e4.story"
        const val WAITS = "23:44 Fenn: You had it in your pocket all the time."
        const val NAMES = "% IF KEPT+WROTE "
        const val FENN = "17:18 Brae: Fenn drives"
        const val RADIO = "[[apps]]\nid = \"radio\""
        const val MUSEUM =
            "% IF WROTE-KEPT | He wrote without the letter\n@ Lodd\n" +
                "23:44 Lodd: My mother says they will keep the bus. In a museum, with your letter beside it.\n% END\n"
        const val TRAP =
            "e4.story:16 He can get this wrong, and it is the last scene of \"The seat behind the driver\". " +
                "Let him only look, or say one thing"
    }
}
