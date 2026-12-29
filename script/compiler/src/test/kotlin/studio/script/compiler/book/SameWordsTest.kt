package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ThreadId
import studio.script.compiler.bindSeason
import studio.script.compiler.book.BookPapersTest.Companion.fact
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The phone knows a message by its chat and its exact words, so a fact on words that stand there twice is refused. */
internal class SameWordsTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** The board of the phone compares every sign, so these two words are two, also in one chat. */
    @Test
    fun aFactOnOneWordNeverLandsOnAWordWithOtherVowelSigns() {
        val chat = evening("21:00 Nell: $FATHER\n21:05 Nell: $HUSBAND")
        val facts = listOf("21:00" to FATHER, "21:05" to HUSBAND)
        val book = chat.book(facts.joinToString("") { (at, words) -> fact("message(nell, $at, \"$words\")") })
        assertEquals(facts.map { Target.Message(ThreadId("nell"), it.second) }, book.facts.map { it.fact.source })
        val missing = chat.refused(fact("message(nell, 21:05, \"$FATHER\")"))
        assertContains(missing.first, "No line of the script begins so")
    }

    /** The phone knows a message by its words alone. Whoever says them again in the same chat would be taken for it. */
    @Test
    fun aMessageThatIsSaidTwiceInItsChatCarriesNoFact() {
        val said = "21:00 Nell: The gate is shut."
        val source = fact("message(nell, 21:00, \"The gate\")")
        val twins =
            listOf(
                "21:05 Nell: The gate is shut.",
                "21:05 Nell: [2 photos] The gate is shut.",
                "? Reply\n- [ok] The gate is shut. => Nell: \"Good.\"\n- [ok] No. => Nell: \"Oh.\"",
                "? Reply\n- [ok] Say: \"The gate is shut.\" => Nell: \"Good.\"\n- [ok] No. => Nell: \"Oh.\"",
                "? Reply\n- [ok] Is it open? => Nell: \"The gate is shut.\"\n- [ok] No. => Nell: \"Oh.\"",
            )
        for (twin in twins) {
            val title = evening("$said\n$twin")
            assertEquals(TWO, title.shown("The gate is shut."), twin)
            assertContains(title.refused(source).first, "says the same words", message = twin)
        }
        val others =
            listOf(
                "21:05 Nell: The gate is shut. And the lamp?",
                "21:05 Nell: the gate is shut",
                "@ Kit\n21:05 Kit: The gate is shut.",
                "? Reply\n- [ok] Shut? => Nell: \"The gate is shut. Go home.\"\n- [ok] No. => Nell: \"Oh.\"",
                "? What do you do?\n- [ok] The gate is shut. => You turn round.\n- [ok] Go on. => You climb over it.",
            )
        for (other in others) {
            val title = evening("$said\n$other")
            assertEquals(ONE, title.shown("The gate is shut."), other)
            assertEquals(ONE, title.book(source).facts.size, other)
        }
    }

    /** A binding can put other words into his mouth than the label has, or none. */
    @Test
    fun whatHeSendsIsWhatTheBindingSays() {
        val said = "21:00 Nell: The gate is shut."
        val chat = "$said\n? Reply\n- [ok] LABEL => Nell: \"Good.\"\n- [ok] No. => Nell: \"Oh.\""
        val source = fact("message(nell, 21:00, \"The gate\")")

        fun title(
            label: String,
            say: String,
            route: String = "thread(nell)",
        ): SmallTitle {
            val option = "[[choice.option]]\nat = \"$label\"\nsay = $say\n"
            val question = "[[choice]]\nat = \"Reply\"\nroute = \"$route\"\n"
            return evening(chat.replace("LABEL", label), binding = question + option)
        }
        val loud = title("Shut", "\"The gate is shut.\"")
        assertEquals(TWO, loud.shown("The gate is shut."))
        assertContains(loud.refused(source).first, "Line 5 says the same words")
        assertEquals(ONE, title("Shut", "\"The gate is shut.\"", "scene").book(source).facts.size)
        val quiet = title("The gate is shut.", "false")
        assertEquals(ONE, quiet.shown("The gate is shut."))
        assertEquals(ONE, quiet.book(source).facts.size)
    }

    /** Some titles have a line that opens a new scene. A question right below it is still asked in the chat. */
    @Test
    fun aQuestionStaysInItsChatWhenASceneOpens() {
        val folder = temp.newFolder().toPath()
        val chat = "21:00 Nell: The gate is shut.\n* The bell rings.\n? Reply\n- [ok] The gate is shut.\n- [ok] No."
        SmallTitle(folder, listOf("$HEAD\n@ Nell\n$chat\n$TAIL"))
        val opens = "\n[[eventPatterns]]\nkind = \"scene.open\"\npattern = '^The bell rings\\.$'\n"
        Files.writeString(folder.resolve("title.toml"), Files.readString(folder.resolve("title.toml")) + opens)
        val book = Files.writeString(folder.resolve("times.toml"), fact("message(nell, 21:00, \"The gate\")"))
        val source = assertNotNull(ManifestReader.read(folder).getOrNull())
        val tree = bindSeason(source, source.manifest.seasons.single(), false)
        val toml = assertNotNull(TomlSource.read(book).getOrNull())
        val told = TimelineBook.read(toml, source, listOf(tree), null).problemsOrEmpty().single()
        assertContains(told.message, "Line 6 says the same words")
    }

    /** What stood in the chat before the story is there from the first minute, and says no word of tonight. */
    @Test
    fun aMessageThatTheHistoryHasAlreadyCarriesNoFact() {
        val source = fact("message(nell, 21:00, \"The gate\")")

        fun after(
            thread: String,
            words: String,
        ) = evening(
            "21:00 Nell: The gate is shut.",
            "[[seed]]\nthread = \"$thread\"\nmessages = [" +
                "{ date = \"20 Dec 2027\", time = \"18:00\", sender = \"nell\", text = \"$words\" }]\n",
        )
        assertContains(after("nell", "The gate is shut.").refused(source).first, "seeds.toml")
        for ((thread, words) in listOf("nell" to "The gate is shut. Again.", "desk" to "The gate is shut.")) {
            val title = after(thread, words)
            assertNotNull(title.source.seeds)
            assertEquals(ONE, title.book(source).facts.size)
        }
    }

    /** How many bubbles of the first chat can show just these [words], in the pack that the phone plays. */
    private fun SmallTitle.shown(words: String): Int {
        val pack = season.episodes.single().pack
        val chat =
            pack.ops
                .dropWhile { it !is Op.Enter || it.context != NELL }
                .drop(ONE)
                .takeWhile { it !is Op.Enter }
        val answers = pack.interactions.flatMap { it.options }.flatMap { it.outcome }
        return (chat + answers).filterIsInstance<Op.Say>().count {
            val body = it.body
            words == if (body is Body.Media) body.caption else (body as Body.Text).text
        }
    }

    private fun evening(
        chat: String,
        history: String? = null,
        binding: String = "",
    ) = SmallTitle(
        temp.newFolder().toPath(),
        listOf("$HEAD\n@ Nell\n$chat\n$TAIL"),
        listOf(binding),
        history = history,
    )

    private companion object {
        val NELL = OpContext.InThread(ThreadId("nell"))
        const val FATHER = "पिता आए"
        const val HUSBAND = "पति आए"
        const val HEAD =
            "= EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.\n" +
                "* 20:00 · You are at West Library · the lamps go out"
        const val TAIL = "! 23:20 · Catalogue · Nothing is due."
        const val ONE = 1
        const val TWO = 2
    }
}
