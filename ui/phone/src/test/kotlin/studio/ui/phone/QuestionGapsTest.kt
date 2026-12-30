package studio.ui.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.Vocab
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.icons.Icons
import studio.ui.phone.NoticePlayback.Companion.app
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the question sheet still gets in his way, and where a refusal stands somewhere else than at the finger that asked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Parts of the time it takes to read one line, and places on the glass.
internal class QuestionGapsTest {
    @Test
    fun theToolHeOpenedInTheChatIsNotIntroducedAfterwards() =
        phone { _, view ->
            assertFalse(view.sheet())
            view.tapShell(STRIP)
            assertTrue(WRONG in view.shellText())
            view.tapShell(CLOSE)
            view.settleShell(FRAMES_TO_READ * 2)
            assertFalse(view.sheet(), "he has had the tool in his hand already")
        }

    /** The size of the letters is not among the changes the activity takes itself, so it is made anew. */
    @Test
    fun aSheetThatStoodThereStandsThereAgainAfterTheActivityWasMadeAnew() {
        val saved = Bundle()
        story().let { story ->
            story.session(story.asked()).use { time ->
                time.openChat()
                time.mount(story, save = saved) { view ->
                    view.settleShell(FRAMES_TO_READ * 2)
                    assertTrue(view.sheet())
                }
                time.advance(LONG_AGO)
                time.mount(story, restore = saved) { view ->
                    view.settleShell()
                    assertTrue(view.sheet(), "the line has been read long ago")
                }
            }
        }
    }

    /** A scene is read to its end before the phone comes back. Its words are gone from the screen when the question stands there. */
    @Test
    fun whatHeReadInASceneIsNotWaitedForOnceMore() {
        val scene = listOf(Op.Enter(OpContext.InScene), Op.Narrate(listOf(LINE)), Op.Ask(0))
        val story = NoticeProgram(scene, follow = true, vocab = Vocab(tools = mapOf(WORD to "search")))
        story.session(story.asked()).use { time ->
            time.director.intent(Intent.Unlock())
            while (time.director.state.value.director.revealed == 0) time.advance(FRAME_MS)
            val shown = time.nowMs
            while (time.director.state.value.director.mode != DirectorMode.IDLE) time.advance(FRAME_MS)
            assertTrue(time.nowMs - shown >= FRAMES_TO_READ * FRAME_MS, "he had ${time.nowMs - shown} ms")
            time.mount(story) { view ->
                assertFalse(LINE in view.shellText())
                assertTrue(view.sheet(), "he waits for a line that is gone")
            }
        }
    }

    @Test
    fun aThumbThatRestsAtTheEdgeDoesNotTakeTheRefusal() =
        opened { view ->
            val button = view.answer()
            val rest = Offset(EDGE, view.height - EDGE)
            view.touch(button.center, resting = rest)
            val hint = view.refusal().single()
            assertTrue(hint.top - button.center.y in 1f..NEAR, "$hint lies away from $button, at the thumb")
        }

    @Test
    fun theNextPressTakesTheRefusalAwayAlsoWhileAThumbRests() =
        opened { view ->
            view.touch(view.answer().center)
            assertEquals(1, view.refusal().size)
            view.touch(Offset(view.width / 2f, view.height / 2f), resting = Offset(EDGE, view.height - EDGE))
            assertTrue(view.refusal().isEmpty(), "the old refusal is still there")
        }

    @Test
    fun aRefusalOfAKeyDoesNotLieAtAnOldTouch() =
        opened { view ->
            view.touch(Offset(view.width / 2f, view.height - EDGE))
            view.settleShell(MORE_THAN_A_SECOND)
            view.tapShell(WRONG)
            val hint = view.refusal().single()
            assertTrue(hint.bottom <= view.answer().top, "$hint is not at the top, it lies where he touched before")
        }

    /** Who follows its notice finds the page of devices by itself. It waits like a sheet, and a screen reader takes the bar. */
    @Test
    fun aPageThatComesByItselfWaitsAndUnderAScreenReaderTheBarLeadsToIt() {
        byItsNotice { view ->
            assertFalse(WRONG in view.shellText())
            view.settleShell(FRAMES_TO_READ * 2)
            assertTrue(WRONG in view.shellText())
            view.tapShell(CLOSE)
            view.settleShell(FRAMES_TO_READ * 2)
            assertFalse(WRONG in view.shellText())
        }
        screenReader()
        byItsNotice { view ->
            view.settleShell(FRAMES_TO_READ * 2)
            assertFalse(WRONG in view.shellText())
            view.bar()
            view.tapShell("Where your account is open")
            assertTrue(WRONG in view.shellText())
        }
    }

    private fun opened(check: (ComposeView) -> Unit) =
        phone { _, view ->
            view.bar()
            view.tapShell(WORD)
            check(view)
        }

    private fun story(tool: String = "search") =
        NoticeProgram(
            listOf(Op.Enter(chat), Op.Say(sender, Body.Text(LINE)), Op.Ask(0)),
            follow = true,
            vocab = Vocab(tools = if (tool == "search") mapOf(WORD to tool) else emptyMap()),
        )

