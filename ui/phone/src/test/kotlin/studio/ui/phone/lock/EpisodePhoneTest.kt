package studio.ui.phone.lock

import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticeProgram
import studio.ui.phone.noticeDescription
import studio.ui.phone.notify.NotificationHaptics
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.settleShell
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.tapShell
import studio.ui.phone.withShell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EpisodePhoneTest {
    @Test
    fun theInstalledEndingSoundsOnceOnArrivalAndRespectsSilentMode() {
        val audio = checkNotNull(RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java))
        val before = audio.ringerMode
        try {
            audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
            checkEnding(true)
            audio.ringerMode = AudioManager.RINGER_MODE_SILENT
            checkEnding(false)
        } finally {
            audio.ringerMode = before
        }
    }

    private fun checkEnding(audible: Boolean) {
        val first = Op.Say(sender, Body.Text("Earlier"), StoryInstant(MORNING))
        val source = NoticeProgram(listOf(Op.Enter(chat), first, Op.Lock("Jo Carter: Last", true)), true)
        source.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val notice =
                owner.state.value.director.notices
                    .single()
            owner.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, owner.state.value.status)
            val plugins = Plugins(emptyList(), listOf(Fallback))
            val installed = PhoneInstallation(owner, source.title, plugins, time.clock) { Handle }
            val expected = if (audible) listOf(Sounds.notify) else emptyList()
            val sounds = mutableListOf<String>()
            val haptics = mutableListOf<HapticSpec>()
            var returned = false
            withShell({
                CompositionLocalProvider(LocalHapticPlayer provides { haptics.add(it) }) {
                    EpisodePhone(installed, { null }, sounds::add, { returned = true }, ShellCueOverrides())
                }
            }) { view ->
                assertTrue(Sounds.notify !in sounds)
                view.settleShell(ARRIVED)
                assertTrue("06:00" in view.shellText())
                assertTrue(view.shellNodes().any { it.noticeDescription() == "Jo Carter, Last" })
                assertFalse("1 · Continue" in view.shellText())
                assertEquals(expected, sounds.filter { it == Sounds.notify })
                assertEquals(if (audible) listOf(NotificationHaptics.longSoft) else emptyList(), haptics)
                view.settleShell(AFTER_HOLD)
                view.tapShell("1 · Continue")
                assertTrue(returned)
                assertEquals(expected, sounds.filter { it == Sounds.notify })
            }
        }
    }

    @Test
    fun thePageFallsAsleepWithTheWordsThatStoodOnIt() {
        val first = Op.Say(sender, Body.Text("Earlier"), StoryInstant(MORNING))
        val source = NoticeProgram(listOf(Op.Enter(chat), first, Op.Lock("Jo Carter: Last", true)), true)
        source.session().use { time ->
            val owner = time.director
            time.advanceUntilIdle()
            val plugins = Plugins(listOf(Words()), listOf(Fallback))
            val installed = PhoneInstallation(owner, source.title, plugins, time.clock) { Handle }
            withShell({ EpisodePhone(installed, { null }, {}, {}, ShellCueOverrides()) }) { view ->
                view.settleShell(OPENED)
                val notice = view.shellNodes().single { it.noticeDescription()?.contains("Jo") == true }
                assertTrue(notice.config[SemanticsActions.OnClick].action?.invoke() == true)
                repeat(STEPS) {
                    time.advance(NOW)
                    view.settleShell(OPENED)
                }
                assertTrue(reading)
                time.advanceUntilIdle()
                assertEquals(SessionStatus.EPISODE_ENDED, owner.state.value.status)
                view.settleShell(ASLEEP)
                assertTrue(reading)
                view.settleShell(ARRIVED)
                assertFalse(reading)
            }
        }
    }

    private var reading = false

    private inner class Words : AppPlugin {
        override val kind = "chat"
        override val defaultIcon get() = Icons.Phone
        override val labelKey = "inbox"

        override fun badge(state: SessionState): Int = 0

        @Composable
        override fun Screen(
            route: AppRoute,
            host: AppPluginHost,
        ) {
            DisposableEffect(Unit) {
                reading = true
                onDispose { reading = false }
            }
        }
    }

    private object Handle : PlaybackServices {
        override fun close() = Unit
    }

    private object Fallback : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val MORNING = 360L
        const val ARRIVED = 120
        const val NOW = 0L
        const val OPENED = 48
        const val STEPS = 2
        const val ASLEEP = 6
        const val AFTER_HOLD = 190
    }
}
