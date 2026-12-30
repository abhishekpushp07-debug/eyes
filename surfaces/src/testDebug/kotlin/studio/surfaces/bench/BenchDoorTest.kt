package studio.surfaces.bench

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.plugin.VoicePlayback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A chat of two notes, 48 dp each. The first one has a bench and a handle in the middle of its lower edge. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BenchDoorTest {
    private val story = DoorStory(BenchFixture.bench)
    private val glass = Glass(story.session)
    private val voice = ChatVoice()
    private val memory = BenchMemory()
    private val opened = mutableListOf<QuietAudio>()
    private var due by mutableStateOf(false)
    private var coached = 0
    private var taps = 0
    private val door = door(memory)

    private fun door(memory: BenchMemory) =
        BenchDoor(
            story.session,
            story.pack,
            BenchFixture.phone({ _, at -> QuietAudio(at).also { opened += it } }),
            memory,
        ) {
            PullCoach(due) {
                due = false
                coached++
            }
        }

    private fun desk() = assertNotNull(memory.desk(BenchFixture.bench.note))

    @After
    fun over() = story.close()

    @Composable
    private fun chat(
        notes: List<String> = listOf("note", "plain"),
        door: BenchDoor = this.door,
    ) = CompositionLocalProvider(LocalGlass provides glass) {
        door.Around {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (note in notes) {
                    door.Handle(story.target(note), voice) { wave(note) }
                }
                Box(Modifier.height(2_000.dp))
            }
        }
    }

    @Composable
    private fun wave(note: String) =
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics { contentDescription = note }
                .pointerInput(Unit) { detectTapGestures { taps++ } },
        )

    private fun FingerScreen.pull(
        y: Float = 24f,
        x: Float = 180f,
        way: Int = 80,
    ) {
        down(x, y)
        for (step in 1..8) to(x, y + way * step / 8)
        up(x, y + way)
        pause(700)
    }

    /** The key in the upper left corner of the page. */
    private fun FingerScreen.back() {
        down(24f, 24f)
        up(24f, 24f)
        pause(100)
    }

    @Test
    fun aPullOpensTheNoteWhereItPlaysAndLeavingTakesThePlaceBack() {
        voice.status.value = VoicePlayback(selected = true, playing = true)
        voice.placeMs = 9_000
        fingerScreen({ chat() }) {
            pull()
            val layers = opened.single()
            assertEquals("shadow 9160", layers.told.last(), "it runs beside the note first, unheard")
            assertEquals(BenchRun.RESTS, layers.now)
            layers.placeMs = 9_180
            voice.placeMs = 9_170
            pause(50)
            assertEquals(BenchRun.RUNS, layers.now)
            layers.placeMs = 12_000
            pause(50)
            desk().set(Hands(voice = 20f))
            voice.status.value = VoicePlayback(selected = true)
            pause(50)
            back()
            assertEquals(listOf("seek 12000", "play"), voice.told)
            assertEquals("closed", layers.told.last())
            voice.status.value = VoicePlayback(selected = true)
            pull()
            assertEquals(12_000L to "voice 20", opened.last().placeMs to opened.last().told.first(), "as it was left")
        }
    }

    /** Somebody calls while he listens. The recording is silent with its page, and stands where he was when it comes back. */
    @Test
    fun aCallStopsTheSoundAndTheBenchStandsThereAgainWhereItWas() =
        fingerScreen({ chat() }) {
            pull()
            val layers = opened.single()
            layers.play()
            layers.placeMs = 5_000
            pause(100)
            glass.inFront(true)
            pause(1_000)
            assertEquals(BenchRun.RESTS, layers.now, "the recording goes on under the ring")
            glass.inFront(false)
            pause(1_000)
            assertEquals(1 to false, opened.size to ("closed" in layers.told))
            assertEquals(5_000L to BenchRun.RESTS, desk().reel.placeMs to layers.now, "nothing bursts out after a call")
        }

    /** Android ends the app while somebody calls. What he had found on the page behind the call is written down as well. */
    @Test
    fun whatHeFoundIsWrittenDownWhileThePageSleeps() {
        var kept: Map<String, List<Any?>>? = null
        for (memory in List(2) { BenchMemory() }) {
            val registry = SaveableStateRegistry(kept) { true }
            val door = door(memory)
            fingerScreen({
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { chat(door = door) }
            }) {
                pull()
                val desk = checkNotNull(memory.desk(BenchFixture.bench.note))
                if (kept == null) {
                    desk.reel.move(BenchFixture.CUT)
                    desk.pin()
                    glass.inFront(true)
                    pause(100)
                    kept = registry.performSave()
                    glass.inFront(false)
                }
                assertEquals(BenchFixture.CUT, desk.mark.pinMs)
            }
        }
    }

    @Test
    fun aNoteThatRestsOpensAtRestAndOneThatWasNeverPlayedKeepsTheBenchsOwnPlace() =
        fingerScreen({ chat() }) {
            pull()
            assertEquals(0L to BenchRun.RESTS, opened.single().placeMs to opened.single().now)
            desk().reel.move(7_000)
            back()
            assertEquals(emptyList(), voice.told, "a note that was never touched stays so")
            pull()
            assertEquals(7_000L, opened.last().placeMs)
            back()
            voice.status.value = VoicePlayback(selected = true)
            voice.placeMs = 3_000
            pull()
            assertEquals(3_000L, opened.last().placeMs)
        }

    @Test
    fun onlyAPullDownOnTheHandleOfANoteWithABenchOpensIt() =
        fingerScreen({ chat() }) {
            pull(way = 20)
            pull(x = 90f)
            pull(y = 60f)
            down(180f, 24f)
            up(180f, 24f)
            pause(400)
            assertEquals(0 to 1, opened.size to taps, "a tap belongs to the wave")
            pull(way = -40)
            assertEquals(0, opened.size, "up is the way of the chat")
            pull(y = 60f)
            assertEquals(0, opened.size, "it goes back with the chat")
            pull()
            assertEquals(1, opened.size)
        }

    /** The phone may end the app while he is in another one. What he found comes back, and the story never hears of it. */
    @Test
    fun aPinIsStillThereAfterThePhoneHasEndedTheApp() {
        val before = story.session.state.value.committedInputs
        val memories = List(2) { BenchMemory() }
        var kept: Map<String, List<Any?>>? = null
        for (memory in memories) {
            val registry = SaveableStateRegistry(kept) { true }
            val door = door(memory)
            fingerScreen({
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { chat(door = door) }
            }) {
                pull()
                val desk = checkNotNull(memory.desk(BenchFixture.bench.note))
                if (kept == null) {
                    desk.reel.move(BenchFixture.CUT)
                    desk.pin()
                    desk.set(Hands(voice = 20f))
                }
                pause(100)
                assertEquals(BenchFixture.CUT to BenchFixture.CUT, desk.reel.placeMs to desk.mark.pinMs)
                assertEquals(Hands(voice = 20f), desk.hands)
                kept = registry.performSave()
            }
        }
        assertEquals(before, story.session.state.value.committedInputs)
    }

    @Test
    fun aToolThatAsksClosesItAndNothingStartsToPlay() =
        fingerScreen({ chat() }) {
            pull()
            opened.single().play()
            pause(1_000)
            assertEquals(BenchRun.RUNS, opened.single().now, "the choice in the chat waits")
            story.answer()
            pause(100)
            assertEquals("closed", opened.single().told.last(), "the tool has opened by itself")
            assertEquals(emptyList(), voice.told)
            pull()
            pause(1_000)
            assertEquals(2 to false, opened.size to ("closed" in opened.last().told), "it stood there when he pulled")
            story.answer()
            pause(100)
            pull()
            assertEquals(2, opened.size, "the question itself has the bench now")
        }

    @Test
    fun theReaderHasTheSameAmongTheActionsOfThisNoteAndOfNoOther() =
        spokenScreen({ benchWords { chat() } }) {
            val words = Words.of("en")
            assertEquals(1, names().count { words.text(P62Words.APART) in it && "note" in it })
            assertEquals(1, names().count { it == "plain" }, "it looks and speaks as ever")
            custom(words.text(P62Words.APART))
            assertEquals(1, names().count { words.text(LexKeys.CHAT_BACK) in it })
            assertEquals(1, names().count { words.text(P62Words.TURN) in it }, "two voices, so the head can be turned")
            assertEquals(0, names().count { "plain" in it }, "what lies behind the page is not read")
            nodes().single { words.text(LexKeys.CHAT_BACK) in it.description }.activate()
            assertEquals(1, names().count { it == "plain" })
        }

    @Test
    fun theCoachShowsThePullOnceOnTheFirstNoteAndNeverToOneWhoKnowsIt() {
        due = true
        fingerScreen({ chat(listOf("note", "note")) }) {
            pause(500)
            assertEquals(0, coached, "a bubble that has just come is left alone")
            pause(2_000)
            assertEquals(1 to false, coached to due)
            pause(3_000)
            assertEquals(1, coached)
            due = true
            pull()
            assertEquals(2 to 1, coached to opened.size, "who has pulled need not be shown")
        }
    }

    private fun SpokenScreen.names() = nodes().map { it.description }
}