    private fun NoticeProgram.asked(tool: String = "search") =
        EpisodePack(
            episode.header,
            episode.ops,
            listOf(
                InteractionDef(
                    Presentation.TOOL,
                    tool,
                    Resolution.COMMIT,
                    "$WORD · $QUESTION",
                    null,
                    listOf(OptionDef("Continue")),
                ),
            ),
        )

    private fun phone(
        tool: String = "search",
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) {
        val story = story(tool)
        story.session(story.asked(tool)).use { time ->
            time.openChat()
            time.mount(story) { check(time, it) }
        }
    }

    private fun byItsNotice(check: (ComposeView) -> Unit) {
        val story = story("devices")
        story.session(story.asked("devices")).use { time ->
            time.advanceUntilIdle()
            time.mount(story) { view ->
                val notice = view.awaitNoticeFrom(NOTICED)
                assertTrue(notice.config[SemanticsActions.OnClick].action?.invoke() == true)
                time.untilAsked()
                view.settleShell()
                check(view)
            }
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.openChat() {
        advanceUntilIdle()
        director.intent(Intent.View(ViewState(route = "app/${app.value}", openThread = chat.id)))
        val notice =
            director.state.value.director.notices
                .single()
        director.intent(Intent.Unlock(notice))
        untilAsked()
    }

    private fun VirtualDirector<TitleSession, SessionState>.mount(
        story: NoticeProgram,
        restore: Bundle? = null,
        save: Bundle? = null,
        check: (ComposeView) -> Unit,
    ) {
        val tools = listOf("card", "search", "devices").map { Tool(it, director) }
        val plugins = Plugins(listOf(Chat(director)), tools)
        val installed = PhoneInstallation(director, story.title, plugins, clock) { Services }
        withShell(
            { StudioTheme(reduceMotion = true) { StoryPhone(installed, { null }, {}, {}) } },
            restore,
            save,
            check,
        )
    }

    private fun screenReader() {
        val manager =
            checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
        val reader = AccessibilityServiceInfo().apply { feedbackType = AccessibilityServiceInfo.FEEDBACK_SPOKEN }
        shadowOf(manager).run {
            setEnabledAccessibilityServiceList(listOf(reader))
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
    }

    private fun ComposeView.sheet(): Boolean = QUESTION in shellText()

    private fun ComposeView.answer(): Rect = shellNodes().single { it.says(WRONG) }.boundsInRoot

    private fun ComposeView.refusal(): List<Rect> =
        shellNodes().filter { it.says(Lexicons.defaults.text(LexKeys.TOOL_MISS_DEFAULT)) }.map { it.boundsInRoot }

    private fun ComposeView.bar() {
        val bar = shellNodes().single { it.noticeDescription()?.endsWith(QUESTION) == true }
        assertTrue(bar.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleShell()
    }

    /** One tap, while another finger may lie on the glass the whole time. */
    private fun ComposeView.touch(
        at: Offset,
        resting: Offset? = null,
    ) {
        val since = SystemClock.uptimeMillis()
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        if (resting == null) {
            send(since, MotionEvent.ACTION_DOWN, listOf(at))
            send(since, MotionEvent.ACTION_UP, listOf(at))
        } else {
            send(since, MotionEvent.ACTION_DOWN, listOf(resting))
            send(since, MotionEvent.ACTION_POINTER_DOWN or second, listOf(resting, at))
            send(since, MotionEvent.ACTION_POINTER_UP or second, listOf(resting, at))
        }
    }

    private fun ComposeView.send(
        since: Long,
        action: Int,
        fingers: List<Offset>,
    ) {
        val names =
            Array(fingers.size) { finger ->
                MotionEvent.PointerProperties().apply {
                    id = finger
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
        val places =
            Array(fingers.size) { finger ->
                MotionEvent.PointerCoords().apply {
                    x = fingers[finger].x
                    y = fingers[finger].y
                    pressure = 1f
                    size = 1f
                }
            }
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(since, now, action, fingers.size, names, places, 0, 0, 1f, 1f, 0, 0, 0, 0)
        dispatchTouchEvent(event)
        event.recycle()
        settleShell()
    }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    /** A conversation with the strip under it that opens the tool, as the real one has it. */
    private class Chat(
        private val owner: TitleSession,
    ) : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            val open = {
                val prompt = checkNotNull(owner.state.value.interaction)
                host.nav.showSurface(SurfaceRequest(checkNotNull(prompt.tool), prompt))
            }
            BasicText(STRIP, Modifier.clickable(onClick = open))
        }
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
            Column {
                PrimaryButton(WRONG, { miss(owner.state.value) })
                PrimaryButton(CLOSE, host::dismiss)
            }
        }
    }

    private companion object {
        const val MORE_THAN_A_SECOND = 70
        const val NOTICED = "Jo Carter"
        const val WORD = "LOOK"
        const val QUESTION = "Which bill is false?"
        const val STRIP = "Answer here"
        const val WRONG = "This one"
        const val CLOSE = "Put it away"
        const val LINE = "The bill says ten past nine, but the gate was shut at nine. Look at it, please."

        // 79 letters at 24 in a second, in frames of 16 ms
        const val FRAMES_TO_READ = 206
        const val FRAME_MS = 16L
        const val LONG_AGO = 60_000L
        const val NEAR = 60f
        const val EDGE = 20f
    }
}
