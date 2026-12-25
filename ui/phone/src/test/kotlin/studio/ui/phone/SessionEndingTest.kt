package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.PacingProfile
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.layout.toEdges
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.lock.EndingPresentation
import studio.ui.phone.lock.EndingStage
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.SleepWake
import studio.ui.phone.lock.sessionEnding
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.storyFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val ENDING_FRAMES = 160

@Suppress("MagicNumber") // The test frame clock advances exactly 16 ms on each frame.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SessionEndingTest {
    private val script = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Before")))

    // The opening message is present on tap. Keep one more line pending for the pre-hold controls.
    private val reading = script + Op.Say(sender, Body.Text("Last"))
    private val firstNoticeMs = PacingProfile().run { bubbleGapMs + minTypingMs }
    private val label = "1 · Sample · Continue"

    private fun presentation(reduced: Boolean): EndingPresentation {
        val sample = lockStyle(false)
        val card = NoticeStyle<Unit>(sample.card.palette, {}, { it.preview })
        val style = LockStyle(card, sample.heading, sample.insertionMs, sample.wallpaper)
        return EndingPresentation(style, "Phone", label, SleepWake(reduced))
    }

    @Test
    fun pausesDoNotShortenTheVisibleHoldAndOnlyOneReturnIsAccepted() = exercise(reduced = false)

    @Test
    fun reducedMotionStillRequiresTheCompleteHold() = exercise(reduced = true)

    @Test
    fun mountingAnEndedEpisodeWhilePausedDefersEachCueUntilResumeAndNeverRepeatsIt() {
        NoticePlayback(script, ending = true).use { fixture ->
            fixture.session().use { time ->
                time.advance(firstNoticeMs)
                val owner = time.director
                val first = owner.state.value.director.notices
                owner.intent(Intent.Unlock(first.single()))
                time.advanceUntilIdle()
                assertEquals(SessionStatus.EPISODE_ENDED, owner.state.value.status)
                val cues = mutableListOf<EndingStage>()
                val show = mutableStateOf(false)
                val display = presentation(false)
                withShell({
                    if (show.value) sessionEnding(PhoneSession(owner), display, cues::add, {}) { BasicText("Reading") }
                }) { view ->
                    val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                    show.value = true
                    view.settleShell(30)
                    assertTrue(cues.isEmpty())
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
                    view.settleShell()
                    assertEquals(listOf(EndingStage.SLEEP), cues)
                    view.pauseAndResume(lifecycle)
                    assertEquals(listOf(EndingStage.SLEEP), cues)
                    waitForHeld(view)
                    assertEquals(listOf(EndingStage.SLEEP, EndingStage.HELD), cues)
                    view.pauseAndResume(lifecycle)
                    assertEquals(listOf(EndingStage.SLEEP, EndingStage.HELD), cues)
                }
            }
        }
    }

    private fun ComposeView.pauseAndResume(lifecycle: LifecycleRegistry) {
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        settleShell()
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        settleShell()
    }

    @Test
    fun finalHoldSwallowsPointerAndBackWithoutInvokingTheRetainedScreen() {
        NoticePlayback(reading, ending = true).use { fixture ->
            fixture.session().use { time ->
                time.advance(firstNoticeMs)
                val session = time.director
                val calls = mutableListOf<String>()
                val display = presentation(false)
                withShell({
                    sessionEnding(PhoneSession(session), display, {}, { calls.add("continue") }) {
                        BasicText("Reading", Modifier.fillMaxSize().clickable { calls.add("tap") })
                        BackHandler { calls.add("back") }
                    }
                }) { view ->
                    session.intent(
                        Intent.Unlock(
                            session.state.value.director.notices
                                .single(),
                        ),
                    )
                    time.advance(0L)
                    view.settleShell()
                    view.tryNavigation()
                    assertEquals(listOf("tap", "back"), calls)
                    val limit = time.nowMs + 10_000L
                    while (!session.holdingFinalLine() && time.nowMs < limit) {
                        time.advance(10L)
                    }
                    assertTrue(session.state.value.view.ended && session.state.value.director.ending == null)
                    view.settleShell()
                    view.tryNavigation()
                    time.advanceUntilIdle()
                    view.settleShell()
                    view.tryNavigation()
                    waitForHeld(view)
                    view.tryNavigation()
                    assertEquals(listOf("tap", "back"), calls)
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun thePageTheBlackSecondAndTheLastLockReachTheEdgesOfTheGlass() {
        NoticePlayback(script, ending = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                time.advance(firstNoticeMs)
                session.intent(
                    Intent.Unlock(
                        session.state.value.director.notices
                            .single(),
                    ),
                )
                time.advanceUntilIdle()
                val page: @Composable () -> Unit = {
                    Box(Modifier.toEdges().fillMaxSize().background(Studio.colors.surface0))
                }
                withShell({
                    StudioTheme {
                        storyFrame({}) { sessionEnding(PhoneSession(session), presentation(false), {}, {}, page) }
                    }
                    phoneInsets(camera = false)
                }) { view ->
                    repeat(ENDING_FRAMES) {
                        view.settleShell(1)
                        view.checkGround()
                    }
                    assertTrue(view.shellNodes().any { it.noticeDescription() == "Phone, End" })
                }
            }
        }
    }

    private fun TitleSession.holdingFinalLine(): Boolean =
        state.value.run { view.ended && director.mode == DirectorMode.HOLDING }

    private fun ComposeView.tryNavigation() {
        val start = SystemClock.uptimeMillis()
        for ((index, action) in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).withIndex()) {
            val event = MotionEvent.obtain(start, start + index * 16L, action, 128f, 128f, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleShell()
    }

    private fun exercise(reduced: Boolean) {
        NoticePlayback(script, ending = true).use { fixture ->
            fixture.session().use { time ->
                val session = time.director
                time.advance(firstNoticeMs)
                val cues = mutableListOf<EndingStage>()
                val display = presentation(reduced)
                var returns = 0
                withShell({
                    sessionEnding(PhoneSession(session), display, cues::add, { returns++ }) { BasicText("Reading") }
                }) { view ->
                    assertTrue("Reading" in view.shellText())
                    session.intent(
                        Intent.Unlock(
                            session.state.value.director.notices
                                .single(),
                        ),
                    )
                    time.advanceUntilIdle()
                    assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
                    view.settleShell(43)
                    assertTrue(view.shellText().isEmpty())
                    waitForHeld(view)
                    assertEquals(listOf(EndingStage.SLEEP, EndingStage.HELD), cues)
                    pauseInHold(view)
                    assertEquals(0, returns)
                    finish(view, session)
                    assertEquals(1, returns)
                    assertEquals(2, cues.size)
                }
            }
        }
    }

    private fun waitForHeld(view: ComposeView) {
        var frames = 0
        while (view.shellNodes().none { it.noticeDescription() == "Phone, End" } && frames < 120) {
            view.settleShell(1)
            frames++
        }
        val row = view.shellNodes().single { it.noticeDescription() == "Phone, End" }
        assertEquals(LiveRegionMode.Polite, row.config[SemanticsProperties.LiveRegion])
        assertTrue(view.shellNodes().none { it.config.getOrNull(SemanticsActions.OnClick) != null })
    }

    private fun pauseInHold(view: ComposeView) {
        val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
        view.settleShell(75)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        view.settleShell(180)
        assertTrue(label !in view.shellText())
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        view.settleShell(75)
        assertTrue(view.shellNodes().none { it.config.getOrNull(SemanticsActions.OnClick) != null })
        view.settleShell(14)
    }

    private fun finish(
        view: ComposeView,
        session: TitleSession,
    ) {
        val end = session.state.value
        val button = view.shellNodes().single { it.config.getOrNull(SemanticsActions.OnClick) != null }
        assertTrue(label in view.shellText())
        assertEquals(Role.Button, button.config[SemanticsProperties.Role])
        assertEquals(LiveRegionMode.Polite, button.config[SemanticsProperties.LiveRegion])
        val click = checkNotNull(button.config[SemanticsActions.OnClick].action)
        assertTrue(click())
        assertTrue(click())
        view.settleShell()
        assertTrue(view.shellText().isEmpty())
        assertSame(end, session.state.value)
    }
}
