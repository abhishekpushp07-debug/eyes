package studio.ui.phone.paper

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Test
import studio.kernel.AssetId
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperDent
import studio.script.model.story.PaperLight
import studio.script.model.story.PaperRelief
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Synthetic ways of a finger, in parts of the rim.
internal class LampStateTest {
    private val box = PaperBox(0.1, 0.2, 0.3, 0.1)
    private val dents =
        listOf(
            PaperDent("first", "One", box),
            PaperDent("second", "Two", box, listOf(PaperLight.LEFT, PaperLight.RIGHT)),
            PaperDent("third", "Three", box, listOf(PaperLight.TOP)),
        )
    private val relief =
        PaperRelief(AssetId("dents"), PaperLight.entries.associateWith { AssetId("lit-$it") }, dents)

    @Test
    fun aDragPastTheRimStaysOnTheRim() {
        val lamp = LampState()
        lamp.press()
        repeat(40) { step ->
            lamp.drag(Offset(-0.2f, 0.03f * step))
            assertTrue(lamp.at.getDistance() <= 1.0001f)
        }
        assertEquals(1f, lamp.at.getDistance(), 0.0001f)
        val rim = lamp.at
        lamp.drag(rim * -0.5f)
        assertEquals(
            0.5f,
            lamp.at.getDistance(),
            0.0001f,
            "The way back starts at the rim and not where the finger went",
        )
    }

    @Test
    fun tiltWaitsForTheFingerAndAddsToWhereItLeftTheLamp() =
        runBlocking {
            val lamp = LampState()
            lamp.tilt(0.3f, 0f)
            assertEquals(Offset(0.3f, 0f), lamp.at)
            lamp.press()
            assertEquals(Offset(0.3f, 0f), lamp.at, "The finger takes the lamp where it hangs")
            lamp.drag(Offset(0f, -0.5f))
            lamp.tilt(-0.4f, 0.4f)
            assertEquals(Offset(0.3f, -0.5f), lamp.at)
            lamp.release(null)
            assertEquals(Offset(0.3f, -0.5f), lamp.at)
            lamp.tilt(-0.4f, 0.4f)
            assertEquals(Offset(0.3f, -0.5f), lamp.at, "The tilt it was let go in is the new level")
            lamp.tilt(-0.5f, 0.4f)
            assertNear(Offset(0.2f, -0.5f), lamp)
            lamp.lift()
            lamp.tilt(0f, 0f)
            assertNear(Offset(0.2f, -0.5f), lamp)
            lamp.go(PaperLight.TOP, null)
            lamp.tilt(0.6f, 0.6f)
            assertNear(Offset(0f, -1f), lamp)
            lamp.press()
            lamp.release(null)
            lamp.tilt(0.6f, 0.9f)
            assertNear(Offset(0f, -0.7f), lamp)
        }

    @Test
    fun withStillsEveryDragEndsAtAStop() =
        runBlocking {
            for (way in ways()) {
                val lamp = LampState(free = false)
                lamp.drag(way)
                val light = lamp.light
                lamp.release(null)
                assertEquals(light, lamp.light)
                assertEquals(light, lamp.rest)
                assertEquals(light?.let(LampSpot::of) ?: LampSpot.OVERHEAD, lamp.spot)
                val stop = lamp.at
                lamp.tilt(0f, 0f)
                assertEquals(stop, lamp.at)
                lamp.tilt(-0.5f * stop.x, 0.5f)
                assertNear(Offset(0.5f * stop.x, stop.y + 0.5f), lamp)
            }
        }

    @Test
    fun theSameWayShowsTheSameDentsOnBothRoads() =
        runBlocking {
            for (way in ways()) {
                val shown =
                    listOf(true, false).map { free ->
                        val lamp = LampState(free = free)
                        lamp.press()
                        repeat(8) { lamp.drag(way / 8f) }
                        lamp.release(null)
                        relief.shown(lamp.spot)
                    }
                assertEquals(shown.first(), shown.last(), "$way")
            }
            for (stop in listOf(null) + PaperLight.entries) {
                val shown =
                    listOf(true, false).map { free ->
                        val lamp = LampState(free = free)
                        lamp.go(stop, null)
                        assertEquals(stop, lamp.light)
                        relief.shown(lamp.spot)
                    }
                assertEquals(shown.first(), shown.last())
                assertEquals(stop == null, shown.first().isEmpty())
            }
        }

    @Test
    fun aFingerTakesTheLampOverOnItsWay() {
        val clock = BroadcastFrameClock()
        runBlocking(clock) {
            val lamp = LampState()
            val way =
                async(
                    start = CoroutineStart.UNDISPATCHED,
                ) { lamp.go(PaperLight.LEFT, MotionTokens.Default.pinDrop.spec) }
            for (frame in 0L..20L) {
                clock.sendFrame(frame * 16_000_000)
                settled()
                if (frame == 10L) {
                    assertTrue(lamp.at.x in -0.9f..-0.1f, "${lamp.at}")
                    assertNull(lamp.rest, "On the way it is not at rest")
                    lamp.press()
                }
            }
            val left = lamp.at
            repeat(20) {
                clock.sendFrame((30L + it) * 16_000_000)
                settled()
            }
            assertEquals(left, lamp.at)
            assertFalse(left == Offset(-1f, 0f))
            way.cancel()
        }
    }

    private fun assertNear(
        expected: Offset,
        lamp: LampState,
    ) = assertEquals(0f, (lamp.at - expected).getDistance(), 0.0001f, "${lamp.at}")

    private suspend fun settled() = repeat(3) { yield() }

    private fun ways(): List<Offset> =
        (0 until 24).flatMap { turn ->
            val angle = turn * 0.2618f + 0.1f
            listOf(0.2f, 0.59f, 0.61f, 1.4f).map { Offset(cos(angle) * it, sin(angle) * it) }
        }
}
