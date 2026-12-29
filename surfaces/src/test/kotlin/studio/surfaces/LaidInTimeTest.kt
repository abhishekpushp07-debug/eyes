package studio.surfaces

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DeadlineState
import studio.engine.director.DirectorState
import studio.engine.director.ReadyToSend
import studio.engine.director.SpanState
import studio.engine.director.TimePolicy
import studio.engine.vm.Input
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingPlugin
import studio.surfaces.hearing.runsOut
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A paper that he laid down in time counts, always: the quiet is only how it is shown. The room and his phone share one clock here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LaidInTimeTest {
    @Test
    fun aWindowThatEndsInTheQuietDoesNotLoseHisPaper() =
        HearingSession(talk, listOf(open, open), texts = "I am in the hall.").use { hearing ->
            hearing.untilHeWaits()
            val left =
                assertNotNull(
                    hearing.state.director.ready
                        ?.autoSendRemainingMs,
                )
            sit(hearing) {
                pick(GATE_BOOK)
                pick(VAN)
                pass(left - HURRY - passed)
                assertNotNull(hearing.state.interaction, "The window is still open")
                pick(LAY)
                pass(LONG_AFTER)
            }
            assertNull(hearing.state.director.ready, "His words have gone out")
            assertEquals(listOf("D-1"), hearing.view.exhibits.map { it.mark })
        }

    @Test
    fun goingBackInTheQuietDoesNotTakeHisPaperBack() =
        HearingSession(talk, listOf(open, open)).use { hearing ->
            sit(hearing) {
                pick(GATE_BOOK)
                pick(VAN)
                pick(LAY)
                pass(HURRY)
                assertEquals(emptyList(), hearing.view.exhibits, "The quiet is not over yet")
                back()
                pass(LONG_AFTER)
            }
            assertEquals(listOf("D-1"), hearing.view.exhibits.map { it.mark })
        }

    @Test
    fun onlyWhatEndsWithoutHimHurriesTheRoom() {
        val asked = DirectorState(locked = false)
        val deadline =
            DeadlineState(interaction = FIRST, totalMs = LONG_AFTER, remainingMs = LONG_AFTER, closesAt = null)
        val evening = SpanState(LONG_AFTER, LONG_AFTER, hearingDay("10:30"))
        assertFalse(asked.runsOut)
        assertFalse(asked.copy(ready = ReadyToSend(OpContext.InScene, "Yes.")).runsOut, "He sends it himself")
        for (clock in listOf(asked.copy(deadline = deadline), asked.copy(span = evening))) {
            assertTrue(clock.runsOut)
            assertTrue(clock.copy(timePolicy = TimePolicy.Extended).runsOut)
            assertFalse(clock.copy(timePolicy = TimePolicy.Untimed).runsOut, "Nothing runs for him")
        }
    }

    private class Table(
        private val hearing: HearingSession,
        private val screen: SpokenScreen,
    ) {
        var passed = START
            private set
        lateinit var back: () -> Unit

        /** Touches a thing as soon as it is on the screen. */
        fun pick(label: String) {
            repeat(PATIENCE) {
                val found: SemanticsNode? = screen.initialNodes().firstOrNull { it.clickable && it.label == label }
                if (found != null) return found.activate()
                pass(FRAME)
            }
            error("No '$label'")
        }

        fun pass(ms: Long) =
            repeat((ms / FRAME).toInt()) {
                screen.advance(FRAME)
                hearing.advance(FRAME)
                passed += FRAME
            }
    }

    /** Like the phone's own host: what was asked in a frame that is gone is not taken any more. */
    private class Phone(
        private val hearing: HearingSession,
    ) : SurfaceHost<Target> {
        private val bound = hearing.state

        override fun submit(target: Target) {
            val now = hearing.state
            if (now.view !== bound.view) return
            hearing.session.playFrom(now, Input.Submit(checkNotNull(now.interaction).index, target)) { _, _ -> }
        }

        override fun choose(optionIndex: Int) = error("No list was open")

        override fun dismiss() = error("Nobody left")
    }

    private fun sit(
        hearing: HearingSession,
        play: Table.() -> Unit,
    ) {
        val plugin = HearingPlugin(hearing.session, hearing.cast, emptyList(), NoSitting)
        val request = SurfaceRequest(plugin.kind, checkNotNull(hearing.state.interaction))
        val phone = Phone(hearing)
        var leave: (() -> Unit)? = null
        spokenScreen({ shell({ leave = it }) { plugin.Surface(request, phone) } }) {
            Table(hearing, this).apply { back = { checkNotNull(leave)() } }.play()
        }
    }

    /** Back closes the instrument, as on the phone, unless the instrument has a use for it. */
    @Composable
    private fun shell(
        leave: (() -> Unit) -> Unit,
        instrument: @Composable () -> Unit,
    ) {
        var open by remember { mutableStateOf(true) }
        val keys = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
        leave(keys::onBackPressed)
        hearingDesk {
            if (open) instrument()
            BackHandler(enabled = open) { open = false }
        }
    }

    private companion object {
        const val FIRST = 0
        const val START = 0L
        const val FRAME = 16L
        const val PATIENCE = 8
        const val HURRY = 160L
        const val LONG_AFTER = 4_000L
        const val VAN = "21:12, in, one van"
        const val LAY = "Lay it down"
        val open = paperQuestion(vanLine)
        val talk = listOf(spoken("Nell: \"$AT_HOME\"", "10:03"), spoken("Kit: \"Thank you.\"", "10:04"))
    }
}
