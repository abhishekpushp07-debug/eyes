@file:Suppress("MagicNumber") // Evenings, and how far a finger pulls a page.

package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import studio.engine.paper.WrittenPapers
import studio.engine.phone.Phones
import studio.engine.session.SessionStatus
import studio.engine.sitting.SittingReader
import studio.kernel.PhoneId
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the clerk writes down lies in his files: while the hearing goes on, and two evenings later. The title has no other file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = ThreeEveningsApp::class, qualifiers = "w360dp-h640dp-xhdpi")
internal class RecordInFilesTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun heReadsTheRecordWhileTheyWaitForHimAndTwoEveningsLater() =
        inTheHearing(frames) {
            until(QUESTION)
            opensTheRecord()
            photo("record-tonight")
            assertTrue(said().last() in lines().last(), "he sees the last word: ${lines()}")
            val tonight = readsAll()
            assertEquals(said().size, tonight.size)
            for ((line, words) in tonight.zip(said())) assertTrue(words in line, "$words: $line")
            goTo(ROOM)
            assertTrue(QUESTION in seen() && TABLE in seen(), "he is still asked: ${seen()}")
            assertTrue(offers("Who else has a key to the shutter?") != null)

            answersUntil { state.interaction?.prompt == "What carries it?" }
            opensTheRecord()
            assertTrue(said().size > tonight.size && said().last() in lines().last(), "it has grown: ${lines()}")
            goTo(ROOM)

            endsTheEvening()
            val written =
                WrittenPapers(session)
                    .now(state)
                    .single()
                    .lines
                    .map { it.text }
            assertTrue(written.size > tonight.size)
            val whole = nextEvening(2)
            assertEquals(tonight, whole.take(tonight.size))
            assertEquals(written.size, whole.size)
            for ((line, words) in whole.zip(written)) assertTrue(words in line, "$words: $line")
            endsTheEvening()
            assertEquals(whole, nextEvening(3))
            photo("record-two-evenings-later")
            back()
            photo("files-two-evenings-later")
            val rows =
                nodes()
                    .filter { node ->
                        node.labels().any { it.startsWith("Record") }
                    }.map { it.labels().first() }
            assertEquals(listOf(STATION, STATION, ROOM), rows, "tonight's first")
            assertTrue("Record" !in seen(), "each has its day beside it: ${seen()}")
        }

    /** At a question in words nobody lets him out to his files. He needs none: every line can be read in the room, and the question waits. */
    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi")
    fun atAQuestionInWordsTheWholeRecordLiesBeforeHim() = readsItInTheRoom("record-in-the-room")

    @Test
    @Config(qualifiers = "w360dp-h568dp-mdpi")
    fun inTheLargestLettersToo() = withLargestLetters { readsItInTheRoom("record-in-the-room-largest") }

    private fun readsItInTheRoom(picture: String) =
        inTheHearing(frames) {
            answersUntil { state.interaction?.prompt == PLEA }
            settle(STILL)
            val read = readsAll()
            photo(picture)
            assertEquals(said().size, read.size, "$read")
            for ((line, words) in read.zip(said())) assertTrue(words in line, "$words: $line")
            assertEquals(PLEA, state.interaction?.prompt)
            assertNotNull(offers("Strike the whole charge"), "he is still asked: ${seen()}")
        }

    /** He knows who said it or what was said, and not where. */
    @Test
    @Config(application = HearingApp::class)
    fun whatHeSearchesInHisFilesLeadsHimToTheLine() =
        inTheHearing(frames) {
            until(QUESTION)
            toHisFiles()
            writes("umbrella")
            assertTrue("No matches" in seen(), "${seen()}")
            writes("Marsh")
            assertNotNull(theRow(), "everybody on the page can be found: ${seen()}")
            writes("light off")
            photo("record-searched")
            press("the record", assertNotNull(theRow(), "${seen()}"))
            settle(STILL)
            photo("record-found")
            val line = nodes().single { node -> node.labels().any { "light off" in it } }.boundsInWindow
            val page = nodes().first { SemanticsActions.ScrollBy in it.config }.boundsInWindow
            assertTrue(line.top >= page.top && line.bottom <= page.bottom, "$line in $page")
        }

    /** The records stay in his pocket, tonight's and the old one, and no heading stands over nothing. */
    @Test
    @Config(application = BorrowedPhoneApp::class)
    fun onThePhoneOfSomebodyElseLiesNoneOfHisPapers() =
        inTheHearing(frames) {
            endsTheEvening()
            nextOne()
            assertTrue(holds(PhoneId("bea")), "${Phones.inHand(state)}")
            toHisFiles()
            photo("files-of-hers")
            assertTrue(seen().none { it == "Written down" || it.startsWith("Record") }, "${seen()}")
        }

    /** The smallest phone and the largest letters. Whatever took the phone away, the page lies open and the way out stands over it. */
    @Test
    @Config(application = HearingAway::class, qualifiers = "w360dp-h568dp-mdpi")
    fun theRecordLiesOpenWhereverHeHasBeen() =
        withLargestLetters {
            inTheHearing(frames) {
                until(QUESTION)
                opensTheRecord()
                for ((road, go) in roads) {
                    go(this)
                    rest()
                    // The room has a page of its own.
                    if (offers(TABLE) != null || lines().isEmpty()) toHisFiles()
                    if (road == "The library") photo("record-largest")
                    assertTrue(lines().isNotEmpty(), "$road: ${seen()}")
                    val way = nodes().first { "Files" in it.labels() && it.action() != null }.boundsInWindow
                    assertTrue(way.top >= 0f && way.height >= 48f, "$road: $way")
                    assertTrue(root.readAloud().any(LINE::containsMatchIn), "$road: nobody reads it aloud")
                }
                back()
                assertTrue("Written down" in seen(), "Back leads to the list: ${seen()}")
                photo("files-largest")
            }
        }

    private fun withLargestLetters(walk: () -> Unit) {
        val before = RuntimeEnvironment.getFontScale()
        RuntimeEnvironment.setFontScale(2f)
        try {
            walk()
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    /** Into the next evening and there to the record of the first. */
    private fun SlicePlayer.nextEvening(number: Int): List<String> {
        nextOne()
        assertEquals(number, state.episode.episode)
        opensTheRecord()
        return readsAll()
    }

    private fun SlicePlayer.endsTheEvening() = answersUntil { state.status == SessionStatus.EPISODE_ENDED }

    private fun SlicePlayer.answersUntil(ready: () -> Boolean) {
        repeat(EVERY_ANSWER) {
            if (ready()) return
            answerWithWords(
                state.interaction
                    ?.options
                    ?.lastOrNull { !it.tried }
                    ?.label,
            )
        }
        error("Never: ${state.interaction?.prompt} ${state.status}")
    }

    /**
     * Through the library, and on until he is asked for a paper: before that nobody lets him go. Another phone that was put into
     * his hand lies there locked.
     */
    private fun SlicePlayer.nextOne() {
        leave()
        openParcel("The Last Word")
        rest()
        goOn("the phone in his hand") { !state.director.locked }
        rest()
        until("What do you say to him?")
    }

    /** Out of the room first, if he sits there. */
    private fun SlicePlayer.toHisFiles() {
        if (offers(TABLE) != null) goTo(TABLE)
        goTo("Home")
        goTo("Files")
    }

    private fun SlicePlayer.opensTheRecord() {
        toHisFiles()
        if (lines().isEmpty()) {
            photo("files")
            assertTrue("Written down" in seen(), "his papers have a place of their own: ${seen()}")
            press("the record", assertNotNull(theRow(), "${seen()}"))
            advanceUntil("the page") { lines().isNotEmpty() }
        }
        settle(STILL)
    }

    /** The bar that leads back to the room has the same name. */
    private fun SlicePlayer.theRow() =
        nodes().firstOrNull { node ->
            val labels = node.labels()
            ROOM in labels && labels.any { it.startsWith("Record") } && node.action() != null
        }

    private fun SlicePlayer.writes(words: String) {
        val field = nodes().single { SemanticsActions.SetText in it.config }
        assertTrue(assertNotNull(field.config[SemanticsActions.SetText].action)(AnnotatedString(words)))
        settle(STILL)
    }

    private fun SlicePlayer.goTo(step: String) {
        advanceUntil(step) { offers(step) != null }
        press(step, assertNotNull(offers(step)))
        settle(STILL)
    }

    /** What stands on the page. In the room the newest line is there once more, unseen, for whoever listens to the screen. */
    private fun SlicePlayer.lines(): List<String> {
        val page = nodes().firstOrNull { SemanticsActions.ScrollBy in it.config } ?: return emptyList()
        // The tree holds rows that wait below the edge too, and none of them in the order of the page.
        val rows = page.within().filter { it.layoutInfo.isPlaced && !it.boundsInWindow.isEmpty }
        return rows.sortedBy { it.positionInWindow.y }.flatMap { it.labels() }.filter { LINE.containsMatchIn(it) }
    }

    private fun SemanticsNode.within(): List<SemanticsNode> = listOf(this) + children.flatMap { it.within() }

    private fun SlicePlayer.readsAll(): List<String> {
        pull(-FAR)
        val read = linkedSetOf<String>()
        repeat(EVERY_PULL) {
            read += lines()
            pull(A_LITTLE)
        }
        return read.toList()
    }

    private fun SlicePlayer.pull(by: Float) {
        val page = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
        val _ = page(0f, by)
        settle(STILL)
    }

    private fun SlicePlayer.said(): List<String> =
        assertNotNull(SittingReader(session).view(state)).record.lines.map { it.text }

    private companion object {
        const val QUESTION = "What do you ask her?"
        const val PLEA = "Which paper do you sign?"
        const val STATION = "I. Odell, Quay Street station"
        const val EVERY_ANSWER = 40
        const val FAR = 100_000f
        const val EVERY_PULL = 60

        /** Less than the page shows at once in the largest letters, while he is asked something. */
        const val A_LITTLE = 100f
        val LINE = Regex("^Line \\d+\\.")
        val roads =
            toolRoads.filterKeys { it.startsWith("Back").not() } +
                mapOf<String, (SlicePlayer) -> Unit>(
                    "The library" to {
                        it.leave()
                        it.openParcel("The Last Word")
                    },
                )
    }
}
