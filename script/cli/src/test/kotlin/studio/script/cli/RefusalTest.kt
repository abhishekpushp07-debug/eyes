package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.cli.IntakeEvening.Companion.chapter
import studio.script.cli.story.MovePage
import studio.script.cli.story.Questions
import kotlin.io.path.appendText
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteExisting
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What stops the evening stops it until it is mended. An answer in words opens no door. */
@Suppress("MagicNumber")
class RefusalTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun evening() = IntakeEvening(temporary.newFolder().toPath())

    /** One evening for every code whose question stops it. */
    private val evenings: Map<String, IntakeEvening.() -> Unit> =
        mapOf(
            "STORY_CHAPTER_UNNAMED" to { file("e1.txt", "Hello.\n") },
            "STORY_CHAPTER_NUMBER" to { file("e2.txt", chapter(1)) },
            "STORY_CHAPTER_TWICE" to {
                file("one.txt", chapter(1))
                file("one more.txt", chapter(1))
            },
            "STORY_CHAPTER_GAP" to { file("e2.txt", chapter(2)) },
            "STORY_CHAPTER_SEALED" to {
                file("e1.txt", chapter(1))
                move()
                file("e1.txt", chapter(1).replace("Hello.", "Good evening."))
            },
            "STORY_CHAPTER_SUM" to {
                file("e1.txt", chapter(1))
                file("SHA256SUMS", "${"0".repeat(64)}  e1.txt\n")
            },
            "STORY_SEAL_BROKEN" to {
                file("e1.txt", chapter(1))
                move()
                season.resolve("e1.txt").appendText("\n")
            },
            "STORY_CHAPTER_GONE" to {
                file("e1.txt", chapter(1))
                file("e2.txt", chapter(2))
                move()
                for (folder in listOf(season, drafts)) folder.resolve("e2.txt").deleteExisting()
            },
            "STORY_TITLE_GONE" to {
                file("e1.txt", chapter(1))
                move()
                place.resolve("title.toml").deleteExisting()
            },
            "STORY_BINDING_LOST" to {
                val asked = "@ Rue\n10:00 Rue: Hello.\n? Which door\n- [ok] This one => Good.\n- [ok] That one => Good."
                file("e1.txt", chapter(1, asked))
                move()
                val limit = "deadline = 10\n[[choice.option]]\nat = \"This\"\nonTimeout = true\n"
                season.resolve("e1.bind.toml").appendText("\n[[choice]]\nat = \"Which door\"\n$limit")
                file("e1.txt", chapter(1, asked.replace("Which door", "What door")))
                replace = setOf(1)
            },
            "SEMANTIC_PIN_UNDEFINED" to {
                file(
                    "e1.txt",
                    chapter(1, "@ Rue\n\n10:00 Rue: Show me.\n\n? Which\n- [pin P07] It => Yes.\n- [x] No => No."),
                )
            },
            "SEMANTIC_CLOCK_BACK" to {
                file("e1.txt", chapter(1, "@ Rue\n\n10:00 Rue: Hello.\n09:00 ME: Hi."))
            },
            "STORY_PHONE_UNSURE" to {
                file("e1.txt", chapter(1, "@ Rue\n\n10:00 Rue: Look.\n# PHONE: Ash, from 10:10\n@ Rue\n10:11 Rue: So."))
            },
            "STORY_PHONE_CLOCK" to {
                val day = "# PHONE: Ash, from 09:00\n@ Rue\n17:30 Rue: Look."
                file("e1.txt", chapter(1, "$day\n# PHONE: Rue, from 09:05\n@ Ash\n17:31 Ash: Yes."))
            },
            "STORY_SAME_MESSAGE_DIFFERS" to {
                val one = "# PHONE: Ash, from 09:00\n@ Rue\n# SAME: M0101\n09:06 ME: Coming."
                file("e1.txt", chapter(1, "$one\n# PHONE: Rue, from 09:07\n@ Ash\n09:08 Ash: So."))
            },
        )

    @Test
    fun everyQuestionThatStopsTheEveningHasItsOwn() {
        assertEquals(Questions.rows.filterValues { it.stops }.keys, evenings.keys)
    }

    @Test
    fun anAnswerInWordsOpensNoDoor() {
        for ((code, prepare) in evenings) {
            val evening = evening().apply(prepare)
            val before = evening.state()
            val first = evening.move()
            assertTrue(first.refused, code)
            assertTrue(
                code in first.questions.map { it.doubt.code },
                "$code: ${first.questions.map { it.doubt }} ${first.faults}",
            )
            val answers = first.questions.joinToString("\n") { "[[answer]]\nid = \"${it.id}\"\nsay = \"yes\"" }
            evening.place
                .resolve("book")
                .createDirectories()
                .resolve("answers.toml")
                .writeText(answers)
            val second = evening.move()
            assertTrue(second.refused, code)
            assertEquals(first.questions.map { it.id }, second.questions.map { it.id }, code)
            val page = MovePage(second)
            assertTrue(page.headline.startsWith("It cannot be played tonight."), code)
            assertTrue("\"playable\": false" in page.json(), code)
            assertEquals(before, evening.state(), code)
        }
    }

    /** She can always get out again: what the third column of docs/questions.md tells her to do works. */
    @Test
    fun aBrokenSealIsMendedTheWayTheQuestionSays() {
        val evening = evening().apply(evenings.getValue("STORY_SEAL_BROKEN"))
        val changed = evening.season.resolve("e1.txt").readText()
        evening.replace = setOf(1)
        assertFalse(evening.move().refused, "the one in the folder is right")
        assertEquals(chapter(1), evening.season.resolve("e1.txt").readText())

        evening.season.resolve("e1.txt").writeText(changed)
        evening.file("e1.txt", changed)
        assertFalse(evening.move().refused, "the change was hers")
        assertEquals(changed, evening.season.resolve("e1.txt").readText())

        evening.replace = emptySet()
        evening.season.resolve("e1.txt").deleteExisting()
        assertFalse(evening.move().refused, "a chapter that is gone comes back when it is the same")
        assertEquals(changed, evening.season.resolve("e1.txt").readText())
        assertFalse(evening.move().refused)
    }
}
