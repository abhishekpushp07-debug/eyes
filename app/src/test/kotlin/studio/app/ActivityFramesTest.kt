package studio.app

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class)
internal class ActivityFramesTest {
    private class EffectFault : IllegalArgumentException()

    @Test
    fun nextStepReportsTheOriginalFault() {
        val fault = EffectFault()
        var entered = false
        var returned = false
        val thrown =
            assertFailsWith<EffectFault> {
                mounted { view, frames ->
                    failEffect(view, frames, fault)
                    entered = true
                    frames.step()
                    returned = true
                }
            }
        assertTrue(entered && !returned)
        assertSame(fault, thrown)
    }

    @Test
    fun aFaultCaughtInsideTheTestStillFailsTheRule() {
        val fault = EffectFault()
        var caught: EffectFault? = null
        val thrown =
            assertFailsWith<EffectFault> {
                mounted { view, frames ->
                    failEffect(view, frames, fault)
                    caught = assertFailsWith<EffectFault> { frames.step() }
                }
            }
        assertSame(fault, caught)
        assertSame(fault, thrown)
    }

    @Test
    fun finalFaultWithoutAnotherStepStillFailsTheRule() {
        val fault = EffectFault()
        var returned = false
        val thrown =
            assertFailsWith<EffectFault> {
                mounted { view, frames ->
                    failEffect(view, frames, fault)
                    returned = true
                }
            }
        assertTrue(returned)
        assertSame(fault, thrown)
    }

    @Test
    fun originalAssertionRemainsPrimary() {
        val primary = AssertionError()
        val fault = EffectFault()
        val thrown =
            assertFailsWith<AssertionError> {
                mounted { view, frames ->
                    failEffect(view, frames, fault)
                    throw primary
                }
            }
        assertSame(primary, thrown)
        assertSame(fault, primary.suppressed.single { it === fault })
    }

    @Test
    fun ordinaryDisposalCancelsTheEffectCleanly() {
        mounted { view, frames ->
            var started = false
            var disposed = false
            view.setContent {
                LaunchedEffect(Unit) {
                    started = true
                    try {
                        awaitCancellation()
                    } finally {
                        disposed = true
                    }
                }
            }
            repeat(SETTLE) { frames.step() }
            assertTrue(started)
            view.disposeComposition()
            repeat(SETTLE) { frames.step() }
            assertTrue(disposed)
        }
    }

    private fun failEffect(
        view: ComposeView,
        frames: ActivityFrames,
        fault: EffectFault,
    ) {
        val trigger = CompletableDeferred<Unit>()
        var started = false
        var reached = false
        view.setContent {
            LaunchedEffect(Unit) {
                started = true
                trigger.await()
                reached = true
                throw fault
            }
        }
        repeat(SETTLE) { frames.step() }
        assertTrue(started)
        trigger.complete(Unit)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(reached)
    }

    private fun mounted(body: (ComposeView, ActivityFrames) -> Unit) {
        val frames = ActivityFrames()
        val statement =
            object : Statement() {
                override fun evaluate() {
                    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { activity ->
                        val view = ComposeView(activity.get())
                        activity.get().setContentView(view)
                        body(view, frames)
                    }
                }
            }
        frames.apply(statement, Description.EMPTY).evaluate()
    }

    private companion object {
        const val SETTLE = 4
    }
}
