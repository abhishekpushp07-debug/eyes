package studio.media

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import studio.media.audio.AudioBudget
import studio.media.audio.BudgetPlayers
import studio.media.audio.CueAsset
import studio.media.audio.CueIssue
import studio.media.audio.StreamBus
import studio.media.audio.VisibleAudio
import studio.platform.device.DeviceTier
import studio.platform.memory.MemoryBudget
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.platform.memory.PressureLevel

internal class AudioBudgetTest {
    private fun cue(id: String, bytes: Long = 100_000L) = CueAsset(id, id, bytes)

    private class Fake(tier: DeviceTier = DeviceTier.Lite) {
        var time = 0L
        var created = 0
        var peak = 0L
        var resident = 0L
        var failed: String? = null
        var ready = true
        val loads = mutableListOf<String>()
        val live = mutableSetOf<String>()
        val closed = mutableListOf<String>()
        val completions = mutableListOf<() -> Unit>()
        val issues = mutableListOf<Pair<CueIssue, String>>()
        val memory = MemoryBudget(tier)
        val budget = AudioBudget(tier, memory, { time }, { Engine() }) { issue, id -> issues.add(issue to id) }

        private fun handle(key: String, bytes: Long = 0L): AutoCloseable {
            check(live.add(key))
            resident += bytes
            peak = maxOf(peak, resident)
            check(resident <= 6_000_000L)
            return AutoCloseable {
                check(live.remove(key))
                closed += key
                resident -= bytes
            }
        }

        private inner class Engine : BudgetPlayers {
            private val pool = handle("pool").also { created++ }
            override fun load(title: String, cue: CueAsset): AutoCloseable? {
                assertEquals(resident + cue.decodedBytes, budget.bytes())
                loads += cue.id
                if (cue.id == failed) return null
                return handle("$title/${cue.id}", cue.decodedBytes)
            }

            override fun play(sample: AutoCloseable, finished: () -> Unit): AutoCloseable? {
                if (!ready) return null
                completions += finished
                return handle("player${completions.size}")
            }

            override fun stream(title: String, bus: StreamBus, id: String) = handle("$title/$bus/$id")
            override fun close() = pool.close()
        }
    }

    @Test
    fun firstVisitLoadsOnlyThatAppAndNeverQueuesAnEarlyCue() = with(Fake()) {
        val a = VisibleAudio("t", "a", listOf(cue("x"), cue("x")))
        val b = VisibleAudio("t", "b", listOf(cue("y")))
        assertEquals(0, created)
        assertFalse(budget.play(a, "x"))
        budget.open(a)
        budget.open(a)
        assertEquals(listOf("x"), loads)
        ready = false
        assertFalse(budget.play(a, "x"))
        ready = true
        assertTrue(completions.isEmpty())
        budget.open(b)
        assertEquals(listOf("x", "y"), loads)
        assertFalse(budget.play(a, "x"))
        assertFalse(budget.play(b, "x"))
        assertTrue(budget.play(b, "y"))
    }

    @Test
    fun revisitResetsExpiryAndSharedVisibleCueSurvives() = with(Fake()) {
        val a = VisibleAudio("t", "a", listOf(cue("x"), cue("s")))
        val b = VisibleAudio("t", "b", listOf(cue("s")))
        budget.open(a)
        time = 800_000L
        budget.open(b)
        time += 599_999L
        budget.expire()
        budget.open(a)
        budget.open(b)
        time += 599_999L
        budget.expire()
        assertEquals(2, loads.size)
        assertEquals(200_000L, resident)
        time++
        budget.expire()
        assertEquals(setOf("pool", "t/s"), live)
        budget.open(a)
        assertEquals(listOf("x", "s", "x"), loads)
    }

    @Test
    fun changedOrRemovedCueStopsBeforeItsSampleCloses() = with(Fake()) {
        val a = VisibleAudio("t", "a", listOf(cue("x"), cue("y")))
        val b = VisibleAudio("t", "a", listOf(cue("x", 20)))
        budget.open(a)
        assertTrue(budget.play(a, "x"))
        assertTrue(budget.play(a, "y"))
        budget.open(b)
        budget.trim(0)
        assertEquals(listOf("player1", "player2", "t/x", "t/y"), closed)
        assertEquals(listOf("x", "y", "x"), loads)
        assertEquals(20L, resident)
        assertFalse(budget.play(b, "y"))
        assertTrue(budget.play(b, "x"))
    }

