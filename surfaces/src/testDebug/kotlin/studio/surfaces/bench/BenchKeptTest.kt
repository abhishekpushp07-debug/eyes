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

    /** A new app: it knows the story, and of the bench only what the phone has [kept]. */
    private fun app(
        kept: Map<String, List<Any?>>?,
        playback: String = "p62/1",
        play: BenchMemory.() -> Unit,
    ): Map<String, List<Any?>> {
        val registry = SaveableStateRegistry(kept) { true }
        val memory = BenchMemory().apply { shown(table) }
        lateinit var saved: Map<String, List<Any?>>
        spokenScreen({ page(registry) { memory.keep(playback) } }) {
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
        app(kept, "p62/2") { assertEquals(0L to null, desk().reel.placeMs to desk().mark.pinMs) }
        val memory = BenchMemory().apply { shown(table) }
        memory.desk().reel.jump(BenchFixture.TONE)
        spokenScreen({ page(SaveableStateRegistry(kept) { true }) { memory.keep("p62/1") } }) {
            nodes()
            assertEquals(BenchFixture.TONE, memory.desk().reel.placeMs)
        }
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
