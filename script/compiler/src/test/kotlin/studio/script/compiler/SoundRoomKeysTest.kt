package studio.script.compiler

import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the writer may ask about two rooms, on roads that part and with options that name more than one recording. */
@Suppress("MagicNumber")
internal class SoundRoomKeysTest : SoundFaults() {
    private val third = "16:23 Nell: [voice note, 0.14]\n16:23 Nell: \"Nobody is here.\"\n"
    private val asked = "? TAPE · Which one" + SCRIPT.substringAfter("? TAPE · Which one").substringBefore("K |")

    private fun ask(gives: String) = "? Do you wait now?\n- [ok] Yes => You wait. {$gives}\n- [ok] No => You go.\n"

    private fun under(
        condition: String,
        lines: String,
    ) = "% IF $condition | A way round\n$lines% END\n"

    /** The third recording comes on one road only, and the question stands on the same one. In between he answers something. */
    private fun oneRoad(
        condition: String,
        gives: String,
    ): List<String> {
        val first = "? Do you wait?\n- [ok] Yes => You wait. {LATE}\n- [ok] No => You go.\n"
        val script = changed(third, first + under(condition, third), SCRIPT)
        return refusals(title(script = changed(asked, ask(gives) + under(condition, asked), script)))
    }

    @Test
    fun anAnswerThatHasNothingToDoWithHisRoadTakesNothingFromHim() {
        assertEquals(emptyList(), oneRoad("LATE", "HUNGRY"))
        assertContains(oneRoad("LATE", "LATE").single(), "Only the right recording has surely come")
    }

    /** What the rooms sound like is read only where he lays two of them beside each other. */
    @Test
    fun theWordsOfAnotherRoomSpoilOnlyTheQuestionThatShowsThem() {
        assertEquals(emptyList(), faults(binding = changed("Only a thin hiss", "A thin hiss, near the end louder")))
        assertEquals(1, faults(binding = changed("Only a thin hiss", "The third thin hiss")).size)
    }

    /** One key is enough for an answer that names two recordings: his own beside a third one, or one that has not come yet. */
    @Test
    fun anAnswerOfTwoRecordingsNeedsOneThatHeCanLayBesideHis() {
        fun names(other: String) = changed("[\"recording(porch)\"]", "[\"recording(porch)\", \"recording($other)\"]")
        assertEquals(emptyList(), refusals(title(names("attic"))))
        val near = "[[bench]]\nnote = \"attic\""
        val art = "[[art]]\nat = 'message(nell, 16:24, \"[voice note\")'\nassets = [\"cellar\"]\n\n$near"
        val porch =
            "[[bench]]\nnote = \"porch\"" +
                BINDING.substringAfter("[[bench]]\nnote = \"porch\"").substringBefore("[[hour]]")
        val binding =
            names("cellar")
                .replaceFirst(near, art)
                .replaceFirst("[[hour]]", porch.replace("porch", "cellar") + "[[hour]]")
        val later = third.replace("16:23", "16:24").replace("here", "there")
        val source = title(binding, SCRIPT.replaceFirst("K |", later + "K |"))
        BenchFixture(source.titleDir, "cellar").write()
        assertEquals(emptyList(), refusals(source))
    }

    /** Whoever still has not waited at the question had not waited when the third one came. */
    @Test
    fun whoStillHasNotWaitedHadNotWaitedBefore() {
        val once = "? Do you wait?\n- [ok] Yes => You wait. {LATE}\n- [ok] No => You go.\n"
        val again = once.replace("wait?", "wait now?")
        val script = changed(third, "$once% IF -LATE | A way round\n$third% END\n", SCRIPT)
        val twice = changed(asked, "$again% IF -LATE | A way round\n$asked% END\n", script)
        assertEquals(emptyList(), refusals(title(script = twice)))
    }

    /** Neither his own recording nor one that is still to come has a key. */
    @Test
    fun anAnswerOfHisOwnRecordingAndALaterOneHasNoKey() {
        val later = changed(third, "", SCRIPT).replaceFirst("K |", third + "K |")
        val both = changed("[\"recording(porch)\"]", "[\"recording(porch)\", \"recording(attic)\"]")
        val told = refusals(title(both, later))
        assertTrue(told.any { "nobody can give this answer" in it }, "$told")
    }
}
