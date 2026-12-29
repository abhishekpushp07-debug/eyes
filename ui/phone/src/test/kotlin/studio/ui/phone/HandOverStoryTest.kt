package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The whole phone goes through a change: a silent row, then a pause that locks. Minutes and frame counts are samples. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HandOverStoryTest {
    private val late = StoryInstant(LATE)
    private val early = StoryInstant(LATE - HOUR)
    private val turn = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "second", "holder" to sender.value))
    private val ops =
        listOf(
            Op.Enter(chat),
            Op.Say(sender, Body.Text("Ten"), late),
            Op.Say(sender, Body.Text("I will be there"), late),
            Op.Sys(turn, early),
            Op.Lock("", endsEpisode = false, early),
            Op.Enter(chat),
            Op.Say(sender, Body.Text("Nine"), early),
        )
    private val program = NoticeProgram(ops, follow = true, opening = late)
    private val cues = mutableListOf<String>()

    @Test
    fun theOtherPhoneComesUpLockedAtItsOwnHourWithOneClick() {
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("first"), sender))
        val devices = PhonesTable(listOf("first", "second").map { Device(PhoneId(it), sender, emptyList()) })
        val title = program.title.copy(tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(devices)))
        program.session(program.episode.withTables(mapOf(PhoneTurns.TABLE.name to turns))).use { time ->
            time.advanceUntilIdle()
            time.director.intent(
                Intent.Unlock(
                    time.director.state.value.director.notices
                        .single(),
                ),
            )
            time.advance(1)
            assertFalse(time.director.state.value.director.locked)
            withShell({ mounted(time, title) }) { view ->
                time.director.intent(Intent.Focus(chat))
                time.advanceUntilIdle()
                view.settleShell(FIRST_FRAMES)
                assertEquals(emptyList(), view.locks())
                repeat(WHOLE_FRAMES) { view.settleShell(1) }
                assertEquals(listOf("09:00"), view.locks())
                assertEquals(1, cues.count { it == "ui.lock" })
                assertTrue(time.director.state.value.director.locked)
                view.unlock()
                time.advance(1)
                assertFalse(time.director.state.value.director.locked)
            }
        }
    }

    @Composable
    private fun mounted(
        time: VirtualDirector<TitleSession, *>,
        title: TitlePack,
    ) {
        val phone =
            remember {
                PhoneInstallation(
                    time.director,
                    title,
                    Plugins(emptyList(), listOf(Card)),
                    time.clock,
                ) { Handle }
            }
        StudioTheme { StoryPhone(phone, { null }, { cues += it }, {}) }
    }

    private fun ComposeView.clocks() =
        shellNodes().filter { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Unlock" }

    private fun ComposeView.locks() = clocks().map { it.config[SemanticsProperties.Text].single().text }

    private fun ComposeView.unlock() {
        assertTrue(
            clocks()
                .single()
                .config[SemanticsActions.OnClick]
                .action
                ?.invoke() == true,
        )
    }

    private object Handle : PlaybackServices {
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
        const val HOUR = 60L
        const val LATE = 20_000L * 1_440L + 10 * HOUR
        const val FIRST_FRAMES = 10
        const val WHOLE_FRAMES = 160
    }
}
