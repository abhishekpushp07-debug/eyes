package studio.app.walk

import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.app.Disturbance
import studio.app.FrameApp
import studio.app.SlicePlayer
import studio.app.disturb
import studio.app.reopen
import studio.app.walk.RungPacks.Companion.rung
import studio.app.walk.hands.SearchHand
import studio.app.walk.hands.aside
import studio.app.walk.hands.confirm
import studio.app.walk.hands.targets
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.call
import studio.kernel.TitleId
import studio.script.model.LexKeys
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Target
import studio.script.model.words.P64Words
import studio.sim.walk.WalkPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Somebody rings while he holds the last paper that he may read. He takes the call, the app is ended during it, he comes back.
 * He is on the line, and when the call is over the paper lies where he left it: on the smallest glass, in the largest letters.
 */
@Config(application = CalledAwayWalkTest.App::class, qualifiers = "w360dp-h568dp-mdpi")
internal class CalledAwayWalkTest : WalkCase() {
    @Test fun `the strange phone rings`() = holding(paper) { it.takesTheCallOnTheStrangePhone {} }

    @Test fun `the strange phone rings, and the app is ended during the call`() =
        holding(paper) { it.takesTheCallOnTheStrangePhone(ended) }

    /** He has not opened the call, it has come to him. */
    @Test fun `a call costs none of his minutes`() =
        holding(
            paper,
            over = false,
        ) { it.takesTheCallOnTheStrangePhone {} }

