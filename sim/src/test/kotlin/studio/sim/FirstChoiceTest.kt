package studio.sim

import org.junit.Test
import studio.engine.director.Pace
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seconds and places of a small, fixed episode.
internal class FirstChoiceTest {
    private val pack = LocalSimulation.mini.episodes.first()

    @Test
    fun theSameWayTakesTheSameTimeAndEveryMillisecondIsNamed() {
        val way = checkNotNull(firstChoice(pack))
        assertEquals(way, firstChoice(pack))
        assertEquals(way.ms, way.waits.sumOf { it.ms })
        assertEquals(way.waits.mapNotNull { it.seq }, (1..way.waits.count { it.seq != null }).toList())
        assertTrue(way.ms in 5_000..45_000, way.toString())
        assertTrue(way.ms > checkNotNull(firstChoice(pack, Pace.FAST)).ms)
    }

    /** The reader's own 24 letters a second, once for every line he waits behind, and the pauses of the profile. */
    @Test
    fun theTimeIsTheSumByHand() {
        val lines =
            listOf(
                "West Library",
                "alone on the closing shift",
                "A slip curls out of the return slot. The book cart is empty.",
                "Count the returns before midnight",
                "One missing title. The Record of Names.",
            )
        val scene = 300 + lines.sumOf { it.length } * 1_000L / 24 + 4_200
        near(scene, firstChoice(pack))
        // Without that question a message comes: a minute passes, Nell types, a hand opens it, three signs, a pause, one more.
        val minute = 901L
        val message = minute + 38 * 1_000L / 26 + 1_000 + 3 * 300 + 650 + minute + 49 * 1_000L / 26
        near(scene + message, firstChoice(pack.with(pack.ops - pack.ops.first { it is Op.Ask })))
    }

    private fun near(
        byHand: Long,
        way: Way?,
    ) = assertTrue(way != null && abs(way.ms - byHand) <= 50, "${way?.ms} and by hand $byHand")

    @Test
    fun aLineThatTakesTooLongIsNamedFirst() {
        val long = List(12) { "The rain goes on and nobody at the desk looks up for a while." }
        val slow = pack.with(pack.ops.map { if (it is Op.Narrate) Op.Narrate(long) else it })
        val way = checkNotNull(firstChoice(slow))
        assertTrue(way.ms > checkNotNull(firstChoice(pack)).ms)
        assertTrue("The rain goes on" in way.dearest.first().what, way.toString())
    }

    /** A writer who shortens the line that is named has to win the time that is named. */
    @Test
    fun aLongerLineMakesItselfDearerAndNoOther() {
        val way = checkNotNull(firstChoice(pack))
        for (line in listOf("alone on the closing shift", "A slip curls out of the return slot.")) {
            val slow = checkNotNull(firstChoice(pack.with(pack.ops.map { it.longer(line) })))
            val dearer = way.waits.zip(slow.waits).filter { (before, after) -> abs(after.ms - before.ms) > 10 }
            assertEquals(1, dearer.size, "$line made these dearer: $dearer")
            assertTrue(line in dearer.first().second.what)
            assertTrue(dearer.first().run { second.ms - first.ms } > 5_000)
            assertTrue(abs(slow.ms - way.ms - dearer.first().run { second.ms - first.ms }) <= 20)
        }
    }

    private fun Op.longer(line: String): Op {
        fun List<String>.longer() = map { if (line in it) it + " and on it goes".repeat(9) else it }
        return when (this) {
            is Op.Narrate -> Op.Narrate(beats.longer(), at, forwardedCount)
            is Op.Scene -> Op.Scene(place, beats.longer(), at)
            else -> this
        }
    }

    @Test
    fun anEpisodeThatAsksNothingHasNoFirstChoice() {
        assertNull(firstChoice(pack.with(pack.ops.takeWhile { it !is Op.Ask } + Op.Lock("Done", true))))
    }

    private fun EpisodePack.with(ops: List<Op>) =
        EpisodePack(header, ops, interactions, pages, pins, places, assets, direction)
}

/** The way to the first question, on the real session in virtual time. */
internal fun firstChoice(
    pack: EpisodePack,
    pace: Pace = Pace.NORMAL,
    title: TitlePack = LocalSimulation.mini.title,
): Way? = SessionClock(title, pack, pace = pace).use { EpisodeWalk(it).ways() }?.first
