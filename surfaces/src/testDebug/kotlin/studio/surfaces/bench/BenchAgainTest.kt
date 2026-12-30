package studio.surfaces.bench

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.VoicePlayback
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * He turns the phone, goes to the settings or to the library, or the phone ends the app. Each of them takes the page off the
 * glass and builds the phone anew, and nobody else has touched anything.
 */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BenchAgainTest {
    private val story = DoorStory(BenchFixture.bench)
    private val voice = ChatVoice()
    private val note = BenchFixture.bench.note
    private val tools = ToolMemory()
    private val opened = mutableListOf<QuietAudio>()
    private var notes by mutableStateOf(listOf(1 to "note", 2 to "plain"))
    private var coached = 0
    private var due by mutableStateOf(false)
    private lateinit var keys: OnBackPressedDispatcher

    @After
    fun over() = story.close()

    /** One sitting in front of the phone, from the moment it is built until it is taken away. */
    private fun sitting(
        memory: BenchMemory = BenchMemory(),
        silent: Boolean = false,
        play: FingerScreen.(BenchMemory) -> Unit,
    ) {
        val phone = BenchFixture.phone({ _, at -> QuietAudio(at).also { opened += it } }, silent = silent)
        val door =
            BenchDoor(story.session, story.pack, phone, memory) {
                PullCoach(due) {
                    due = false
                    coached++
                }
            }
        fingerScreen({ phone(door) }) {
            pause(100)
            play(memory)
        }
    }

    @Composable
    private fun phone(door: BenchDoor) {
        keys = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
        CompositionLocalProvider(LocalGlass provides Glass(story.session), LocalToolMemory provides tools) {
            door.Around {
                Column {
                    for ((row, name) in notes) {
                        key(
                            row,
                        ) { door.Handle(story.target(name), voice) { Box(Modifier.fillMaxWidth().height(48.dp)) } }
                    }
                }
            }
        }
    }

    private fun FingerScreen.pull() {
        down(180f, 24f)
        for (step in 1..8) to(180f, 24f + 10 * step)
        up(180f, 104f)
        pause(700)
    }

    /** Only the first window of a test has no status bar. */
    private fun FingerScreen.back() {
        down(24f, 80f)
        up(24f, 80f)
        pause(100)
    }

    @Test
    fun thePageLiesOpenAgainWhereHeLeftItAndTheNoteLearnsThePlace() {
        voice.status.value = VoicePlayback(selected = true)
        sitting { memory ->
            pull()
            checkNotNull(memory.desk(note)).run {
                reel.move(BenchFixture.CUT)
                pin()
                set(Hands(voice = 20f))
            }
            pause(100)
        }
        assertEquals("closed", opened.single().told.last())
        repeat(2) {
            sitting { memory ->
                assertEquals(note, memory.open)
                assertEquals(BenchFixture.CUT to BenchRun.RESTS, opened.last().placeMs to opened.last().now)
                val desk = checkNotNull(memory.desk(note))
                assertEquals(BenchFixture.CUT to Hands(voice = 20f), desk.mark.pinMs to desk.hands)
            }
        }
        assertEquals(3, opened.size)
        assertEquals(emptyList(), voice.told, "nobody has left the page")
        sitting { memory ->
            back()
            assertEquals(null, memory.open)
            assertEquals(listOf("seek ${BenchFixture.CUT}"), voice.told)
        }
        sitting { assertEquals(null, it.open, "he had closed it himself") }
        assertEquals(4, opened.size)
    }

    /** Begun again, the story has not sent him this recording yet. When it does, no page may jump at him. */
    @Test
    fun aRecordingThatHeDoesNotHaveOpensNoPage() {
        val memory = BenchMemory().apply { open = AssetId("later") }
        sitting(memory) {
            assertEquals(null, memory.open)
            assertEquals(0, opened.size)
            pull()
            assertEquals(1, opened.size, "the phone lies free")
        }
    }

    /** The story itself takes the page away. The next pull must not run back to where the note stood before. */
    @Test
    fun whenAToolAsksTheNoteLearnsThePlaceToo() {
        voice.status.value = VoicePlayback(selected = true)
        sitting { memory ->
            pull()
            checkNotNull(memory.desk(note)).reel.move(BenchFixture.CUT)
            story.answer()
            pause(100)
            assertEquals(null, memory.open)
            assertEquals(listOf("seek ${BenchFixture.CUT}"), voice.told, "and nothing begins to play")
            pull()
            assertEquals(BenchFixture.CUT, opened.last().placeMs)
        }
    }

    /** The first note rolls away before anybody was shown the pull. Then the next one shows it. */
    @Test
    fun theCoachGoesOnToTheNextNote() {
        due = true
        notes = listOf(1 to "note", 2 to "note")
        sitting {
            pause(500)
            notes = listOf(2 to "note")
            pause(3_000)
            assertEquals(1, coached)
        }
    }

    /** Only a page that he pulls comes from above. One that lay open lies there at once. */
    @Test
    fun aPageThatLayOpenDoesNotComeDownAgain() {
        fun FingerScreen.moves(): Boolean {
            val first = light(180f, 300f) to light(20f, 560f)
            pause(1_000)
            return first != light(180f, 300f) to light(20f, 560f)
        }
        sitting {
            down(180f, 24f)
            for (step in 1..8) to(180f, 24f + 10 * step)
            up(180f, 104f)
            assertTrue(moves(), "a pull brings it down")
        }
        sitting { memory ->
            assertEquals(note, memory.open)
            assertFalse(moves())
        }
    }

    /** With the sound off the strip runs as well. Whoever leaves it so does not want the note to go on in the chat. */
    @Test
    fun withTheSoundOffNothingGoesOnInTheChat() {
        for (silent in listOf(true, false)) {
            voice.status.value = VoicePlayback(selected = true)
            voice.told.clear()
            sitting(silent = silent) { memory ->
                pull()
                opened.last().play()
                pause(100)
                keys.onBackPressed()
                pause(100)
                assertEquals(null, memory.open)
            }
            assertEquals(!silent, "play" in voice.told, "${voice.told}")
        }
    }
}
