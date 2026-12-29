package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import studio.kernel.ProblemCode
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A question is asked where its answer can be given. */
@Suppress("MagicNumber")
internal class PhoneReachTest {
    @get:Rule
    val rig = PhoneRig()

    @Test
    fun aRightAnswerLiesOnThePhoneInTheHand() {
        assertEquals(emptyList(), asked("message(kit-ash, 09:06, \"Coming\")"))
        assertEquals(emptyList(), asked("message(ash-kit, 09:01, \"Where\")", "message(kit-ash, 09:06, \"Coming\")"))
        assertEquals(emptyList(), asked("pin(P01)"))
        assertEquals(emptyList(), asked("info(kit-ash, about)"))
        for (away in listOf(
            "message(ash-kit, 09:01, \"Where\")",
            "thread(ash-kit)",
            "info(ash-kit, about)",
            "sequence(message(kit-ash, 09:06, \"Coming\"), message(ash-kit, 09:01, \"Where\"))",
            "set(message(kit-ash, 09:06, \"Coming\"), message(ash-kit, 09:01, \"Where\"))",
        )) {
            val faults = asked(away)
            assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to 19), faults, away)
        }
    }

    /** The same message on both phones: the mark brings the answer over. */
    @Test
    fun aMarkedCopyIsEnough() {
        val target = "message(ash-kit, 09:04, \"At the gate\")"
        assertEquals(1, asked(target).size)
        assertEquals(emptyList(), asked(target, same = true))
    }

    /** Only what is right has to be there: a wrong answer may point at anything. */
    @Test
    fun aWrongAnswerMayLieAnywhere() {
        assertEquals(
            emptyList(),
            asked("message(kit-ash, 09:06, \"Coming\")", wrong = "message(ash-kit, 09:01, \"Where\")"),
        )
    }

    private fun asked(
        vararg targets: String,
        wrong: String = "message(kit-crew, 09:22, \"Good\")",
        same: Boolean = false,
    ): List<Pair<ProblemCode, Int?>> {
        val question = "+ P01 | Rain | It rains.\n? Which one?\n- [ok] This => You look.\n- [x] That => You wait."
        val mark = if (same) "# SAME: M0104\n" else ""
        val hour =
            PhoneRig.HOUR
                .replace("09:22 Nana: Good.", "09:22 Nana: Good.\n$question")
                .replace("09:04 ", "${mark}09:04 ")
        val bind =
            """
            [[info]]
            thread = "ash-kit"
            createdBy = "nana"
            createdOn = "1 Jan 2030"
            pinnedEntries = [{ row = "about", text = "Rain" }]
            [[info]]
            thread = "kit-ash"
            createdBy = "nana"
            createdOn = "1 Jan 2030"
            pinnedEntries = [{ row = "about", text = "Rain" }]
            [[choice]]
            at = "Which one?"
            present = "tool"
            tool = "search"
            [[choice.option]]
            at = "This"
            targets = [${targets.joinToString { "'$it'" }}]
            [[choice.option]]
            at = "That"
            targets = ['$wrong']
            """
        return rig.errors(hour, bind = bind).map { it.code to it.ref?.line }
    }
}
