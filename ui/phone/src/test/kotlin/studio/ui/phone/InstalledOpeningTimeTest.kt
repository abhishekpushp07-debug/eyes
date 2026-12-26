package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class InstalledOpeningTimeTest {
    private val day = NoticeProgram(emptyList(), follow = true).episode.header.date

    @Test
    fun authoredTimeAppearsBeforeTheFirstReveal() = checkOpening("07:31")

    @Test
    fun authoredMidnightRemainsVisible() = checkOpening("00:00")

    @Test
    fun anUntimedOpeningShowsTheDayWithoutInventingAMinute() = checkOpening(null)

    @Test
    fun aFutureRevealCannotSupplyAMissingOpeningMinute() =
        checkOpening(null, StoryInstant(day, checkNotNull(StoryClock.parse("09:45").getOrNull())))

    @Test
    fun restoredMidnightBeatsBothTheAuthoredOpeningAndTheQueuedMinute() {
        val opening = StoryInstant(day, checkNotNull(StoryClock.parse("23:58").getOrNull()))
        val midnight = opening + UNTIL_MIDNIGHT
        val later = midnight + AFTER_MIDNIGHT
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(sender, Body.Text("First"), opening),
                Op.Say(sender, Body.Text("Second"), midnight),
                Op.Lock("Pause", false),
                Op.Say(sender, Body.Text("Later"), later),
            )
        val program = NoticeProgram(ops, follow = true, opening = opening)
        OpeningSlot(program.title, program.episode).use { slot ->
            val first = slot.open()
            slot.timer.advanceUntilIdle()
            val notice =
                first.state.value.director.notices
                    .single()
            first.intent(Intent.Unlock(notice))
            slot.timer.advanceUntilIdle()
            val saved = first.state.value
            assertEquals(midnight, saved.storyClock)
            slot.flush(first)
            slot.release(first)
            val restored = slot.open()
            val frame = restored.state.value
            assertEquals(saved.view.revealed, frame.restoredThrough)
            assertEquals("Pause", frame.director.lockText)
            assertEquals(midnight, frame.storyClock)
            assertEquals(later, frame.view.nextTimed)
            val plugins = Plugins(emptyList(), listOf(Card))
            val phone = PhoneInstallation(restored, program.title, plugins, slot.timer.clock) { Services }
            assertEquals(opening, phone.start)
            checkRestoredDisplay(slot, phone, midnight)
            slot.release(restored)
        }
    }

    private fun checkRestoredDisplay(
        slot: OpeningSlot,
        phone: PhoneInstallation,
        midnight: StoryInstant,
    ) {
        val expected = "00:00"
        val date = midnight.date.format()
        withShellActivity({
            StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) }
        }) { app, view ->
            view.unlock(expected, date = date)
            // Let the next delivery wait for chat focus before checking the unlocked status.
            slot.timer.advanceUntilIdle()
            val frame = phone.owner.state.value
            assertTrue(!frame.director.locked)
            assertEquals(midnight, frame.storyClock)
            view.checkDisplay(expected, shade = false, date = date)
            val open =
                view.shellNodes().firstNotNullOf { node ->
                    node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
                }
            assertTrue(open.action())
            view.checkDisplay(expected, shade = true, date = date)
            app.get().onBackPressedDispatcher.onBackPressed()
            view.checkDisplay(expected, shade = false, date = date)
        }
    }

    private fun checkOpening(
        expected: String?,
        future: StoryInstant? = null,
    ) {
        val minute = expected?.let { StoryInstant(day, checkNotNull(StoryClock.parse(it).getOrNull())) }
        // The VM stops at Send. The timed reply cannot be found by peeking at the queued incoming row.
        val incoming = Op.Say(sender, Body.Text("Incoming"), future)
        val reply = Op.Say(player, Body.Text("Reply"), minute)
        val program = NoticeProgram(listOf(Op.Enter(chat), incoming, reply), follow = true)
        program.session(program.episode.withFirstAuthoredTime(minute?.clock)).use { time ->
            time.advance(NOW)
            val owner = time.director
            owner.state.value.checkUnrevealed(future)
            val plugins = Plugins(emptyList(), listOf(Card))
            val phone = PhoneInstallation(owner, program.title, plugins, time.clock) { Services }
            withShellActivity({
                StudioTheme(reduceMotion = true) { StoryPhone(phone, { null }, {}, {}) }
            }) { app, view ->
                view.unlock(expected)
                time.advance(NOW)
                assertTrue(!owner.state.value.director.locked)
                view.checkDisplay(expected, shade = false)
                val open =
                    view.shellNodes().firstNotNullOf { node ->
                        node.config.getOrNull(SemanticsActions.CustomActions)?.find { it.label == "Notifications" }
                    }
                assertTrue(open.action())
                view.checkDisplay(expected, shade = true)
                assertTrue("No notifications" in view.shellText())
                app.get().onBackPressedDispatcher.onBackPressed()
                view.checkDisplay(expected, shade = false)
                time.advance(NOW)
                owner.state.value.checkUnrevealed(future, locked = false)
            }
        }
    }

    private fun SessionState.checkUnrevealed(
        future: StoryInstant?,
        locked: Boolean = true,
    ) {
        assertEquals(locked, director.locked)
        assertEquals(NONE, view.revealed)
        assertNull(storyClock)
        assertEquals(future, view.nextTimed)
    }

    private fun ComposeView.unlock(
        expected: String?,
        date: String = day.format(),
    ) {
        settleShell(SETTLE)
        val rows = shellNodes().filterNot { it.boundsInRoot.isEmpty }
        val labels = rows.flatMap { it.words() }
        assertTrue(date in labels)
        assertEquals(listOfNotNull(expected), labels.filter(CLOCK::matches))
        val heading = rows.single { (expected ?: "Unlock") in it.words() }
        assertTrue(heading.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.checkDisplay(
        expected: String?,
        shade: Boolean,
        date: String = day.format(),
    ) {
        settleShell(SETTLE)
        val rows = shellNodes().filterNot { it.boundsInRoot.isEmpty }
        assertEquals(shade, rows.any { date in it.words() })
        val battery = rows.single { "100%" in it.words() }.boundsInRoot
        val status = rows.filter { it.boundsInRoot.center.y in battery.top..battery.bottom }
        assertEquals(listOfNotNull(expected), status.flatMap { it.words() }.filter(CLOCK::matches))
    }

    private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private object Services : PlaybackServices {
        override fun close() = Unit
    }

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val NOW = 0L
        const val UNTIL_MIDNIGHT = 2L
        const val AFTER_MIDNIGHT = 5L
        const val NONE = 0
        const val SETTLE = 50
        val CLOCK = Regex("[0-9]{2}:[0-9]{2}")
    }
}
