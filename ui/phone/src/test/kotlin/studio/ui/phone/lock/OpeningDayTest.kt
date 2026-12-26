package studio.ui.phone.lock

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.NoticePlayback
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticeProgram
import studio.ui.phone.arrivalTheme
import studio.ui.phone.arrivalTitle
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.resizeShell
import studio.ui.phone.settleShell
import studio.ui.phone.shellNodes
import studio.ui.phone.shellText
import studio.ui.phone.tapShell
import studio.ui.phone.withShell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OpeningDayTest {
    private val episode = NoticeProgram(emptyList(), follow = true).episode
    private val day = episode.header.date

    @Test
    fun anUnrevealedRowCannotSupplyTheAuthoredOpeningMinute() {
        val later = StoryInstant(day, StoryClock(999))
        val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Later"), later))
        NoticePlayback(ops, follow = true, locked = true).use { phone ->
            val view = phone.view
            assertTrue(view.items(chat).isEmpty())
            assertEquals(later, view.nextTimed)
            val unknown = assertNotNull(phone.state.opening(view, phone.select(), null, null))
            assertNull(unknown.screen.clock)
            assertNull(unknown.screen.date)
            val old = assertNotNull(phone.state.opening(view, phone.select(), day, null))
            assertEquals(day.format(), old.screen.date)
            assertNull(old.screen.clock)
            val timed = episode.withFirstAuthoredTime(assertNotNull(StoryClock.parse("14:37").getOrNull()))
            val opening = assertNotNull(phone.state.opening(view, phone.select(), day, timed.firstAuthoredTime))
            assertEquals("14:37", opening.screen.clock)
            assertEquals(day.format(), opening.screen.date)
        }
    }

    @Test
    fun anInheritedMidnightCannotOverrideTheOpeningMinute() {
        val start = StoryInstant(day, StoryClock(0))
        val written = start + 877L
        val ops = listOf(Op.Enter(chat), Op.Say(sender, Body.Text("Prologue"), start))
        NoticePlayback(ops, follow = true).use { phone ->
            phone.director.focus(chat)
            phone.advance()
            val view = phone.view
            assertEquals(start, view.storyClock)
            val locked = phone.state.copy(locked = true)
            val old = assertNotNull(locked.opening(view, phone.select(), day, null))
            assertNull(old.screen.clock)
            val timed = assertNotNull(locked.opening(view, phone.select(), day, written))
            assertEquals("14:37", timed.screen.clock)
        }
    }

    @Test
    fun dateOnlyKeepsOneUsableUnlockAcrossSizesAndThemes() {
        val open = mutableStateOf(ColdOpen<NoticeTarget>(null))
        val dark = mutableStateOf(true)
        val actions = mutableListOf<Unlock<NoticeTarget>>()
        withShell({
            StudioTheme(arrivalTitle.manifest.phone, dark = dark.value) {
                lockSurface(open.value.screen, arrivalTheme().lock, onUnlock = actions::add)
            }
        }) { view ->
            assertEquals(listOf("Unlock"), view.shellText())
            open.value = ColdOpen(null, openingDay = day)
            for (night in listOf(true, false)) {
                dark.value = night
                for ((w, h) in listOf(360 to 640, 412 to 915)) {
                    view.resizeShell(w, h)
                    view.settleShell()
                    assertEquals(listOf("Unlock", day.format()), view.shellText())
                    assertEquals(1, view.shellNodes().count { it.config.getOrNull(SemanticsActions.OnClick) != null })
                    view.tapShell("Unlock")
                    assertTrue(actions.single() == Unlock.Home)
                    actions.clear()
                }
            }
            val nextDay = StoryInstant(day, StoryClock(0)) + 1_440L
            open.value = open.value.copy(firstMinute = nextDay)
            view.settleShell()
            assertEquals(listOf("00:00", nextDay.date.format()), view.shellText())
        }
    }
}
