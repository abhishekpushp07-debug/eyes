package studio.ui.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.Vocab
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Nothing
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.visibleTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A question never lies over the line that asks it, and a refusal stands where he pressed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Parts of the time it takes to read one line.
internal class QuestionWaitTest {
    private val story =
        NoticeProgram(
            listOf(Op.Enter(NoticePlayback.chat), Op.Say(NoticePlayback.sender, Body.Text(LINE)), Op.Ask(0)),
            follow = true,
            vocab = Vocab(tools = mapOf(WORD to "search")),
        )

    private fun episode(vararg targets: Target) =
        EpisodePack(
            story.episode.header,
            story.episode.ops,
            listOf(
                InteractionDef(
                    Presentation.TOOL,
                    "search",
                    Resolution.COMMIT,
                    "$WORD · $QUESTION",
                    null,
                    listOf(OptionDef("Continue", targets = targets.toList())),
                ),
            ),
        )

    @Test
    fun theSheetComesWhenTheLineCanHaveBeenReadAndSaysTheToolOnce() =
        phone { time, view ->
            assertEquals(1, view.bars())
            assertFalse(view.sheet())
            view.pass(time, FRAMES_TO_READ / 2)
            assertFalse(view.sheet())
            view.pass(time, FRAMES_TO_READ)
            assertTrue(view.sheet())
            assertEquals(1, view.shellText().count { WORD in it })
        }

    @Test
    fun aTouchOnTheBarOpensAtOnceAndNoSheetComesAfterIt() =
        phone { time, view ->
            view.press { it.spoken()?.endsWith(QUESTION) == true }
            assertTrue(WORD in view.shellText())
            view.pass(time, FRAMES_TO_READ * 2)
            assertFalse(view.sheet())
            view.tapShell(WORD)
            assertTrue(WRONG in view.shellText())
        }

    @Test
    fun aScreenReaderHearsTheQuestionAndNothingJumpsUnderHisFinger() {
        val manager =
            checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
        val reader = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
        shadowOf(manager).run {
            setEnabledAccessibilityServiceList(listOf(reader))
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
        phone { time, view ->
            view.pass(time, FRAMES_TO_READ * 2)
            assertFalse(view.sheet())
            val bar = view.shellNodes().single { it.spoken()?.endsWith(QUESTION) == true }
            assertEquals(LiveRegionMode.Polite, bar.config.getOrNull(SemanticsProperties.LiveRegion))
        }
    }

    @Test
    fun aRefusalStandsAtTheFingerUntilHePressesAgain() =
        phone { time, view ->
            view.press { it.spoken()?.endsWith(QUESTION) == true }
            view.tapShell(WORD)
            val button = view.shellNodes().single { it.says(WRONG) }.boundsInRoot
            view.touch(button.center)
            val hint = view.refusal().single().boundsInRoot
            // The button lies at the very top, so the line stands below the finger. It never lies under it.
            assertTrue(hint.top - button.center.y in 1f..NEAR, "$hint $button")
            assertEquals(button, view.shellNodes().single { it.says(WRONG) }.boundsInRoot)
            view.pass(time, FRAMES_TO_READ * 2)
            assertEquals(1, view.refusal().size)
            view.touch(Offset(EDGE, view.height - EDGE))
            assertTrue(view.refusal().isEmpty())
        }

    @Test
    fun answersPutAsideLeaveOneLineThatBringsThemBack() =
        phone { _, view ->
            val answers = Lexicons.defaults.text(LexKeys.DECISION_SHOW_OPTIONS)
            view.press { it.spoken()?.endsWith(QUESTION) == true }
            view.tapShell(answers)
            view.tapShell("Minimize")
            assertEquals(0, view.bars())
            assertEquals(1, view.shellText().count { it == QUESTION })
            assertEquals(1, view.shellText().count { it == answers })
            view.tapShell(QUESTION)
            assertTrue(WRONG in view.shellText())
        }

    /** Decision 141: a button that says nothing belongs to a question that takes it, and to no other. */
    @Test
    fun onlyAQuestionThatTakesSilenceHasTheButtonForIt() {
        val silence = "Say nothing"
        phone { _, view ->
            view.press { it.spoken()?.endsWith(QUESTION) == true }
            assertTrue(WORD in view.shellText() && silence !in view.shellText(), "${view.shellText()}")
        }
        phone(Nothing) { _, view -> assertEquals(1, view.shellText().count { it == silence }) }
    }

    private fun phone(
        vararg targets: Target,
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) {
        story.session(episode(*targets)).use { time ->
            val plugins = Plugins(emptyList(), listOf("card", "search").map { Tool(it, time.director) })
            val installed = PhoneInstallation(time.director, story.title, plugins, time.clock) { Services }
            time.advanceUntilIdle()
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(NoticePlayback.chat))
            time.untilAsked()
            withShell(
                { StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) } },
            ) { check(time, it) }
        }
    }

    private fun SemanticsNode.spoken(): String? =
        config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()

    private fun ComposeView.bars(): Int = shellNodes().count { it.spoken()?.endsWith(QUESTION) == true }

    private fun ComposeView.sheet(): Boolean = QUESTION in shellText()

    private fun ComposeView.refusal() =
        shellNodes().filter { it.says(Lexicons.defaults.text(LexKeys.TOOL_MISS_DEFAULT)) }

    private fun ComposeView.press(which: (SemanticsNode) -> Boolean) {
        val action = shellNodes().single(which).config[SemanticsActions.OnClick].action
        assertTrue(action?.invoke() == true)
        settleShell()
    }

    private fun ComposeView.touch(at: Offset) {
        val since = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(since, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
            dispatchTouchEvent(event)
            event.recycle()
            settleShell()
        }
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private class Tool(
        override val kind: String,
        private val owner: TitleSession,
    ) : SurfacePlugin {
        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) {
            val miss = LocalAnswerMiss.current
            PrimaryButton(WRONG, { miss(owner.state.value) })
        }
    }

    private companion object {
        const val WORD = "LOOK"
        const val QUESTION = "Which bill is false?"
        const val WRONG = "This one"
        const val LINE = "The bill says ten past nine, but the gate was shut at nine. Look at it, please."

        // 79 letters at 24 in a second, in frames of 16 ms
        const val FRAMES_TO_READ = 206
        const val NEAR = 60f
        const val EDGE = 20f
    }
}

/** To the very moment in which the question stands there. Whoever lets the clock run on has read everything. */
internal fun VirtualDirector<TitleSession, SessionState>.untilAsked() {
    do advance(TICK_MS) while (director.state.value.visibleTool() == null)
}

/** So many frames of the story and a few of the screen. Only the director knows when he has read. */
internal fun ComposeView.pass(
    time: VirtualDirector<TitleSession, SessionState>,
    frames: Int,
) {
    time.advance(frames * FRAME_MS)
    settleShell()
}

private const val FRAME_MS = 16L
private const val TICK_MS = 1L
