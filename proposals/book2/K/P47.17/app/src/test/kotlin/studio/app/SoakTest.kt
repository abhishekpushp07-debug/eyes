package studio.app

import com.sun.management.UnixOperatingSystemMXBean
import java.lang.management.ManagementFactory
import java.lang.ref.Reference
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.Test

internal enum class Watched { SESSION, SCREEN_HOLDER, BITMAP, PLAYER, STORE, RECORDER, STREAM, CALLBACK }

internal interface SeasonUi {
    fun playEpisode(season: Int, episode: Int, watch: (Watched, Any) -> Unit)
    fun switchLanguage()
    fun changeTier()
    fun resetStory()
}

internal data class SoakSample(
    val heapBytes: Long,
    val liveThreads: Int,
    val handles: Long,
    val watched: Int,
    val survivors: Int,
) {
    init {
        require(heapBytes >= 0 && liveThreads > 0 && handles >= 0)
    }

    fun checkAgainst(first: SoakSample) {
        check(abs(heapBytes - first.heapBytes) <= 5_000_000L && liveThreads == first.liveThreads &&
            handles == first.handles) { "First season $first, current season $this" }
    }
}

private fun sampleJvm(watched: Int, survivors: Int): SoakSample {
    val os = ManagementFactory.getOperatingSystemMXBean() as? UnixOperatingSystemMXBean
        ?: error("Open handle counter unavailable")
    return SoakSample(
        ManagementFactory.getMemoryMXBean().heapMemoryUsage.used,
        ManagementFactory.getThreadMXBean().threadCount,
        os.openFileDescriptorCount,
        watched,
        survivors,
    )
}

// Keep episode locals off the collection stack. A reset must never hide survivors from a finished season.
private fun playSeason(ui: SeasonUi, season: Int): List<Pair<Watched, WeakReference<Any>>> {
    val tracked = mutableListOf<Pair<Watched, WeakReference<Any>>>()
    for (episode in 1..6) {
        val start = tracked.size
        var sink: MutableList<Pair<Watched, WeakReference<Any>>>? = tracked
        try {
            ui.playEpisode(season, episode) { kind, value ->
                checkNotNull(sink) { "Season $season episode $episode watch closed" }.add(kind to WeakReference(value))
            }
        } finally {
            sink = null
        }
        val current = tracked.subList(start, tracked.size)
        for (kind in Watched.entries) {
            check(current.any { it.first == kind }) { "Season $season episode $episode missing $kind" }
        }
        if (episode == 3) {
            ui.switchLanguage()
            ui.changeTier()
        }
    }
    return tracked
}

internal fun runSoak(ui: SeasonUi, sample: (Int, Int) -> SoakSample = ::sampleJvm): List<SoakSample> {
    sampleJvm(0, 0)
    val readings = mutableListOf<SoakSample>()
    for (season in 1..3) {
        if (season > 1) ui.resetStory()
        val tracked = playSeason(ui, season)
        val sentinel = WeakReference(Any())
        System.gc()
        check(sentinel.refersTo(null)) { "Season $season collection unconfirmed" }
        val retained = tracked.filterNot { it.second.refersTo(null) }.map { it.first }
        check(retained.isEmpty()) { "Season $season retained $retained" }
        val reading = sample(tracked.size, retained.size)
        Reference.reachabilityFence(ui)
        readings.add(reading)
        reading.checkAgainst(readings.first())
    }
    return readings
}

class SoakTest {
    private class Recorder(val stream: Any, val readPrimary: () -> Any)

    private class Fixture(
        val retain: Watched? = null,
        val omit: Watched? = null,
        val retainSeason: Int = 1,
        val omitEpisode: Int? = null,
    ) : SeasonUi {
        val actions = mutableListOf<String>()
        var held: Any? = null

        override fun playEpisode(season: Int, episode: Int, watch: (Watched, Any) -> Unit) {
            actions.add("$season.$episode")
            val store = Any()
            val recorder = Recorder(Any()) { store }
            for (kind in Watched.entries) {
                val value = when (kind) {
                    Watched.STORE -> store
                    Watched.RECORDER -> recorder
                    Watched.STREAM -> recorder.stream
                    Watched.CALLBACK -> recorder.readPrimary
                    else -> Any()
                }
                if (kind != omit || (omitEpisode != null && episode != omitEpisode)) watch(kind, value)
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
        for (reading in readings) {
            assertEquals(48, reading.watched)
            assertEquals(0, reading.survivors)
        }
        val expected = (1..3).joinToString(" reset ") { s ->
            "$s.1 $s.2 $s.3 language tier $s.4 $s.5 $s.6"
        }
        assertEquals(expected, ui.actions.joinToString(" "))
        readings.forEachIndexed { index, reading -> println("Synthetic season ${index + 1} $reading") }
    }

    @Test fun retainedFirstEpisodeObjectsFailBeforeReset() {
        for (kind in Watched.entries) {
            val ui = Fixture(retain = kind)
            val failure = assertFailsWith<IllegalStateException> {
                runSoak(ui) { _, _ -> error("Sampled a contaminated season") }
            }
            val expected = when (kind) {
                Watched.RECORDER -> "[STORE, RECORDER, STREAM, CALLBACK]"
                Watched.CALLBACK -> "[STORE, CALLBACK]"
                else -> "[$kind]"
            }
            assertEquals("Season 1 retained $expected", failure.message)
            assertEquals("1.6", ui.actions.last())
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
            assertEquals("Season 1 episode 1 missing $kind", failure.message)
        }
    }

    @Test fun laterWatchesCannotCoverAMissingFirstRecorder() {
        val ui = Fixture(retain = Watched.RECORDER, omit = Watched.RECORDER, omitEpisode = 1)
        val failure = assertFailsWith<IllegalStateException> { runSoak(ui) }
        assertEquals("Season 1 episode 1 missing RECORDER", failure.message)
        assertEquals(listOf("1.1"), ui.actions)
    }

    @Test fun oldWatchCannotSubstituteForTheCurrentRecorder() {
        val ui = Fixture(omit = Watched.RECORDER, omitEpisode = 2)
        val host = object : SeasonUi by ui {
            lateinit var old: (Watched, Any) -> Unit

            override fun playEpisode(season: Int, episode: Int, watch: (Watched, Any) -> Unit) {
                ui.playEpisode(season, episode, watch)
                if (episode == 1) old = watch
                if (episode == 2) {
                    ui.held = Recorder(Any()) { Any() }
                    old(Watched.RECORDER, Any())
                }
            }
        }
        val failure = assertFailsWith<IllegalStateException> { runSoak(host) }
        assertEquals("Season 1 episode 1 watch closed", failure.message)
        assertEquals(listOf("1.1", "1.2"), ui.actions)
    }

    @Test fun thrownEpisodeRetiresItsWatch() {
        val host = object : SeasonUi by Fixture() {
            lateinit var saved: (Watched, Any) -> Unit

            override fun playEpisode(season: Int, episode: Int, watch: (Watched, Any) -> Unit) {
                saved = watch
                error("Interrupted")
            }
        }
        assertEquals("Interrupted", assertFailsWith<IllegalStateException> { runSoak(host) }.message)
        val failure = assertFailsWith<IllegalStateException> { host.saved(Watched.RECORDER, Any()) }
        assertEquals("Season 1 episode 1 watch closed", failure.message)
    }

    @Test fun compareBothDirectionsAndExactCounts() {
        val first = SoakSample(10_000_000, 3, 7, 48, 0)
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
