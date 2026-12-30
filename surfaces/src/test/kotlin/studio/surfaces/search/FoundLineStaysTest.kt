package studio.surfaces.search

import android.os.Handler
import android.os.Looper
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/**
 * He has found the line, and his finger is on the way to the button when the story goes on. The button that went away for a
 * moment let the finger fall on the line, and he stood in the chat instead of before the question.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class FoundLineStaysTest : ConversationFixture() {
    private var use = ""
    private var yes = ""

    @Test
    fun aFingerOnTheButtonIsHeardWhileTheStoryGoesOn() =
        found { run ->
            Handler(Looper.getMainLooper()).postDelayed({ run.goOn() }, FRAME)
            touch(listOf(uses().first().center), REST)
            assertTrue(nodes().any { it.label == yes }, "He pressed and nobody asks: ${nodes().map { it.label }}")
        }

    @Test
    fun theButtonStaysWhereItIsWhileThePageLooksAgain() =
        found { run ->
            val there = uses()
            run.goOn()
            repeat(MOMENTS) {
                advance(FRAME)
                assertEquals(there, uses(), "after $it frames")
            }
        }

    /** What was found for other words is no answer to these. */
    @Test
    fun otherWordsTakeTheButtonAwayAtOnce() =
        found {
            type("receipt")
            assertEquals(emptyList(), uses())
            advance(SETTLED)
            assertEquals(ONE, uses().size)
        }

    private fun found(play: SpokenScreen.(VirtualDirector<TitleSession, SessionState>) -> Unit) =
        playing(target = TERM).use { run ->
            val plugin =
                searchSurface(
                    run.director,
                    title(),
                    EmptyCoroutineContext,
                    { _, _ -> error("In the chat") },
                    SearchFeedback(run.director),
                )
            val request = SurfaceRequest(plugin.kind, checkNotNull(run.director.state.value.interaction))
            spokenScreen({
                use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
                yes = Studio.lexicon.text(LexKeys.DECISION_CONFIRM)
                plugin.Surface(request, NoHost)
            }) {
                type(TERM)
                advance(SETTLED)
                assertTrue(uses().isNotEmpty(), "nothing is found")
                play(run)
            }
        }

    /** Any news will do. The question is still the same one. */
    private fun VirtualDirector<TitleSession, SessionState>.goOn() {
        val before = director.state.value
        director.intent(Intent.SetPace(Pace.FAST))
        advanceUntilIdle()
        assertNotSame(before, director.state.value)
        assertEquals(
            before.interaction?.index,
            director.state.value.interaction
                ?.index,
        )
    }

    private fun SpokenScreen.uses(): List<Rect> = initialNodes().filter { it.label == use }.map { it.boundsInRoot }

    private fun SpokenScreen.type(text: String) {
        val edit = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
        assertTrue(edit(AnnotatedString(text)))
        advance(FRAME)
    }

    private object NoHost : SurfaceHost<Target> {
        override fun submit(target: Target) = error("Not yet")

        override fun choose(optionIndex: Int) = error("No list")

        override fun dismiss() = error("The search has gone away")
    }

    private companion object {
        const val FRAME = 16L
        const val REST = 64L
        const val SETTLED = 500L
        const val MOMENTS = 40
        const val ONE = 1
    }
}
