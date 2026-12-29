package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties.LiveRegion
import androidx.compose.ui.semantics.SemanticsProperties.Selected
import androidx.compose.ui.semantics.SemanticsProperties.StateDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundLayer
import studio.script.model.story.SoundMark
import studio.surfaces.SpokenScreen
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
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
                .page(5_000L, mix)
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

    /** Time runs to the right in every language, so the two pictures meet at the line and everything leans on it. */
    @Test
    fun thisRecordingLiesOnTheLeftAlsoWhereTheAppIsWrittenFromTheRight() {
        for (way in LayoutDirection.entries) {
            spokenScreen({
                val here = office.side("One", 8_000L)
                val there = garage.side("Two", 12_000L)
                CompositionLocalProvider(LocalLayoutDirection provides way) {
                    val size = Modifier.width(360.dp).height(300.dp)
                    benchWords { Box { twoRooms(here, there, { null }, words = true, size) } }
                }
            }) {
                val seam = bounds("One") { it.description }.right
                assertEquals(seam, bounds("Two") { it.description }.left, "$way: the pictures touch")
                assertEquals(180f, bounds("One") { it.description }.width)
                val places = nodes().mapNotNull { it.config.getOrNull(StateDescription) }
                assertEquals(listOf("Second 8", "Second 12"), places)
                for ((left, right) in listOf("One" to "Two", "A low even hum" to "A higher hum, a little rough")) {
                    assertEquals(12f, seam - bounds(left) { it.label }.right, 1f, "$way: $left")
                    assertEquals(12f, bounds(right) { it.label }.left - seam, 1f, "$way: $right")
                }
                assertEquals(0, nodes().count { "talks" in it.label }, "nobody speaks in a room")
            }
        }
    }

    /** This one ends at the seam and the other begins there. Drawn away from it, there would be nothing to compare. */
    @Test
    fun bothHumsReachTheSeam() {
        val ink = Ink()
        spokenScreen({
            val here = office.side("One", office.bench.lengthMs)
            val there = garage.side("Two", 0L)
            val size = Modifier.width(360.dp).height(300.dp)
            benchWords { Box { twoRooms(here, there, { null }, words = false, size.then(ink.taken)) } }
        }) {
            nodes()
            val (left, right) =
                listOf(listOf(20, 178, 179), listOf(180, 181, 340)).map { half ->
                    half.map { x -> ink.runs(x, 60 until 280) }.distinct().single()
                }
            assertTrue(left.isNotEmpty() && right.isNotEmpty() && left != right, "$left $right")
        }
    }

    @Test
    fun theRoomThatIsNotHeardGrowsFaint() {
        val clear =
            listOf(null, Heard.HERE, Heard.OTHER).map { heard ->
                val ink = Ink()
                spokenScreen({
                    val size = Modifier.width(360.dp).height(300.dp)
                    val (here, there) = office.side("One", 8_000L) to garage.side("Two", 12_000L)
                    benchWords { Box { twoRooms(here, there, { heard }, words = false, size.then(ink.taken)) } }
                }) { nodes() }
                listOf(100, 260).map { x -> ink.clear(x, 60 until 280) }
            }
        val (both, here, other) = clear
        assertEquals(both, listOf(here.first(), other.last()), "what is heard stays as it was")
        assertTrue(here.last() < both.last() * 0.7f && other.first() < both.first() * 0.7f, "$clear")
    }

    @Test
    fun aRoomThatChangesIsDescribedAsItIsUnderTheLine() {
        val quiet = SoundMark("first", 0L, 9_000L, "Quiet", 2)
        val loud = SoundMark("then", 9_000L, 20_000L, "A pump runs", 2)
        val remark = SoundMark("remark", 0L, 20_000L, "Somebody laughs")
        val bench = with(office.bench) { SoundBench(note, file, lengthMs, layers, listOf(quiet, loud, remark)) }
        lateinit var reel: Reel
        spokenScreen({
            val picture = office.side("One", 8_000L)
            val here = remember { RoomSide("One", bench, picture.scene, picture.reel) }.also { reel = it.reel }
            benchWords { twoRooms(here, null, { null }, words = true, Modifier.fillMaxWidth().height(300.dp)) }
        }) {
            val both = listOf("Quiet", "A pump runs")
            assertEquals(listOf("Quiet"), nodes().map { it.label }.filter { it in both })
            reel.move(10_000L)
            assertEquals(listOf("A pump runs"), nodes().map { it.label }.filter { it in both })
            assertEquals(1, nodes().count { it.label == "Pick another recording" })
        }
    }

    /** Somebody laughs at 9.5 s and the pump begins at 9.8. Here only the pump is told, so only it stops a swipe. */
    @Test
    fun aSwipeInARoomStopsWhereItsOwnWordsChangeAndSaysThemUnlessTheRoomIsHeard() {
        val quiet = SoundMark("first", 0L, 9_800L, "Quiet", 2)
        val loud = SoundMark("then", 9_800L, 20_000L, "A pump runs", 2)
        val laugh = SoundMark("laugh", 9_500L, 9_700L, "Somebody laughs")
        val bench = with(office.bench) { SoundBench(note, file, lengthMs, layers, listOf(quiet, loud, laugh)) }
        for (heard in listOf(null, Heard.HERE)) {
            lateinit var reel: Reel
            spokenScreen({
                val picture = office.side("One", 9_000L)
                val here = remember { RoomSide("One", bench, picture.scene, picture.reel) }.also { reel = it.reel }
                benchWords { twoRooms(here, null, { heard }, words = true, Modifier.fillMaxWidth().height(300.dp)) }
            }) {
                swipe("One", up = true)
                assertEquals(9_800L, reel.placeMs)
                val told = nodes().single { it.label == "A pump runs" }.config.getOrNull(LiveRegion)
                assertEquals(LiveRegionMode.Polite.takeIf { heard == null }, told)
            }
        }
    }

    @Test
    fun wordsStandThereOnlyWhenTheyAreWanted() =
        spokenScreen({
            val here = office.side("One", 8_000L)
            benchWords { twoRooms(here, null, { null }, words = false, Modifier.fillMaxWidth().height(300.dp)) }
        }) { assertEquals(0, nodes().count { it.label == "A low even hum" }) }

    @Test
    fun eachNameChoosesItsOwnRecordingAndSaysWhatBecameOfIt() {
        var chosen by mutableStateOf<Int?>(null)
        val names = persistentListOf(RoomChoice("One"), RoomChoice("Two", wrong = true))
        spokenScreen({ benchWords { roomNames(names, chosen, { chosen = it }) } }) {
            fun states() = nodes().filter { it.clickable }.map { it.config.getOrNull(Selected) }
            assertEquals(listOf<Boolean?>(false, false), states())
            pick("Two")
            assertEquals(1, chosen)
            assertEquals(listOf<Boolean?>(false, true), states())
            assertEquals(listOf("Already tried"), nodes().mapNotNull { it.config.getOrNull(StateDescription) })
            pick("One")
            assertEquals(0, chosen)
        }
    }

    @Test
    fun aSingleNameIsNoChoiceOnceItLiesThere() {
        val name = persistentListOf(RoomChoice("One"))
        for ((chosen, shown) in listOf(null to 1, 0 to 0)) {
            spokenScreen({ benchWords { roomNames(name, chosen, {}) } }) {
                assertEquals(shown, nodes().count { it.clickable })
            }
        }
    }

    @Test
    fun theKeyStopsWhatItHasStarted() {
        var plays by mutableStateOf(false)
        spokenScreen({ benchWords { turnKey(plays, { plays = !plays }) } }) {
            pick("Hear them in turn")
            pick("Stop")
            assertEquals(false, plays)
        }
    }

    private fun SpokenScreen.bounds(
        words: String,
        said: (SemanticsNode) -> String,
    ) = nodes().single { said(it) == words }.boundsInRoot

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
