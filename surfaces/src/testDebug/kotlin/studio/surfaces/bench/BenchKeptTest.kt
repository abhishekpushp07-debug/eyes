package studio.surfaces.bench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.SoundTable
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals

/** The phone ends the app while the player is in another one. What he had found is there when he comes back. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchKeptTest {
    private val note = BenchFixture.bench.note
    private val table = SoundTable(listOf(BenchFixture.bench), emptyList())
    private val first = Played("p62/s1/1", 1, 0)

    /** A new app: it knows the story, and of the bench only what the phone has [kept]. */
    private fun app(
        kept: Map<String, List<Any?>>?,
        played: Played = first,
        sitting: Long = 1L,
        play: BenchMemory.() -> Unit,
    ): Map<String, List<Any?>> {
        val registry = SaveableStateRegistry(kept) { true }
        val memory = BenchMemory(sitting).apply { shown(table) }
        lateinit var saved: Map<String, List<Any?>>
        spokenScreen({ page(registry) { memory.keep { played } } }) {
            nodes()
            memory.play()
            nodes()
            saved = registry.performSave()
        }
        return saved
    }

    @Composable
    private fun page(
        registry: SaveableStateRegistry,
        content: @Composable () -> Unit,
    ) = CompositionLocalProvider(LocalSaveableStateRegistry provides registry, content = content)

    private fun BenchMemory.desk() = checkNotNull(desk(note))

    @Test
    fun placePinAndFadersComeBackAndTheSameQuestionIsStillTheSame() {
        val left = Hands(voice = 30f, behind = 0f, turn = -60)
        var kept =
            app(null) {
                begin(3, desk())
                desk().set(left)
                desk().reel.jump(BenchFixture.CUT)
                desk().pin()
                desk().reel.jump(BenchFixture.TONE)
            }
        kept = app(kept) { }
        app(kept) {
            begin(3, desk())
            assertEquals(left, desk().hands)
            assertEquals(BenchFixture.TONE to BenchFixture.CUT, desk().reel.placeMs to desk().mark.pinMs)
            begin(4, desk())
            assertEquals(Hands(), desk().hands)
        }
    }

    @Test
    fun aRecordingInHandAndAnotherPlaybackAreLeftAlone() {
        val kept = app(null) { desk().reel.jump(BenchFixture.CUT) }
        app(kept, first.copy(playback = 2)) { assertEquals(0L to null, desk().reel.placeMs to desk().mark.pinMs) }
        val memory = BenchMemory().apply { shown(table) }
        memory.desk().reel.jump(BenchFixture.TONE)
        spokenScreen({ page(SaveableStateRegistry(kept) { true }) { memory.keep { first } } }) {
            nodes()
            assertEquals(BenchFixture.TONE, memory.desk().reel.placeMs)
        }
    }

    /**
     * Every sitting counts its playbacks from one. He had begun the evening anew, so it was the third, and after the library, or
     * when the phone has ended the app, the same evening is the first. The answers in the save tell that it is the same.
     */
    @Test
    fun inAnotherSittingTheSameEveningIsKnownByItsAnswers() {
        val then = first.copy(playback = 3, inputs = 4)
        val kept = app(null, then) { desk().reel.jump(BenchFixture.CUT) }

        fun place(now: Played): Long {
            var at = -1L
            app(kept, now, sitting = 2L) { at = desk().reel.placeMs }
            return at
        }
        for (inputs in listOf(4, 5)) assertEquals(BenchFixture.CUT, place(then.copy(playback = 1, inputs = inputs)))
        assertEquals(0L, place(then.copy(playback = 3, inputs = 3)), "begun anew, he has given fewer answers")
        assertEquals(0L, place(then.copy(episode = "p62/s1/2", playback = 1)), "another evening")
        app(kept, then.copy(playback = 4, inputs = 9)) {
            assertEquals(0L, desk().reel.placeMs, "begun anew in the same sitting")
        }
    }

    /** The page that lay open is known by its recording. An evening begun anew has none, and a damaged line opens nothing. */
    @Test
    fun thePageThatLayOpenIsOpenAgain() {
        val kept = app(null) { open = note }
        app(kept) { assertEquals(note, open) }
        app(kept, first.copy(playback = 2)) { assertEquals(null, open) }
        val name = kept.keys.single()
        val lines = (kept.getValue(name).single() as List<*>).toMutableList()
        lines[3] = "No Name 5"
        app(mapOf(name to listOf(lines))) { assertEquals(null, open) }
    }

    @Test
    fun numbersThatMakeNoSenseChangeNothing() {
        val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)
        for (left in listOf(emptyList(), listOf(5L), List(9) { 5L })) desk.leave(left)
        assertEquals(BenchFixture.TONE to Hands(), desk.reel.placeMs to desk.hands)
        desk.leave(listOf(99_000_000L, 700L, -4L, 50L, 900L, 99_000_000L))
        assertEquals(Hands(voice = 100f, room = 0f, behind = 50f, turn = 100), desk.hands)
        assertEquals(BenchFixture.bench.lengthMs, desk.reel.placeMs)
    }
}
