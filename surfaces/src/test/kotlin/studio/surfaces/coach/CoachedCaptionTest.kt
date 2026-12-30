package studio.surfaces.coach

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.routeAnswer
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.ir.Target
import studio.script.model.words.P61Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolSession
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.leak.english
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val READ_MS = 3_000L
private const val REST_MS = 2_500L
private const val MOVE_MS = 1_300L
private const val TAP_MS = 16L
private const val LONG = 40
private const val SLOWER = 3
private const val NONE = 0
private const val ONE = 1
private const val NEAR = 0.3f
private const val FAR = 0.7f
private const val BUTTON_DP = 80
private const val IN_BUTTON = 40f
private val START = Finger(NEAR, NEAR)
private val END = Finger(NEAR, FAR)
private val INSIDE = Offset(IN_BUTTON, IN_BUTTON)

/** Who has turned movement off gets the coach's movement as a sentence. He has to be able to read it, or to hear it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CoachedCaptionTest {
    private var touched = NONE
    private var heard: (() -> Boolean)? = null
    private var words = english
    private var patience: AccessibilityManager? = null
    private val open = mutableStateOf(true)
    private val hint get() = words.text(P61Words.LEAK_COACH)

    private val tool =
        object : SurfacePlugin {
            override val kind = "leak"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) {
                val hears = remember(request) { heard }
                val press = { if (hears == null || hears()) touched++ }
                Box(Modifier.fillMaxSize()) { Box(Modifier.size(BUTTON_DP.dp).clickable(onClick = press)) }
            }
        }
    private val nobody =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) = error("Nobody answers here")

            override fun choose(optionIndex: Int) = error("Nobody answers here")

            override fun dismiss() = Unit
        }

    /** The tool with the coach as the app puts it around, at the question that opens it. */
    private fun asked(
        still: Boolean = true,
        main: CoroutineDispatcher = Dispatchers.Main.immediate,
        play: ToolSession.(SpokenScreen) -> Unit,
    ) = ToolSession("p61").use { phone ->
        while (phone.step.block == Block.NeedsSend || phone.choice.tool != "leak") {
            phone.play(if (phone.step.block == Block.NeedsSend) Input.Send else Input.Choose(phone.index, NONE))
        }
        val coached = tool.coached(phone.session, gesture = Gesture(START, END, P61Words.LEAK_COACH))
        val request = SurfaceRequest("leak", checkNotNull(phone.state.interaction))
        spokenScreen(main, {
            StudioTheme(dark = false, reduceMotion = still) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides words,
                    LocalAccessibilityManager provides patience,
                ) {
                    if (open.value) coached.Surface(request, nobody)
                }
            }
        }) { phone.play(this) }
    }

    private fun SpokenScreen.sentence(): SemanticsNode? = nodes().singleOrNull { it.label == hint }

    private fun SpokenScreen.region(): SemanticsNode =
        nodes().single { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }

    private fun ToolSession.seen(): Boolean {
        settle()
        return "leak" in state.viewState.coached
    }

    private fun SpokenScreen.again() {
        open.value = false
        nodes()
        open.value = true
    }

    @Test
    fun theSentenceStandsLongEnoughToBeReadAndIsSaid() =
        asked { screen ->
            val before = screen.initialNodes().single { SemanticsProperties.LiveRegion in it.config }
            assertEquals("", before.label, "the place is there before the words are, so a reader notices them")
            screen.advance(READ_MS)
            assertEquals(hint, screen.region().label)
            assertEquals(before.id, screen.region().id)
            assertTrue(hint in screen.readAloud())
            assertFalse(seen(), "it still stands")
            screen.advance(REST_MS)
            assertEquals(null, screen.sentence(), "it goes by itself")
            assertTrue(seen())
            screen.again()
            assertEquals(null, screen.sentence(), "once is enough")
        }

    /** He has told his phone that he needs more time to read. */
    @Test
    fun whoeverNeedsLongerToReadGetsLonger() {
        patience =
            object : AccessibilityManager {
                override fun calculateRecommendedTimeoutMillis(
                    originalTimeoutMillis: Long,
                    containsIcons: Boolean,
                    containsText: Boolean,
                    containsControls: Boolean,
                ) = if (containsText) originalTimeoutMillis * SLOWER else originalTimeoutMillis
            }
        asked { screen ->
            screen.advance(READ_MS + REST_MS)
            assertTrue(screen.sentence() != null)
        }
    }

    @Test
    fun whoeverClosesTheToolTooEarlyGetsItAgain() =
        asked { screen ->
            assertTrue(screen.sentence() != null)
            screen.again()
            assertFalse(seen())
            assertTrue(screen.sentence() != null)
        }

    @Test
    fun hisFingerEndsItAndStillReachesTheTool() =
        asked { screen ->
            assertTrue(screen.sentence() != null)
            screen.touch(listOf(INSIDE))
            assertEquals(null, screen.sentence())
            assertEquals(ONE, touched)
            assertTrue(seen())
        }

    /**
     * May a hint ever take a touch that was meant for the thing under it? No. A tool hands in what he saw, and an answer to
     * an older phone is refused. So nothing may change on the phone between his finger's coming and its going.
     */
    @Test
    fun theVeryFirstTouchIsAnAnswer() {
        val rests = listOf(TAP_MS, READ_MS + REST_MS)
        for ((still, rest) in listOf(true, false).flatMap { still -> rests.map { still to it } }) {
            touched = NONE
            asked(still) { screen ->
                val saw = state
                val answer =
                    Input.Submit(
                        index,
                        choice.options
                            .first()
                            .targets
                            .first(),
                    )
                // While his finger is down the phone goes on, and what the coach has told it has happened.
                heard = {
                    settle()
                    session.routeAnswer(saw, answer, { error("the answer is right") }) {}
                }
                screen.again()
                assertTrue(screen.sentence() != null || screen.region().description == hint, "the coach stands")
                screen.touch(listOf(INSIDE), rest)
                assertEquals(ONE, touched, "the tool hears it, less motion: $still, a finger that rests: $rest")
                assertTrue(screen.sentence() == null && screen.region().description != hint, "the hint goes")
                assertTrue(seen())
            }
        }
    }

    /** On the phone an effect waits its turn, so a finger can be faster than the words. They do not come after it. */
    @Test
    fun aFingerThatIsFasterThanTheWordsEndsThemToo() =
        asked(main = Dispatchers.Main) { screen ->
            screen.initialNodes()
            screen.touch(INSIDE)
            assertEquals(null, screen.sentence())
            assertEquals(ONE, touched)
            assertTrue(seen())
        }

    @Test
    fun aLongSentenceIsNotCut() {
        words = Lexicon(mapOf(P61Words.LEAK_COACH to List(LONG) { "word" }.joinToString(" ")))
        asked { screen ->
            val lines = mutableListOf<TextLayoutResult>()
            val sentence = checkNotNull(screen.sentence())
            assertTrue(sentence.config[SemanticsActions.GetTextLayoutResult].action?.invoke(lines) == true)
            assertTrue(lines.single().lineCount > ONE && !lines.single().hasVisualOverflow)
        }
    }

    /** The movement is for the eye. Whoever listens is told the same in words, and nobody sees them. */
    @Test
    fun aReaderIsToldTheMovementInWords() =
        asked(still = false) { screen ->
            assertEquals(null, screen.sentence())
            assertEquals(hint, screen.region().description)
            assertTrue(hint in screen.readAloud())
            screen.advance(MOVE_MS)
            assertEquals("", screen.region().description)
            assertTrue(seen())
        }
}
