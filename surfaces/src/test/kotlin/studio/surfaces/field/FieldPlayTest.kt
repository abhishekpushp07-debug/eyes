package studio.surfaces.field

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.saveable.SaverScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.Order
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places in a roll.
internal class FieldPlayTest {
    private val everything = SaverScope { true }
    private val brief = HouseSample.brief

    /** Puts the page away and opens it again, as the phone does it: the order from the session, the rest written down. */
    private fun FieldPlay.again(open: () -> FieldPlay): FieldPlay {
        val saver = fieldSaver(open)
        val saved = with(saver) { everything.save(this@again) }
        return checkNotNull(saver.restore(checkNotNull(saved)))
    }

    @Test
    fun aWatchGoesOnWhereItStood() {
        val watch = GateSample.scene(kept = listOf(0), elapsedMs = LATER)
        watch.open(0)
        watch.ask(open = true)
        val back = watch.again { Watch.open(GateSample.watch, GateSample.evening, watch.order) } as Watch
        assertEquals(watch.time to watch.roll.kept, back.time to back.roll.kept)
        assertEquals(watch.opened to true, back.opened to back.asking)
        assertNull(back.given)
    }

    @Test
    fun aStepHalfDecidedLiesThereAgain() {
        val walk = StreetSample.walk("cloth.near")
        val way = checkNotNull(walk.corner).ways.keys.last()
        walk.take(way)
        walk.keep(near = false)
        val back = walk.again { StreetSample.walk("cloth.near") } as Walk
        assertEquals(way to false, back.way to back.near)
        val further = walk.again { StreetSample.walk("cloth.near", "over.near") } as Walk
        assertNull(further.way, "this corner has no such way")
    }

    @Test
    fun aUnitInHisHandAndTheLastQuestionLieThereAgain() {
        val plan = RaidDraft(brief, mapOf("four" to "side"))
        plan.pick(HouseSample.unit("two"))
        assertEquals("two", (plan.again { RaidDraft(brief, plan.posts) } as RaidDraft).picked?.id)
        plan.ask(open = true)
        val back = plan.again { RaidDraft(brief, plan.posts) } as RaidDraft
        assertTrue(back.asking && back.picked == null && back.given == null)
    }

    /** What the phone wrote down may be older than the title. Nothing of it stops the scene. */
    @Test
    fun whatDoesNotBelongToTheSceneIsLeftOut() {
        val strange = listOf(emptyList(), listOf("ghost", "yes", -4, 7, 9, 2), listOf(null, null, null, null, 5L, "x"))
        val scenes = listOf(RaidDraft(brief), StreetSample.walk(), GateSample.scene())
        for (scene in scenes) {
            val fresh = scene.left
            for (left in strange) scene.goOn(left)
            assertEquals(fresh, scene.left)
            assertNull(scene.given)
        }
    }

    /** Without the page only the order is left. He must not see again, with places on the roll, what he has seen. */
    @Test
    fun afterANewStartTheWatchGoesOnWhereTheLastPictureWasTaken() {
        val kept = GateSample.watch.sights.take(2).map { it.frame }
        val back = Watch.open(GateSample.watch, GateSample.evening, GateSample.scene(kept.reversed()).order)
        assertEquals(kept.last(), back.sight?.frame)
        assertEquals("21:40:20", back.time)
        assertEquals("21:40:00", Watch.open(GateSample.watch, GateSample.evening).time)
        back.goOn(listOf(59_000L))
        assertEquals("21:40:59", back.time)
    }

    /** A call, or the pocket: when he looks again a minute later the gate stands as he left it, and so does the raid. */
    @Test
    fun nothingPassesWhileThePhoneIsAway() {
        val watch = GateSample.scene()
        val clock = RunClock()
        for (run in listOf<suspend () -> Unit>({ watch.run() }, { clock.run(last = 6) {} })) {
            val frames = BroadcastFrameClock()
            val scope = CoroutineScope(Dispatchers.Unconfined + frames)
            scope.launch { run() }
            for (ms in listOf(0L, 16L, 60_016L, 60_032L)) frames.sendFrame(Duration.ofMillis(ms).toNanos())
            scope.cancel()
        }
        assertTrue(watch.elapsedMs in 32L..200L, "${watch.elapsedMs}")
        assertEquals(0, clock.minute)
        assertTrue(clock.part > 0)
    }

    @Test
    fun whatIsKeptIsWhatIsGiven() {
        val plan = RaidDraft(brief, mapOf("four" to "side", "two" to "yard"))
        val walk = StreetSample.walk("cloth.near", "over.near")
        for (play in listOf(plan, RaidDraft(brief), walk, GateSample.scene(kept = listOf(0)), GateSample.scene())) {
            val order = play.order
            play.give()
            assertEquals(order, play.given)
            assertEquals(order, play.order)
        }
    }

    private companion object {
        const val LATER = 23_456L
    }
}
