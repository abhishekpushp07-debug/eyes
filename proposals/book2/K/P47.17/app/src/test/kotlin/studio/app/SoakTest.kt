package studio.app

import com.sun.management.UnixOperatingSystemMXBean
import java.lang.management.ManagementFactory
import java.lang.ref.Reference
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.Test

internal enum class Watched { SESSION, SCREEN_HOLDER, BITMAP, PLAYER }

internal interface SeasonUi {
    fun playEpisode(season: Int, episode: Int, watch: (Watched, Any) -> Unit)
    fun switchLanguage()
    fun changeTier()
    fun resetStory()
}

internal data class SoakSample(val heapBytes: Long, val liveThreads: Int, val handles: Long) {
    init {
        require(heapBytes >= 0 && liveThreads > 0 && handles >= 0)
    }

    fun checkAgainst(first: SoakSample) {
        check(abs(heapBytes - first.heapBytes) <= 5_000_000L && liveThreads == first.liveThreads &&
            handles == first.handles) { "First season $first, current season $this" }
    }
}

private fun sampleJvm(): SoakSample {
    val os = ManagementFactory.getOperatingSystemMXBean() as? UnixOperatingSystemMXBean
        ?: error("Open handle counter unavailable")
    return SoakSample(
        ManagementFactory.getMemoryMXBean().heapMemoryUsage.used,
        ManagementFactory.getThreadMXBean().threadCount,
        os.openFileDescriptorCount,
    )
}

// Keep episode locals off the collection stack. A reset must never hide survivors from a finished season.
private fun playSeason(ui: SeasonUi, season: Int): List<Pair<Watched, WeakReference<Any>>> {
    val tracked = mutableListOf<Pair<Watched, WeakReference<Any>>>()
    for (episode in 1..6) {
        ui.playEpisode(season, episode) { kind, value -> tracked.add(kind to WeakReference(value)) }
        if (episode == 3) {
            ui.switchLanguage()
            ui.changeTier()
        }
    }
    for (kind in Watched.entries) {
        check(tracked.any { it.first == kind }) { "Season $season missing $kind" }
    }
    return tracked
}

internal fun runSoak(ui: SeasonUi): List<SoakSample> {
    sampleJvm()
    val readings = mutableListOf<SoakSample>()
    for (season in 1..3) {
        if (season > 1) ui.resetStory()
        val tracked = playSeason(ui, season)
        val sentinel = WeakReference(Any())
        System.gc()
        check(sentinel.refersTo(null)) { "Season $season collection unconfirmed" }
        val reading = sampleJvm()
        val retained = tracked.filterNot { it.second.refersTo(null) }.map { it.first }
        Reference.reachabilityFence(ui)
        check(retained.isEmpty()) { "Season $season retained $retained" }
        readings.add(reading)
        reading.checkAgainst(readings.first())
    }
    return readings
}

class SoakTest {
    private class Fixture(
        val retain: Watched? = null,
        val omit: Watched? = null,
        val retainSeason: Int = 1,
    ) : SeasonUi {
        val actions = mutableListOf<String>()
        var held: Any? = null

        override fun playEpisode(season: Int, episode: Int, watch: (Watched, Any) -> Unit) {
            actions.add("$season.$episode")
            for (kind in Watched.entries) {
                if (kind == omit) continue
                val value = Any()
                watch(kind, value)
                if (kind == retain && episode == 1 && season == retainSeason) held = value
            }
        }

        override fun switchLanguage() {
            actions.add("language")
        }

        override fun changeTier() {
            actions.add("tier")
        }

        override fun resetStory() {
            actions.add("reset")
            held = null
        }
    }

    @Test fun oneProcessThreeSeasonsWithTwoResets() {
        val ui = Fixture()
        val readings = runSoak(ui)
        assertEquals(3, readings.size)
        val expected = (1..3).joinToString(" reset ") { s ->
            "$s.1 $s.2 $s.3 language tier $s.4 $s.5 $s.6"
        }
        assertEquals(expected, ui.actions.joinToString(" "))
        readings.forEachIndexed { index, reading -> println("Synthetic season ${index + 1} $reading") }
    }

    @Test fun retainedFirstEpisodeObjectsFailBeforeReset() {
        for (kind in Watched.entries) {
            val ui = Fixture(retain = kind)
            val failure = assertFailsWith<IllegalStateException> { runSoak(ui) }
            assertEquals("Season 1 retained [$kind]", failure.message)
        }
    }

    @Test fun finalSeasonReferencesStayObservable() {
        val failure = assertFailsWith<IllegalStateException> {
            runSoak(Fixture(retain = Watched.PLAYER, retainSeason = 3))
        }
        assertEquals("Season 3 retained [PLAYER]", failure.message)
    }

    @Test fun rejectMissingWatches() {
        for (kind in Watched.entries) {
            val failure = assertFailsWith<IllegalStateException> { runSoak(Fixture(omit = kind)) }
            assertEquals("Season 1 missing $kind", failure.message)
        }
    }

    @Test fun compareBothDirectionsAndExactCounts() {
        val first = SoakSample(10_000_000, 3, 7)
        for (sign in listOf(-1, 1)) {
            first.copy(heapBytes = first.heapBytes + sign * 5_000_000).checkAgainst(first)
            for (bad in listOf(
                first.copy(heapBytes = first.heapBytes + sign * 5_000_001),
                first.copy(liveThreads = first.liveThreads + sign),
                first.copy(handles = first.handles + sign),
            )) {
                assertFailsWith<IllegalStateException> { bad.checkAgainst(first) }
            }
        }
    }
}
