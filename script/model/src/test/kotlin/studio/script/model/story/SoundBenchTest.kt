package studio.script.model.story

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.CanonicalJson
import studio.script.model.ir.LogRowTarget
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class SoundBenchTest {
    private val voice = SoundLayer(LayerKind.VOICE, 0, 1, AssetId("note-voice"))
    private val room = SoundLayer(LayerKind.ROOM, 2, 2, AssetId("note-room"))
    private val behind = SoundLayer(LayerKind.BEHIND, 3, 3, AssetId("note-behind"))
    private val whistle = SoundMark("whistle", 4_000, 6_000, "A long high note that bends down", 3)
    private val bench = bench()

    private fun bench(
        layers: List<SoundLayer> = listOf(voice, room, behind),
        marks: List<SoundMark> = listOf(whistle),
        lengthMs: Long = 20_000,
    ) = SoundBench(AssetId("note"), AssetId("note-layers"), lengthMs, layers, marks)

    @Test
    fun aMarkKnowsItsLayerAndItsSideFromTheChannelItIsIn() {
        val left = whistle.copy(id = "left", channel = 0)
        val right = whistle.copy(id = "right", channel = 1)
        val whole = whistle.copy(id = "whole", channel = null)
        assertEquals(listOf(voice, voice, behind, null), listOf(left, right, whistle, whole).map(bench::layer))
        assertEquals(
            listOf(SoundSide.LEFT, SoundSide.RIGHT, SoundSide.MIDDLE, SoundSide.MIDDLE),
            listOf(left, right, whistle, whole).map(bench::side),
        )
    }

    @Test
    fun aDamagedBenchIsNotOffered() {
        assertTrue(bench.valid())
        assertTrue(bench(marks = emptyList()).valid())
        val unused = listOf(voice.copy(right = 0), behind.copy(left = 3, right = 4))
        assertTrue(bench(layers = unused).valid(), "Channels of the file may stay unused")
        assertTrue(bench(lengthMs = 600_000).valid(), "Ten minutes")
        assertTrue(
            bench(marks = listOf(whistle.copy(toMs = 20_000, channel = null))).valid(),
            "To the very end, everywhere",
        )
        val broken =
            listOf(
                bench(layers = emptyList(), marks = emptyList()),
                bench(layers = listOf(voice, room, room.copy(left = 3, right = 3))),
                bench(layers = listOf(voice, room, behind.copy(left = 2, right = 2)), marks = emptyList()),
                bench(layers = listOf(voice.copy(left = -1)), marks = emptyList()),
                bench(marks = listOf(whistle.copy(fromMs = -1))),
                bench(marks = emptyList(), lengthMs = 0),
                bench(layers = listOf(voice, behind.copy(right = 5))),
                bench(marks = listOf(whistle, whistle)),
                bench(marks = listOf(whistle.copy(text = " "))),
                bench(marks = listOf(whistle.copy(toMs = 4_000))),
                bench(marks = listOf(whistle.copy(toMs = 20_001))),
                bench(marks = listOf(whistle.copy(channel = 4))),
                bench(lengthMs = 600_001),
            )
        assertEquals(emptyList(), broken.filter { it.valid() })
    }

    @Test
    fun anInstantBelongsToOneMarkOnly() {
        assertFalse(whistle.during(3_999))
        assertTrue(whistle.during(4_000))
        assertFalse(whistle.during(6_000))
        assertEquals(listOf(0, 0, 1, 200), listOf(0L, 19L, 20L, 4_000L).map(SoundBench::frameAt))
    }

    @Test
    fun benchAndHourSurviveThePack() {
        val hour = SoundHour("gong", "The gong on the board", StoryClock(972), LogRowTarget(AssetId("board"), 3))
        val packed = CanonicalJson.encode(SoundBench.serializer(), bench)
        val known = CanonicalJson.encode(SoundHour.serializer(), hour)
        assertEquals(bench, Json.decodeFromString(SoundBench.serializer(), packed.decodeToString()))
        assertEquals(hour, Json.decodeFromString(SoundHour.serializer(), known.decodeToString()))
        assertFalse(
            "channel" in CanonicalJson.encode(SoundMark.serializer(), whistle.copy(channel = null)).decodeToString(),
        )
    }
}
