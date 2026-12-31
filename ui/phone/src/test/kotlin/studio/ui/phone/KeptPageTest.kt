package studio.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.phone.Examination
import studio.engine.session.SessionState
import studio.kernel.AppId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Op
import studio.script.model.story.Exam
import studio.ui.phone.examine.ExamGate
import studio.ui.phone.examine.LocalExamGate
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory
import studio.ui.phone.shell.keptPage
import kotlin.test.Test
import kotlin.test.assertEquals

/** What lay open in an app comes back to the phone and the visit it was opened on, and to nobody who has left it himself. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Story minutes are written where they are read.
internal class KeptPageTest {
    private val own = PhoneId("own")
    private val spare = PhoneId("spare")
    private val program = NoticeProgram(listOf(Op.Enter(NoticePlayback.chat)), follow = false)
    private lateinit var laid: MutableIntState
    private var process by mutableStateOf(Process())

    /** The activity, and what the app holds above every phone. */
    private class Process(
        val saved: SaveableStateRegistry = SaveableStateRegistry(null) { true },
        val memory: ToolMemory = ToolMemory(),
    ) {
        fun ends() = Process(SaveableStateRegistry(saved.performSave()) { true })
    }

    /** Which app is on the glass of which phone. A phone that he examines has a visit too. */
    private data class Place(
        val app: String,
        val phone: PhoneId?,
        val visit: Examination? = null,
    )

    private fun visit(minute: Int): Place {
        val since = StoryInstant(StoryDate(2031, 5, 9), StoryClock(minute))
        return Place("files", spare, Examination(Exam(spare, 5), since, 5, 0, persistentListOf(), false))
    }

    @Test
    fun aPageLiesOnlyOnThePhoneAndInTheVisitItWasOpenedOn() =
        atThePhone { look ->
            val first = visit(540)
            assertEquals(NOTHING, look(first, true))
            assertEquals(MARKS, look(first, true))
            for (other in listOf(visit(600), first.copy(visit = null), first.copy(phone = own, visit = null))) {
                assertEquals(NOTHING, look(other, true), "$other")
            }
            assertEquals(NOTHING, look(first.copy(app = "photos"), true))
            process = process.ends()
            assertEquals(MARKS, look(first, true), "The app was ended")
        }

    @Test
    fun whoeverLeavesAnAppHimselfFindsItClosed() =
        atThePhone { look ->
            val place = Place("files", null)
            assertEquals(NOTHING, look(place, false))
            assertEquals(NOTHING, look(place, true))
            assertEquals(MARKS, look(place, false))
            assertEquals(NOTHING, look(place, true))
        }

    /** The library begins a title anew while no phone is on the glass. */
    @Test
    fun nothingOfTheFirstGameLiesInTheSecond() =
        atThePhone { look ->
            val place = Place("files", own)
            for (ended in listOf(false, true)) {
                process = Process()
                assertEquals(NOTHING, look(place, true))
                process.memory.forget(program.title.manifest.id)
                if (ended) process = process.ends()
                assertEquals(NOTHING, look(place, true), "The app was ended: $ended")
            }
        }

    /** He opens it, finds what lies there, lays something down and is taken away, or goes himself. */
    private fun atThePhone(game: ((Place, Boolean) -> Int) -> Unit) =
        program.session(program.episode).use { time ->
            val frame = time.director.state.value
            var open by mutableStateOf<Place?>(null)
            var stands = true
            withShell({
                CompositionLocalProvider(
                    LocalSaveableStateRegistry provides process.saved,
                    LocalToolMemory provides process.memory,
                ) {
                    process.memory.SavedWithTheActivity()
                    open?.let { it.Page(frame) { stands } }
                }
            }) { view ->
                game { place, taken ->
                    stands = taken
                    open = place
                    view.settleShell()
                    laid.intValue.also {
                        laid.intValue = MARKS
                        open = null
                        view.settleShell()
                    }
                }
            }
        }

    @Composable
    private fun Place.Page(
        frame: SessionState,
        stands: () -> Boolean,
    ) {
        val gate = remember(this) { visit?.let { ExamGate(it, { false }) {} } }
        CompositionLocalProvider(LocalExamGate provides gate) {
            keptPage(frame, AppId(app), phone, stands) { laid = rememberSaveable { mutableIntStateOf(NOTHING) } }
        }
    }

    private companion object {
        const val NOTHING = 0
        const val MARKS = 3
    }
}