    @Test
    fun stressTrafficAndMultipleTitlesStayWithinBothCaps() {
        for (tier in DeviceTier.entries) with(Fake(tier)) {
            val cues = List(15) { cue("c$it") }
            repeat(5_000) { i ->
                val app = i % 40
                budget.open(VisibleAudio("a", "$app", listOf(cues[app % cues.size])))
                assertEquals(resident, budget.bytes())
            }
            assertEquals(15, loads.size)
            for (id in 1..5) budget.open(VisibleAudio("$id", "a", cues))
            assertEquals(6_000_000L, peak)
            assertEquals(peak, memory.peakBytes)
            assertEquals(peak, resident)
            memory.onPressure(PressureLevel.CRITICAL)
            assertEquals(1_500_000L, memory.check().remainingBytes)
            assertTrue(live.filter { it != "pool" }.all { it.startsWith("5/") })
            budget.background()
            assertEquals(0L, memory.check().remainingBytes)
            assertTrue(live.isEmpty())
        }
    }

    @Test
    fun malformedCostsOverflowAndFailedLoadCannotConsumeTheNextSlot() = with(Fake()) {
        failed = "bad"
        val cues = listOf(cue("zero", 0), cue("huge", Long.MAX_VALUE), cue("bad", 1_500_000),
            cue("fit", 1_500_000), cue("over", 1))
        budget.open(VisibleAudio("t", "a", cues))
        assertEquals(listOf("bad", "fit"), loads)
        assertEquals(listOf("zero", "huge", "bad", "over"), issues.map { it.second })
        assertEquals(CueIssue.LOAD_FAILED, issues[2].first)
        assertEquals(1_500_000L, budget.bytes())
        budget.open(VisibleAudio("t", "b", listOf(cue("small", 1))))
        assertEquals(1L, resident)
    }

    @Test
    fun tierSlotsReturnOnceAndStaleCompletionsCannotCloseNewPlayers() {
        for (tier in DeviceTier.entries) with(Fake(tier)) {
            val count = if (tier == DeviceTier.Lite) 4 else 6
            val screen = VisibleAudio("t", "a", List(7) { cue("$it") })
            budget.open(screen)
            repeat(count) { assertTrue(budget.play(screen, "$it")) }
            assertFalse(budget.play(screen, "6"))
            completions[0]()
            assertTrue(budget.play(screen, "6"))
            completions[0]()
            assertFalse(budget.play(screen, "0"))
            budget.background()
            budget.open(screen)
            assertTrue(budget.play(screen, "0"))
            completions[1]()
            assertEquals(1, live.count { it.startsWith("player") })
        }
    }

    @Test
    fun backgroundClosesStreamsSamplesAndVoicesThenOnlyVisibleScreenReturns() = with(Fake()) {
        val a = VisibleAudio("t", "a", listOf(cue("x")), "bed", "speech")
        val b = VisibleAudio("t", "b", listOf(cue("y")), "air")
        budget.open(a)
        assertTrue(budget.play(a, "x"))
        assertEquals(setOf("pool", "t/x", "player1", "t/BED/bed", "t/VOICE/speech"), live)
        assertEquals(100_000L, budget.bytes())
        budget.background()
        budget.background()
        assertTrue(live.isEmpty())
        assertFalse(budget.play(a, "x"))
        budget.open(b)
        assertEquals(2, created)
        assertEquals(setOf("pool", "t/y", "t/BED/air"), live)
        assertEquals(listOf("x", "y"), loads)
    }

    @Test
    fun hardCeilingDenialSkipsLoadUntilAnotherOpen() = with(Fake()) {
        var pinned = memory.hardBytes - 99_999
        memory.register(object : Pool {
            override val name = PoolKind.DECODED_PACKS.id
            override fun bytes() = pinned
            override fun trim(toBytes: Long) = Unit
        })
        val screen = VisibleAudio("t", "a", listOf(cue("x")))
        budget.open(screen)
        assertTrue(loads.isEmpty())
        assertEquals(0L, budget.bytes())
        pinned--
        budget.open(screen)
        assertEquals(listOf("x"), loads)
        assertEquals(memory.hardBytes, memory.check().remainingBytes)
    }
}
