package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.world.Ctx
import studio.kernel.AppId
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.phoneFocusReporter
import studio.ui.phone.shell.reportPhoneFocus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PhoneFocusTest {
    private val app = AppId("inbox")
    private val thread = ThreadId("friend")
    private val page = OpContext.InThread(thread)
    private val seen = mutableListOf<Ctx?>()
    private val reporter = phoneFocusReporter<ThreadId?>({ _, id -> id }, seen::add)
    private val home = PhoneUiState<ThreadId?>(locked = false)
    private val list = PhoneReducer.reduce(home, PhoneAction.OpenApp(app, null))
    private val chat = PhoneReducer.reduce(list, PhoneAction.Push(thread))

    /** The engine has moved him to the line and back. Only the page knows where he is now. */
    @Test
    fun aPageThatACallLayOverIsToldAgain() {
        val call = mutableStateOf(false)
        withShell({ reportPhoneFocus(reporter, { chat }) { call.value } }) { view ->
            assertEquals(listOf<Ctx?>(page), seen)
            call.value = true
            view.settleShell()
            assertEquals(listOf<Ctx?>(page), seen)
            call.value = false
            view.settleShell()
            assertEquals(listOf<Ctx?>(page, page), seen)
        }
    }

    @Test
    fun oneOwnerAcrossAnimationModalPauseAndDisposal() {
        val owner =
            object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry(this)
            }
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
        val state = mutableStateOf(chat)
        val progress = mutableFloatStateOf(BEFORE)
        withShell({
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                reportPhoneFocus(reporter, { state.value }, { progress.floatValue })
            }
        }) { view ->
            assertEquals(listOf<Ctx?>(null), seen)
            progress.floatValue = HALF
            view.settleShell()
            progress.floatValue = FULL
            view.settleShell()
            state.value = chat.copy(overlay = Overlay("proof", required = true, coversContext = true))
            view.settleShell()
            state.value = list
            view.settleShell()
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            view.settleShell()
            assertNull(seen.last())
            state.value = chat.copy(scene = PlaceId("station"))
            view.settleShell()
            assertNull(seen.last())
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            view.settleShell()
            assertEquals(OpContext.InScene, seen.last())
        }
        assertEquals(listOf(null, page, null, OpContext.InApp(app), null, OpContext.InScene, null), seen)
    }

    private companion object {
        const val BEFORE = 0.49f
        const val HALF = 0.5f
        const val FULL = 1f
    }
}
