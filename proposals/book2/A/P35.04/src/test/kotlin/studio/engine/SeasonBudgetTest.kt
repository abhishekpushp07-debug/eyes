package studio.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.session.SeasonBudget
import studio.engine.session.SeasonBudget.Result

class SeasonBudgetTest {
    // Synthetic codec only. Length prefixes deliberately sit outside the recorded field spans.
    private class Fixture : ByteArrayOutputStream() {
        fun field(bytes: ByteArray): IntRange {
            write(ByteBuffer.allocate(4).putInt(bytes.size).array())
            val start = size()
            write(bytes)
            return start until size()
        }

        fun result(replay: Int, facts: String = "ø"): Result {
            val start = size()
            val carry = field(byteArrayOf())
            val fact = field(facts.encodeToByteArray())
            val record = field(ByteArray(replay))
            val stats = field(byteArrayOf(1))
            return Result(start until size(), carry, fact, record, stats)
        }
    }

    private fun episode(size: Int, facts: String = "ø") = with(Fixture()) {
        val result = result(size - 19, facts)
        SeasonBudget.episode(toByteArray(), result)
    }

    private class Checkpoint(size: Int, replay: Int = 25) {
        val data = Fixture()
        val metadata = data.field(byteArrayOf(6))
        val state = data.field(byteArrayOf(1, 2))
        val results = List(5) { data.result(if (it == 2) replay else 25) }
        val active = data.field(ByteArray(size - data.size() - 4))
        val bytes = data.toByteArray()

        fun measure(finished: List<Result> = results, current: IntRange = active) =
            SeasonBudget.save(bytes, metadata, state, finished, current)
    }

    @Test fun usesEncodedBytesIncludingFramingAndAllFourFields() {
        val report = episode(120)
        assertEquals(120, report.bytes)
        assertEquals(
            mapOf("carryDelta" to 0, "facts" to 2, "replayRecord" to 101, "statistics" to 1, "framing" to 16),
            report.parts,
        )
        assertEquals(122, episode(120, "🟦").bytes)
    }

    @Test fun resultStrictlyBelowSixKiB() {
        for (bytes in 6143..6145) {
            val report = episode(bytes)
            assertEquals(bytes, report.bytes)
            assertEquals(bytes < 6144, report.violations().isEmpty())
        }
    }

    @Test fun saveStrictlyBelowFortyEightKiBIncludesActiveAndFraming() {
        for (bytes in 49151..49153) {
            val report = Checkpoint(bytes).measure()
            assertEquals(bytes, report.bytes)
            assertEquals(bytes, report.parts.values.sum())
            assertEquals(12, report.parts.getValue("framing"))
            assertEquals(bytes < 49152, report.violations().isEmpty())
        }
    }

    @Test fun reportsSmallGrowingPartEvenWhenReplayIsLarger() {
        val previous = episode(6143)
        val message = episode(6143, "øx").violations(previous).single()
        assertTrue(message, "facts=3 (+1)" in message && "replayRecord=6124," in message)
    }

    @Test fun checksEveryFinishedEpisodeEvenWhenTheSaveFits() {
        val previous = Checkpoint(8192).measure()
        val message = Checkpoint(8192, replay = 6125).measure().violations(previous).single()
        assertTrue(message, message.startsWith("episode 3 ") && "replayRecord=6125 (+6100)" in message)
        val both = Checkpoint(49152, replay = 6125).measure().violations(previous)
        assertEquals(2, both.size)
        assertTrue(both.last(), "episode 3=6144 (+6100)" in both.last() && "inProgress=" in both.last())
    }

    @Test fun callerCannotHideOversizedResultsOrRewriteBreakdowns() {
        val report = Checkpoint(8192, replay = 6125).measure()
        val before = report.violations().single()
        assertThrows(UnsupportedOperationException::class.java) {
            (report.finished as MutableList).clear()
        }
        assertThrows(UnsupportedOperationException::class.java) {
            (report.finished[2].parts as MutableMap).clear()
        }
        assertEquals(before, report.violations().single())
    }

    @Test fun sixSyntheticResultsAndTheCheckpointAreMeasuredSeparately() {
        val checkpoint = Checkpoint(8192).measure()
        val results = checkpoint.finished + episode(6143)
        assertEquals(listOf(44, 44, 44, 44, 44, 6143), results.map { it.bytes })
        assertTrue(results.all { it.violations().isEmpty() })
        assertTrue(checkpoint.violations().isEmpty())
    }

    @Test fun refusesMissingDuplicatedOverlappingAndOutOfRangeSpans() {
        val c = Checkpoint(8192)
        val r = c.results.first()
        fun invalid(block: () -> Unit) = assertThrows(IllegalArgumentException::class.java) { block() }
        invalid { c.measure(c.results.drop(1)) }
        invalid { c.measure(c.results + r) }
        invalid { c.measure(c.results.dropLast(1) + r) }
        invalid { c.measure(listOf(r.copy(facts = r.statistics)) + c.results.drop(1)) }
        invalid { c.measure(listOf(r.copy(facts = c.metadata)) + c.results.drop(1)) }
        invalid { c.measure(current = c.active.first..Int.MAX_VALUE) }
        invalid { c.measure(current = IntRange.EMPTY) }
        invalid { SeasonBudget.episode(c.bytes, r) }
    }

    @Test fun loadDecodesOnlyMetadataAndSeasonUntilEachThreadsFirstOpen() {
        val c = Checkpoint(49151)
        val events = mutableListOf<String>()
        fun load() = SeasonBudget.Loaded(
            decodeMetadata = {
                events.add("metadata")
                c.bytes[c.metadata.first].toInt()
            },
            decodeSeason = {
                events.add("season")
                c.bytes.slice(c.state)
            },
            rebuild = { season, thread: Int ->
                events.add("thread $thread")
                season + thread.toByte()
            },
        )
        val first = load()
        assertEquals(6, first.metadata)
        assertEquals(listOf<Byte>(1, 2), first.season)
        assertEquals(listOf("metadata", "season"), events)
        val a = first.open(3)
        assertEquals(listOf<Byte>(1, 2, 3), a)
        assertEquals(listOf<Byte>(1, 2, 4), first.open(4))
        assertSame(a, first.open(3))
        assertEquals(listOf("metadata", "season", "thread 3", "thread 4"), events)
        events.clear()
        load().open(3)
        assertEquals(listOf("metadata", "season", "thread 3"), events)
    }

    @Test fun failedFirstOpenCanBeRetriedWithoutPoisoningOtherThreads() {
        var attempts = 0
        val loaded = SeasonBudget.Loaded({ Unit }, { Unit }) { _, key: Int ->
            if (key == 1 && ++attempts == 1) error("interrupted")
            listOf(key)
        }
        val other = loaded.open(2)
        assertThrows(IllegalStateException::class.java) { loaded.open(1) }
        assertEquals(listOf(1), loaded.open(1))
        assertEquals(listOf(1), loaded.open(1))
        assertSame(other, loaded.open(2))
        assertEquals(2, attempts)
    }
}
