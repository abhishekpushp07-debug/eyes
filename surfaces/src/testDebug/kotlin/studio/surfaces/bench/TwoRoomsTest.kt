package studio.surfaces.bench

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class TwoRoomsTest {
    @Test
    fun onlyWhatWasShownAndNeverItself() {
        val dry =
            SoundBench(
                AssetId("dry"),
                AssetId("dry-layers"),
                1_000L,
                listOf(SoundLayer(LayerKind.VOICE, 0, 0, AssetId("dry-voice"))),
                emptyList(),
            )
        val shown = listOf(garage.bench, office.bench, dry)
        assertEquals(listOf(garage.bench), office.bench.beside(shown), "what has no room to hear is no choice")
        assertEquals(emptyList(), office.bench.beside(listOf(office.bench)))
    }

    @Test
    fun bothRoomsHaveTheSameTimeAndNobodySpeaksInThem() {
        val turns = (0L until 80_000L step 20L).map(Heard::at)
        assertEquals(
            setOf(2_000),
            turns
                .groupingBy { it }
                .eachCount()
                .values
                .toSet(),
        )
        assertEquals(39, turns.zipWithNext().count { (a, b) -> a != b }, "it changes every two seconds")
        assertEquals(Heard.HERE, turns.first())
        val mix = RoomOnly.mix()
        assertEquals(listOf(0, 100, 0), listOf(mix.voice, mix.room, mix.behind))
        val words =
            office.bench
                .page(5_000L, false, mix)
                .plain
                .map { it.text }
        assertEquals(listOf("A low even hum"), words)
    }

    @Test
    fun eachHalfGoesWithItsOwnFinger() {
        val reels = mutableListOf<Reel>()
        fingerScreen({
            val here = office.side("One", 8_000L)
            val there = garage.side("Two", 12_000L)
            if (reels.isEmpty()) reels += listOf(here.reel, there.reel)
            twoRooms(here, there, { null }, words = false, Modifier.fillMaxWidth().height(300.dp))
        }) {
            pull(150f)
            assertTrue(
                reels.first().placeMs in 8_500L..9_050L && reels.last().placeMs == 12_000L,
                "${reels.map { it.placeMs }}",
            )
            pull(330f)
            assertTrue(reels.last().placeMs in 12_500L..13_050L, "${reels.map { it.placeMs }}")
        }
    }

    /** 48 to the left is a second, less the way a finger needs before it counts as a pull. */
    private fun FingerScreen.pull(x: Float) {
        down(x, 150f)
        to(x - 24, 150f)
        to(x - 48, 150f)
        pause(320)
        to(x - 48, 150f)
        up(x - 48, 150f)
        pause(400)
    }
}
