package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.HushSenses
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.RoomSound
import studio.surfaces.hearing.TypingPace
import studio.surfaces.hearing.hearing
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.tokens.Haptics
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The quiet in virtual time, one frame after another. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HushTest {
    @Test
    fun nothingIsTypedAndNothingBlinksForTheWholeQuiet() {
        val frames = Page(still = false).fall()
        val landed = frames.indexOfFirst { it.way == ON_THE_RAIL }
        val over = frames.indexOfFirst { it.fallen && !it.lying }
        assertTrue(frames.first().letters < frames[landed].letters, "Typing went on while the paper was on its way")
        assertLasted(SLIDE_MS, landed)
        assertLasted(QUIET_MS, over - landed)
        val quiet = frames.subList(landed, over)
        assertTrue(quiet.all { it.letters == quiet.first().letters })
        assertTrue(quiet.all { it.cursor && it.way == ON_THE_RAIL })
        assertTrue(frames.last().letters > quiet.last().letters, "The pen goes on where it stopped")
    }

    @Test
    fun theCursorStandsInSightEvenWhenThePaperFallsInItsDarkHalf() {
        val dark: Page.() -> Boolean = { !state.pen.showsCursor(SPOKEN_LINE) }
        val frames = Page(still = false, typed = SPOKEN_LINE, falls = dark).fall()
        val quiet = frames.filter { it.lying }
        assertTrue(quiet.isNotEmpty() && frames.any { !it.cursor }, "It never was dark")
        assertTrue(quiet.all { it.cursor })
    }

    @Test
    fun withReducedMotionNothingMovesAndTheQuietIsHalf() {
        val frames = Page(still = true).fall()
        val over = frames.indexOfFirst { it.fallen && !it.lying }
        assertTrue(frames.take(over).all { it.way == ON_THE_RAIL })
        assertLasted(SHORT_MS, over)
    }

    /** He is called away in the quiet. The room waits for him, and the rest of his phone is not silent with it. */
    @Test
    fun whoIsAwayWhenTheQuietIsOverHearsHisPhoneAgain() {
        val page = Page(still = true, back = { awaitCancellation() })
        val sounds = mutableListOf<String?>()
        val frames = page.fall { sounds += heard.lastOrNull() }
        assertTrue("sink $SINK_MS" in sounds)
        assertEquals("rise", sounds.last())
        assertTrue(frames.none { it.fallen } && frames.last().lying, "His paper lies there until he is back")
    }

    /** The library, another evening, a question that closes itself: the page is gone in the middle of the quiet. */
    @Test
    fun thePageThatGoesInTheQuietTakesTheSilenceWithIt() {
        val page = Page(still = false)
        val sounds = mutableListOf<String?>()
        page.fall {
            if (state.hush.lying) here = false
            sounds += heard.lastOrNull()
        }
        val gone = sounds.indexOf("sink $SINK_MS")
        assertTrue("sink $SINK_MS" in sounds, "$sounds")
        assertLasted(FRAME, sounds.indexOf("rise") - gone)
        assertEquals("rise", sounds.last())
    }

    @Test
    fun aTouchCannotHurryTheRoom() {
        val page = Page(still = false)
        val before = page.fall { if (state.hush.lying) assertTrue(state.pen.finish(SPOKEN_LINE)) }
        assertEquals(Page(still = false).fall(), before)
    }

    @Test
    fun theSameKnockTheSameTouchTheSameSilence() {
        val page = Page(still = false)
        page.fall()
        assertEquals(listOf("knock", "touch", "sink $SINK_MS", "rise"), page.heard)
    }

    /** The test of the phase: whoever watches or listens closely must not learn anything before the room answers. */
    @Test
    fun rightAndWrongAreTheSameToTheFrame() {
        val right = watched(paperQuestion(vanLine, result = ChoiceResult.RIGHT))
        val wrong = watched(paperQuestion(vanLine, result = ChoiceResult.WRONG))
        val useless = watched(paperQuestion(Target.File(ticket)))
        assertEquals(right, wrong)
        assertEquals(right, useless)
        assertLasted(QUIET_MS + SLIDE_MS, right.count { it != TOUCH })
    }

    /** The clock of a phone ticks in frames, so a time can only be met to one of them at each end. */
    private fun assertLasted(
        ms: Long,
        frames: Int,
    ) = assertTrue(frames * FRAME in ms - FRAME - FRAME..ms + FRAME + FRAME, "$frames frames are not $ms ms")

    private data class Frame(
        val way: Float,
        val letters: Int,
        val cursor: Boolean,
        val lying: Boolean,
        val fallen: Boolean,
    )

    /** A page whose newest line is being typed while the paper falls, unless it was [typed] before. The paper [falls] as soon as that is true. */
    private class Page(
        private val still: Boolean,
        typed: Int = FIRST,
        private val falls: Page.() -> Boolean = { true },
        private val back: suspend () -> Unit = {},
    ) {
        val state = HearingState(typed).apply { table.has(papers) }
        val heard = mutableListOf<String>()
        var here by mutableStateOf(true)
        private val sheet =
            RecordSheet(
                TITLE,
                persistentListOf(
                    RecordRow(FIRST, "Kit", "Go on."),
                    RecordRow(SPOKEN_LINE, "Nell", WORDS, spokenMs = LONG),
                ),
            )
        private var fallen = false
        private val sound =
            object : RoomSound {
                override fun knock() = note("knock")

                override fun sink(ms: Int) = note("sink $ms")

                override fun rise() = note("rise")
            }

        private fun note(what: String) {
            heard += what
        }

        fun fall(eachFrame: Page.() -> Unit = {}): List<Frame> {
            val frames = mutableListOf<Frame>()
            spokenScreen({ desk() }) {
                repeat(FRAMES) {
                    advance(FRAME)
                    eachFrame()
                    val letters = state.pen.letters(SPOKEN_LINE, TypingPace(WORDS, LONG))
                    val hush = state.hush
                    frames += Frame(hush.way, letters, state.pen.showsCursor(SPOKEN_LINE), hush.lying, fallen)
                }
            }
            return frames
        }

        @Composable
        private fun desk() =
            StudioTheme(reduceMotion = still) {
                if (here) {
                    hearingDesk {
                        hearing(sheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {}))
                        LaunchedEffect(state) {
                            snapshotFlow { falls() }.first { it }
                            val senses = HushSenses(sound) { if (it == Haptics.tick) note("touch") }
                            state.hush.fall(papers.first(), still, senses, back)
                            fallen = true
                        }
                    }
                }
            }
    }

    /** All that can be seen, heard and felt from the moment the paper leaves his hand until something comes of it. */
    private fun watched(question: HearingQuestion): List<String> =
        HearingSession(talk, listOf(question, paperQuestion(vanLine))).use { hearing ->
            val seen = mutableListOf<String>()
            var answered = false
            val host =
                object : SurfaceHost<Target> {
                    override fun submit(target: Target) {
                        answered = true
                    }

                    override fun choose(optionIndex: Int) = Unit

                    override fun dismiss() = Unit
                }
            val plugin = HearingPlugin(hearing.session, hearing.cast, emptyList(), NoSitting)
            val request = SurfaceRequest(plugin.kind, checkNotNull(hearing.state.interaction))
            spokenScreen({
                StudioTheme(reduceMotion = false) {
                    hearingDesk {
                        CompositionLocalProvider(
                            LocalAnswerMiss provides { answered = true },
                            LocalHapticPlayer provides { seen += TOUCH },
                        ) { plugin.Surface(request, host) }
                    }
                }
            }) {
                nodes().first { it.clickable && it.label == GATE_BOOK }.activate()
                nodes().single { it.label == VAN }.activate()
                nodes().single { it.label == HearingWords.ENGLISH.lexicon.text("hearing.paper.lay") }.activate()
                while (!answered) {
                    check(seen.size < FRAMES) { "The room never answered" }
                    seen += initialNodes().joinToString("|") { "${it.description}${it.label}${it.boundsInRoot}" }
                    advance(FRAME)
                }
            }
            seen
        }

    private companion object {
        const val FRAME = 16L
        const val FRAMES = 120
        const val SLIDE_MS = 180L
        const val QUIET_MS = 1_200L
        const val SHORT_MS = 600L
        const val SINK_MS = 120
        const val FIRST = 1
        const val TOUCH = "touch"
        const val ON_THE_RAIL = 1f
        const val SPOKEN_LINE = 2
        const val LONG = 6_000L
        const val WORDS = "I was at home, and nobody can tell you anything else about that evening."
        const val VAN = "21:12, in, one van"
        val talk = listOf(spoken("Nell: \"$AT_HOME\"", "10:03"), spoken("Kit: \"Thank you.\"", "10:04"))
    }
}
