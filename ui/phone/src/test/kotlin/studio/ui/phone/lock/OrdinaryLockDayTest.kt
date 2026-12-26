package studio.ui.phone.lock

import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticeProgram
import studio.ui.phone.arrivalTheme
import studio.ui.phone.arrivalTitle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.settleShell
import studio.ui.phone.shellText
import studio.ui.phone.withShell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OrdinaryLockDayTest {
    @Test
    fun aPauseShowsTheHeaderDateUntilMidnightIsRevealed() {
        val day = NoticeProgram(emptyList(), follow = false).episode.header.date
        val midnight = StoryInstant(day, StoryClock(0)) + 1_440L
        val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Later"), midnight))
        val program = NoticeProgram(ops, follow = false)
        val episode = program.episode
        val raw = Vm.run(episode, World.start(program.title, episode)).world
        val center = NotificationCenter<NoticeTarget>()

        fun pause(view: RevealedWorld) =
            assertNotNull(DirectorState(revealed = view.revealed, lockText = "Pause").midLock(view, center))

        val screen = mutableStateOf(pause(RevealedWorld(raw, 0)))
        withShell({
            StudioTheme(arrivalTitle.manifest.phone, dark = true) {
                lockSurface(screen.value, arrivalTheme().lock, onUnlock = {})
            }
        }) { view ->
            assertEquals(listOf("Unlock", "Pause"), view.shellText())
            val dated = RevealedWorld(raw, 0, episode)
            assertEquals(midnight, dated.nextTimed)
            screen.value = pause(dated)
            view.settleShell()
            assertEquals(listOf("Unlock", day.format(), "Pause"), view.shellText())
            screen.value = pause(RevealedWorld(raw, raw.seq, episode))
            view.settleShell()
            assertEquals(listOf("00:00", midnight.date.format(), "Pause"), view.shellText())
        }
    }
}
