package studio.apps.files

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import studio.apps.files.archive.BookSearch
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

@Suppress("MagicNumber") // Line numbers and limits written where they are read.
internal class BookSearchTest {
    private val lines =
        listOf(
            "Where are the keys?",
            "चाबी दराज़ में है।",
            "Chabi daraaz andar rakhi, KEYS alag.",
            "The key-ring, don't lose it. Keys! 5.30 baje 👍🏽ok",
            "Café at 17:05",
        )

    private fun found(
        words: String,
        text: List<String> = lines,
    ): List<String> =
        runBlocking {
            val search = BookSearch(text, Dispatchers.Unconfined)
            search.ask(words)
            val finds = search.finds.value
            // The number on the bar is the number of marks a reader can count.
            assertEquals(finds.marks.size, text.indices.sumOf { finds.on(it + 1).size })
            finds.marks.map { "${it.line}:${text[it.line - 1].substring(it.glyphs)}" }
        }

    @Test
    fun threeLanguagesAreFoundAsTheyAreTyped() {
        assertEquals(listOf("1:keys", "3:KEYS", "4:key", "4:Keys"), found("k"))
        assertEquals(listOf("1:keys", "3:KEYS", "4:Keys"), found("keys"))
        assertEquals(listOf("2:दराज़"), found("दराज़"))
        assertEquals(listOf("2:चाबी दराज़"), found("चाबी दर"))
        assertEquals(listOf("3:daraaz andar"), found("DARAAZ, an"))
        assertEquals(listOf("5:Café"), found("cafe"))
        assertEquals(listOf("4:don't"), found("dont"))
        assertEquals(listOf("4:5.30"), found("5:30"))
        assertEquals(listOf("4:👍🏽ok"), found("ok"))
    }

    @Test
    fun wordsMustStandInTheirOrderAndNothingIsFoundPlainly() {
        assertTrue(found("andar daraaz").isEmpty())
        assertTrue(found("eys").isEmpty())
        assertTrue(found(" ,. ").isEmpty())
        assertEquals(listOf("1:no no", "1:no-no"), found("no no", listOf("no no no, x no-no")))
        runBlocking {
            val search = BookSearch(lines, Dispatchers.Unconfined)
            assertTrue(!search.finds.value.empty)
            search.ask("lamp")
            assertTrue(search.finds.value.empty)
            assertNull(search.finds.value.current)
            search.step(1)
            assertNull(search.finds.value.current)
            search.ask("")
            assertTrue(!search.finds.value.empty)
        }
    }

    @Test
    fun theFirstJumpGoesOnFromThePageAndTheStepsGoRound() =
        runBlocking {
            val search = BookSearch(lines, Dispatchers.Unconfined)
            search.ask("keys", from = 2)
            assertEquals(
                3,
                search.finds.value.current
                    ?.line,
            )
            assertEquals(2, search.finds.value.position)
            val seen =
                List(3) {
                    search.step(1).let {
                        search.finds.value.current
                            ?.line
                    }
                }
            assertEquals(listOf<Int?>(4, 1, 3), seen)
            search.step(-1)
            search.step(-1)
            assertEquals(
                4,
                search.finds.value.current
                    ?.line,
            )
            search.ask("keys", from = 5)
            assertEquals(
                1,
                search.finds.value.current
                    ?.line,
            )
        }

    @Test
    fun anAnswerThatComesLateLandsNowhereElse() =
        runTest {
            val slow = StandardTestDispatcher(testScheduler)
            val last = BookSearch(lines, slow)
            val open = BookSearch(listOf("A lamp"), slow)
            val old = launch(start = CoroutineStart.UNDISPATCHED) { last.ask("keys") }
            old.cancel()
            launch { open.ask("lamp") }
            testScheduler.advanceUntilIdle()
            assertEquals("", last.finds.value.words)
            assertEquals(1, open.finds.value.marks.size)
            // Two questions to one book: the older answer is not shown over the newer one.
            launch { open.ask("la") }
            launch { open.ask("x") }
            testScheduler.advanceUntilIdle()
            assertEquals("x", open.finds.value.words)
        }

    @Test
    fun theOlderQuestionThatIsAnsweredLastIsNotShownOverTheNewerOne() =
        runTest {
            val slow = LastFirst()
            val book = BookSearch(lines, slow)
            launch(start = CoroutineStart.UNDISPATCHED) { book.ask("keys") }
            launch(start = CoroutineStart.UNDISPATCHED) { book.ask("lamp") }
            for (answer in listOf("the newer", "the older")) {
                slow.next()
                testScheduler.advanceUntilIdle()
                assertEquals("lamp", book.finds.value.words, "after $answer answer")
            }
        }

    /** Whatever was asked last is worked on first. */
    private class LastFirst : CoroutineDispatcher() {
        private val waiting = ArrayDeque<Runnable>()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) = waiting.addLast(block)

        fun next() = waiting.removeLast().run()
    }

    @Test
    fun aWordOnBothSidesOfAnEmojiIsOneFind() {
        assertEquals(listOf("1:ok👍ok"), found("ok", listOf("ok👍ok")))
        assertEquals(listOf("1:ok👍ok", "1:ok"), found("ok", listOf("ok👍ok ok")))
    }

    @Test
    fun aFindOnTheVeryLineTheReaderLooksAtIsTheFirst() =
        runBlocking {
            val search = BookSearch(lines, Dispatchers.Unconfined)
            search.ask("keys", from = 3)
            val finds = search.finds.value
            assertEquals(3, finds.current?.line)
            assertEquals(2, finds.position)
        }

    @Test
    fun aYearOfMessagesAnswersEveryLetterWithinAFrame() {
        val words = "keys desk नहीं कल register andar rakhi 17:05 arrival don't lamp दरवाज़ा hello 👍 where".split(' ')
        val random = Random(7)
        val year = List(2_000) { List(12) { words.random(random) }.joinToString(" ") }
        runBlocking {
            val search = BookSearch(year, Dispatchers.Default)
            val first = measureTime { search.ask("") }
            val typed = "register andar rakhi"
            search.ask("k")
            // The quickest of three, so that another program on this computer is not measured.
            val times =
                typed.indices.map { end -> List(3) { measureTime { search.ask(typed.take(end + 1)) } }.min() }
            val expected = year.sumOf { line -> Regex("register andar rakhi").findAll(line).count() }
            assertEquals(expected, search.finds.value.marks.size)
            System.out.appendLine(
                "\nmeasured 2,000 messages: warm-up $first, slowest letter ${times.max()}, median ${times.sorted()[8]}",
            )
            assertTrue(times.max() < 16.milliseconds)
        }
    }
}
