package studio.engine

import studio.engine.vm.matches
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.ThreadId
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TargetsTest {
    private val room = ThreadId("room")
    private val desk = ThreadId("desk")
    private val pin = Target.Pin(PinId("P01"))
    private val file = Target.File(AssetId("front"))
    private val thread = Target.Thread(room)
    private val app = Target.App(AppId("room"))

    private fun exact(
        declared: Target,
        same: Target,
        other: Target,
        differentKind: Target,
    ) {
        assertTrue(declared.matches(same))
        assertFalse(declared.matches(other))
        assertFalse(declared.matches(differentKind))
        assertFalse(other.matches(same))
    }

    @Test
    fun idsAreTypedAndExact() {
        exact(pin, Target.Pin(PinId("P01")), Target.Pin(PinId("P010")), Target.Text("P01"))
        exact(file, Target.File(AssetId("front")), Target.File(AssetId("back")), Target.Hotspot(file.id, "left"))
        exact(thread, Target.Thread(ThreadId("room")), Target.Thread(desk), app)
        exact(app, Target.App(AppId("room")), Target.App(AppId("rooms")), thread)
        exact(Target.Pick(FIRST), Target.Pick(FIRST), Target.Pick(SECOND), pin)
    }

    @Test
    fun hotspotsNeedBothCoordinates() {
        val region = Target.Hotspot(file.id, "dial")
        exact(region, Target.Hotspot(file.id, "dial"), Target.Hotspot(file.id, "door"), file)
        assertFalse(region.matches(Target.Hotspot(AssetId("back"), "dial")))
    }

    @Test
    fun messagesMatchFragmentsOnlyWithinTheirThread() {
        val key = Target.Message(room, "Café 16.21")
        assertTrue(key.matches(Target.Message(room, "The CAFÉ  16.21 sharp")))
        for (near in listOf("The cafe 16.21 sharp", "The café 16:21 sharp")) {
            assertFalse(key.matches(Target.Message(room, near)), "A sign more or less is another message: $near")
        }
        assertTrue(key.matches(key))
        assertFalse(key.matches(Target.Message(desk, "Café 16.21")))
        assertFalse(key.matches(Target.Message(room, "16.21")))
        assertFalse(key.matches(Target.Text(key.fragment)))
    }

    @Test
    fun textMatchesWholeWordsInAnyOrder() {
        val key = Target.Text("Café red")
        assertTrue(key.matches(Target.Text("RED, old cafe!")))
        assertTrue(key.matches(Target.Text("cafe red")))
        assertFalse(key.matches(Target.Text("red")))
        assertFalse(key.matches(Target.Text("cafe redder")))
    }

    @Test
    fun timeIncludesBothEndpointsAndExactlyHalfOverlap() {
        val span = time("12:00", "12:30")
        assertTrue(span.matches(time("12:00")))
        assertTrue(span.matches(time("12:30")))
        assertFalse(span.matches(time("12:31")))
        assertFalse(span.matches(time("11:59")))
        assertTrue(span.matches(time("12:20", "12:40")))
        assertFalse(span.matches(time("12:20", "12:41")))
        assertTrue(span.matches(time("11:45", "12:45")))
        assertTrue(span.matches(time("12:01", "12:05")))
    }

    @Test
    fun overnightRangesUseClockTime() {
        val span = time("23:52", "00:10")
        assertTrue(span.matches(time("00:05")))
        assertTrue(span.matches(time("23:58", "00:05")))
        assertTrue(time("00:00", "00:05").matches(time("23:55", "00:05")))
        assertFalse(span.matches(time("00:11")))
        assertFalse(span.matches(time("01:00", "23:52")))
    }

    @Test
    fun sequencesMatchRecursivelyWithoutSortingOrTruncation() {
        val key = sequence(pin, sequence(thread, Target.Text("red")))
        val other = sequence(thread, Target.Text("red door"))
        assertTrue(key.matches(sequence(pin, other)))
        assertFalse(key.matches(sequence(other, pin)))
        assertFalse(key.matches(sequence(pin)))
        assertFalse(key.matches(sequence(pin, other, file)))
        assertFalse(key.matches(sequence(pin, sequence(app, Target.Text("red")))))
    }

    private fun sequence(vararg items: Target) = Target.Sequence(items.toList())

    private fun time(
        from: String,
        to: String = from,
    ) = Target.Time(clock(from), clock(to))

    private fun clock(text: String) = checkNotNull(StoryClock.parse(text).getOrNull())

    private companion object {
        const val FIRST = 0
        const val SECOND = 1
    }
}
