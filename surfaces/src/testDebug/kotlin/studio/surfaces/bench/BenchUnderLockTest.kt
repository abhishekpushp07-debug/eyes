package studio.surfaces.bench

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.ui.phone.glass.Glass
import studio.ui.phone.glass.LocalGlass
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The screen goes dark while he listens. No sound comes out of a locked phone. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BenchUnderLockTest {
    private val story = DoorStory(BenchFixture.bench, dark = true)
    private val glass = Glass(story.session)
    private lateinit var back: OnBackPressedDispatcher
    private val opened = mutableListOf<QuietAudio>()
    private val sounds = BenchFixture.phone({ _, at -> QuietAudio(at).also { opened += it } })
    private val door = BenchDoor(story.session, story.pack, sounds, BenchMemory()) { PullCoach(false) {} }

    @After
    fun over() = story.close()

    @Test
    fun theLockSilencesTheBenchAndItStandsThereAfterwards() =
        fingerScreen({
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            CompositionLocalProvider(LocalGlass provides glass) {
                door.Around {
                    Column {
                        door.Handle(story.target("note"), ChatVoice()) { Box(Modifier.fillMaxWidth().height(48.dp)) }
                    }
                }
            }
        }) {
            down(180f, 24f)
            for (step in 1..8) to(180f, 24f + 10 * step)
            up(180f, 104f)
            pause(700)
            val layers = opened.single()
            layers.play()
            pause(100)
            assertEquals(BenchRun.RUNS, layers.now)
            assertTrue(back.hasEnabledCallbacks())
            story.session.intent(Intent.Play(Input.Choose(0, 0)))
            story.time.advanceUntilIdle()
            assertTrue(story.session.state.value.director.locked)
            pause(1_000)
            assertEquals(BenchRun.RESTS, layers.now, "The recording goes on under the lock")
            assertTrue("closed" !in layers.told, "The bench is gone")
            assertFalse(back.hasEnabledCallbacks(), "Back on the lock closes a page that nobody sees")
        }

    /** The app was ended while the phone lay there locked. Nobody knows yet what he has got, and the page waits. */
    @Test
    fun aPageThatLayOpenWaitsBehindTheLockOfTheNewPhone() {
        story.time.advanceUntilIdle()
        story.session.intent(Intent.Play(Input.Choose(0, 0)))
        story.time.advanceUntilIdle()
        assertTrue(story.session.state.value.director.locked)
        val memory = BenchMemory().apply { open = BenchFixture.bench.note }
        val again = BenchDoor(story.session, story.pack, sounds, memory) { PullCoach(false) {} }
        fingerScreen({ CompositionLocalProvider(LocalGlass provides glass) { again.Around { } } }) {
            pause(1_000)
            assertEquals(BenchFixture.bench.note, memory.open)
            assertEquals(0, opened.size)
            story.session.intent(Intent.Unlock())
            story.time.advanceUntilIdle()
            pause(1_000)
            assertEquals(BenchFixture.bench.note to 1, memory.open to opened.size)
        }
    }
}
