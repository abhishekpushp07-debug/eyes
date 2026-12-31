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
            assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to "$SCRIPT:17"), faults, away)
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
            assertEquals(emptyList(), asked(here, papers = PAPERS), here)
        }
        for (away in listOf("file(list)", "line(list, 1)", "details(file(list))", "sequence(file(note), file(list))")) {
            assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to "$SCRIPT:17"), asked(away, papers = PAPERS), away)
        }
    }

    /** Files is the one place where a chat of last year is read, so it lies on the phone of its folder. */
    @Test
    fun anOldChatLiesWhereItsFileLies() {
        fun found(folder: String) =
            asked("message(kit-archive-old, \"The ladder\")", papers = PAPERS + YEAR.replace("bag", folder))
        assertEquals(emptyList(), found("bag"))
        assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to "$SCRIPT:19"), found("desk"))
    }

    /** He could wait for ever: her paper comes into his hand with her phone, and the story goes there only after the answer. */
    @Test
    fun aPaperOnAPhoneThatComesLaterIsNoAnswer() {
        assertEquals(emptyList(), asked("file(list)", papers = PAPERS, after = "09:01 Kit: Where?"))
        for (away in listOf("file(note)", "line(note, 1)")) {
            val faults = asked(away, papers = PAPERS, after = "09:01 Kit: Where?")
            assertEquals(listOf(ProblemCode.STORY_PHONE_NOT_HELD to "$SCRIPT:7"), faults, away)
        }
    }

    private fun asked(
        vararg targets: String,
        wrong: String = "message(kit-crew, 09:22, \"Good\")",
        same: Boolean = false,
        papers: String? = null,
        after: String = "09:22 Nana: Good.",
    ): List<Pair<ProblemCode, String>> {
        val question = "+ P01 | Rain | It rains.\n? Which one?\n- [ok] This => You look.\n- [x] That => You wait."
        val mark = if (same) "# SAME: M0104\n" else ""
        val old = if (YEAR_OPENS in papers.orEmpty()) "@ ARCHIVE · Old\n1 Jan 2029 Ash: The ladder is blue.\n" else ""
        val hour =
            PhoneRig.HOUR
                .replace(after, "$after\n$question")
                .replace("09:04 ", "${mark}09:04 ")
                .replace(CREW, "$old$CREW")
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
        val docs = if (papers != null) listOf("list", "note").joinToString("") { doc(it) } else ""
        return rig
            .errors(hour, PHONES.takeIf { papers != null }, bind.trimIndent() + docs, papers = papers)
            .map { it.code to "${it.ref?.file}:${it.ref?.line}" }
    }

    private fun doc(id: String) = "\n[[doc]]\nid = \"$id\"\ntemplate = \"typed\"\npages = [\"Rain\"]\n"

    private companion object {
        const val SCRIPT = "seasons/s1/e1.story"
        const val CREW = "@ GROUP · Crew\n09:21"
        const val YEAR_OPENS = "kind = \"old-chat\""
        const val YEAR =
            "\n[[file]]\nid = \"year\"\nfolder = \"bag\"\nname = \"Last year\"\n$YEAR_OPENS\n" +
                "date = \"1 Jan 2029\"\nthread = \"kit-archive-old\"\nvisibleFrom = \"always\"\n"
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
