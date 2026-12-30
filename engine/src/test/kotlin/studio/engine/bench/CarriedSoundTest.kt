package studio.engine.bench

import org.junit.Test
import studio.engine.SessionClock
import studio.engine.bench.BenchStory.bench
import studio.engine.bench.BenchStory.chat
import studio.engine.bench.BenchStory.hour
import studio.engine.bench.BenchStory.sender
import studio.engine.bench.BenchStory.text
import studio.engine.bench.BenchStory.voice
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.ANONYMOUS
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.SoundTable
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Who sent a recording, when, and with what beside it. */
@Suppress("MagicNumber")
class CarriedSoundTest {
    private val one = AssetId("one")
    private val sound = SoundTable(listOf(bench("one")), emptyList())

    private val question =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("A"), OptionDef("B")))

    /** Up to a question that nobody answers. */
    private fun play(
        ops: List<Op>,
        sound: SoundTable = this.sound,
        look: SessionClock.() -> Unit,
    ) = BenchStory.story(ops + Op.Ask(0), listOf(question), sound, REGISTER).sessionClock().use { time ->
        for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(chat))) time.perform(intent)
        time.look()
    }

    private fun SessionClock.sent() = Bench.sent(director.state.value, one)

    private fun SessionClock.now() = assertNotNull(Bench.revealed(director, director.state.value))

    @Test
    fun aRecordingBesideAPictureComesWithItsMessage() {
        val both = Body.Media("voice", count = 2, assets = listOf(AssetId("picture"), one))
        play(listOf(Op.Say(sender.id, both))) {
            assertEquals(listOf(one), now().benches.map { it.note })
            assertEquals("A", sent()?.name)
        }
    }

    /** Two notes of one sender have only the minute to tell them apart. */
    @Test
    fun aRecordingBearsTheMinuteOfItsMessage() {
        val minute = StoryInstant(StoryDate(2024, 1, 1), StoryClock(1_024))
        play(listOf(text("Before it"), voice("one").copy(at = minute))) { assertEquals(minute, sent()?.at) }
    }

    /** His name stands in the cast, and it may be what the story is about. */
    @Test
    fun aStrangerIsNotNamedByTheBench() =
        play(listOf(voice("one", BenchStory.stranger))) { assertEquals(ANONYMOUS, sent()?.name) }

    /** What was said before the story lies open in its chat from the beginning. */
    @Test
    fun anHourFromBeforeTheStoryIsKnownAtOnce() {
        val siren = hour("siren", Target.Message(BenchStory.known, "siren"))
        val gong = hour("gong", Target.Message(BenchStory.oldChat, "gong"))
        play(listOf(voice("one")), SoundTable(listOf(bench("one")), listOf(gong, siren))) {
            assertEquals(
                listOf("siren"),
                now().hours.map { it.id },
                "the other one lies in a file that is still hidden",
            )
        }
    }

    /** Files that are broken take their benches with them, and the hours stay as hidden as they were. */
    @Test
    fun withoutAnyBenchAnHourStillWaitsForItsSource() {
        val hours = SoundTable(emptyList(), listOf(hour("gong", LogRowTarget(BenchStory.register, 1))))
        play(listOf(text("Nothing yet")), hours) {
            assertEquals(emptyList(), now().hours)
            assertNull(sent())
        }
        play(List(REGISTER) { text("Line $it") }, hours) { assertEquals(hours, now()) }
    }

    private companion object {
        const val REGISTER = 4
    }
}