    /** The story knows nothing of this one. The app was asleep behind it and is ended there. */
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `somebody really rings, and the app is ended during the call`() =
        holding(paper) { evening ->
            evening.stage.player.reopen {
                (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler.advanceTimeBy(A_LONG_CALL)
            }
            evening.glass.pause(READS)
            evening.lies("After a real call")
            evening.putsItAway()
        }

    private class Evening(
        val stage: WalkStage,
        val glass: Glass,
        val asked: Asked,
        private val page: Page,
    ) {
        private val place = checkNotNull(place())
        private val left = asked.minutes()
        private val call: CallState get() = stage.player.state.call

        private fun row() = glass.shown.firstOrNull { it.tells(page.words) }

        /** How far the words stand under the head of the page. A line that he has marked may have a bar over both. */
        private fun place(): Float? {
            val head =
                page.head?.let { name ->
                    glass.shown
                        .first { it.says(name) }
                        .bounds.top
                } ?: TOP
            return row()?.let { it.bounds.top - head }
        }

        private fun seen() = "He sees ${glass.shown.flatMap { it.words }}"

        /** It is open at the same place, and his time is as it was. */
        fun lies(at: String) {
            assertEquals(left, asked.minutes(), "$at he has other minutes. ${seen()}")
            assertEquals(place, row()?.let { place() }, "$at it does not lie where he left it. ${seen()}")
        }

        /** He has said where the van was. Then she rings, and when she has hung up the story asks once more. */
        fun takesTheCallOnTheStrangePhone(away: WalkStage.() -> Unit) {
            page.answers(this)
            talks(RungPacks.THERE, away)
            // The next question introduces itself, and he puts that away.
            if (glass.shown.any { Can.DISMISS in it.can }) glass.back()
            glass.pause(SOON)
            lies("After the call")
            glass.pause(A_MINUTE)
            lies("A minute later")
            assertTrue(glass.shown.any { it.tells(RungPacks.ONCE_MORE) }, "He does not know what is asked. ${seen()}")
            if (left != NOTHING) return
            putsItAway()
            assertNull(asked.minutes(), "The strange phone is still his. ${seen()}")
        }

        fun marksTheRow() {
            glass.press(checkNotNull(row()))
            glass.pause(READS)
            glass.press(glass.await("the button beside the line") { button(asked.words.text(LexKeys.EVIDENCE_USE)) })
            glass.pause(READS)
            glass.confirm(asked)
        }

        /** It rings until he takes it, and while they talk nothing else lies in front of him. */
        private fun talks(
            words: String,
            away: WalkStage.() -> Unit,
        ) {
            val answer = asked.words.text(P64Words.ANSWER)
            glass.await("the button that takes the call") { button(answer) }
            glass.pause(READS)
            assertNull(row(), "What he read lies over the ring")
            glass.press(glass.await("the button that takes the call") { button(answer) })
            glass.pause(SOON)
            onTheLine(words)
            stage.away()
            onTheLine(words)
            glass.pause(SOON)
            stage.player.advanceUntil("the end of the call") { call == CallState.Idle }
            glass.pause(READS)
        }

        private fun onTheLine(words: String) {
            assertIs<CallState.Connected>(call)
            assertTrue(glass.shown.any { it.tells(words) }, "He does not see what is said. ${seen()}")
            assertNull(row(), "What he read lies over the call")
        }

        /** Nobody takes it from him, and once he has put it away the story hears that his time is over. */
        fun putsItAway() {
            val heard = stage.player.state.committedInputs
            glass.back()
            glass.pause(READS)
            assertEquals(heard.inc(), stage.player.state.committedInputs, "The story has not heard it. ${seen()}")
        }
    }

    /** What he holds, known by some of its [words], and how he answers from there. */
    private class Page(
        val words: String,
        val head: String?,
        val opens: (Glass, Asked) -> Unit,
        val answers: (Evening) -> Unit,
    )

    /** The question waits. When his time is [over], what he reads is the last that he may. */
    private fun holding(
        page: Page,
        over: Boolean = true,
        then: (Evening) -> Unit,
    ) {
        val before = RuntimeEnvironment.getFontScale()
        RuntimeEnvironment.setFontScale(LARGEST)
        try {
            assertFailsWith<Enough> {
                stage { stage ->
                    val plan =
                        WalkPlan.of(
                            stage.title.pack.rung(),
                            stage
                                .season()
                                .first()
                                .pack
                                .rung(),
                        )
                    stage.play(listOf(plan), Hands.standard.with(reader(stage, page, over, then)))
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    private fun reader(
        stage: WalkStage,
        page: Page,
        over: Boolean,
        then: (Evening) -> Unit,
    ) = object : Hand {
        override val answers = SearchHand.answers

        override fun play(
            glass: Glass,
            asked: Asked,
        ) {
            if (asked.targets.first() is DetailTarget) return SearchHand.play(glass, asked)
            glass.aside(asked)
            page.opens(glass, asked)
            glass.pause(READS)
            if (over) stage.player.looksAtEverything(asked)
            val row = glass.scrollsTo(page.words)
            glass.pause(READS)
            assertEquals(over, asked.minutes() == NOTHING, "He has ${asked.minutes()} minutes in front of ${row.words}")
            assertEquals(CallState.Idle, stage.player.state.call, "Nobody rings yet")
            then(Evening(stage, glass, asked, page))
            throw Enough()
        }
    }

    /** Columns that pan to the side lie in a list of the same size, and only one of the two goes down. */
    private fun Glass.scrollsTo(words: String): Seen {
        for (way in listOf(DOWN, UP)) {
            repeat(PAGES) {
                shown.firstOrNull { it.tells(words) }?.let { return it }
                for (list in shown.filter { Can.SCROLL in it.can }) scroll(list, list.bounds.height * way)
            }
        }
        throw Lost("Not on the page: $words")
    }

    private fun SlicePlayer.looksAtEverything(asked: Asked) {
        val all = asked.files().map { Target.File(it.id) } + asked.chats().map { Target.Thread(it) }
        for (thing in all) session.intent(Intent.Look(state.playback, thing))
    }

    private class Enough : RuntimeException()

    internal class App : WalkApp(TitleId("p58")) {
        override fun source(): PackSource = RungPacks(super.source())
    }

    private companion object {
        const val NOTHING = 0
        const val TOP = 0f
        const val PAGES = 9
        const val DOWN = 0.4f
        const val UP = -0.4f
        const val LARGEST = 2f
        const val SOON = 1_000L
        const val READS = 5_000L
        const val A_MINUTE = 60_000L
        const val A_LONG_CALL = 600_000L
        val ended: WalkStage.() -> Unit = { player.disturb(Disturbance.RECREATE) {} }

        /** The answer stands in it. */
        val paper =
            Page(
                words = "Doors locked",
                head = "Entry",
                opens = { glass, asked ->
                    asked.open("files")
                    val name =
                        asked
                            .files()
                            .first { it.id.value == "cars" }
                            .details.name
                    glass.press(glass.find("the paper") { it.says(name) && Can.PRESS in it.can })
                },
                answers = { it.marksTheRow() },
            )
    }
}
