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
            assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to 17), faults, away)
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

    /** The bag lies on Kit's phone. Nobody names the desk, so it lies on the first one, which is Ash's. */
    @Test
    fun aPaperLiesOnThePhoneOfItsFolder() {
        for (here in listOf("file(note)", "line(note, 1)", "set(1 of file(list), line(note, 1))")) {
            assertEquals(emptyList(), asked(here, papers = true), here)
        }
        for (away in listOf("file(list)", "line(list, 1)", "details(file(list))", "sequence(file(note), file(list))")) {
            assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to 17), asked(away, papers = true), away)
        }
    }

    private fun asked(
        vararg targets: String,
        wrong: String = "message(kit-crew, 09:22, \"Good\")",
        same: Boolean = false,
        papers: Boolean = false,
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
        val folders = PAPERS.takeIf { papers }
        val docs = if (papers) listOf("list", "note").joinToString("") { doc(it) } else ""
        return rig
            .errors(hour, PHONES.takeIf { papers }, bind.trimIndent() + docs, papers = folders)
            .map { it.code to it.ref?.line }
    }

    private fun doc(id: String) = "\n[[doc]]\nid = \"$id\"\ntemplate = \"typed\"\npages = [\"Rain\"]\n"

    private companion object {
        val PHONES =
            listOf("ash", "kit", "nana").joinToString("\n") { "[[phone]]\nid = \"$it\"\nowner = \"$it\"" }.replace(
                "owner = \"kit\"",
                "owner = \"kit\"\nfolders = [\"bag\"]",
            )
        val PAPERS =
            listOf("list" to "desk", "note" to "bag").joinToString("\n") { (id, folder) ->
                """
                [[folder]]
                id = "$folder"
                name = "$folder"
                [[file]]
                id = "$id"
                folder = "$folder"
                name = "$id"
                kind = "document"
                date = "1 Jan 2030"
                doc = "$id"
                visibleFrom = "always"
                """.trimIndent()
            }
    }
}
