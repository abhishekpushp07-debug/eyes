package studio.media

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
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
        var voiceHeld = false
        var voiceRequests = 0
        var lastLoad: Pair<CueAsset, AutoCloseable>? = null
        var lastPlay: AutoCloseable? = null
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
                return handle("$title/${cue.id}", cue.decodedBytes).also { lastLoad = cue to it }
            }

            override fun play(sample: AutoCloseable, finished: () -> Unit): AutoCloseable? {
                if (!ready) return null
                lastPlay = sample
                completions += finished
                return handle("player${completions.size}")
            }

            override fun stream(title: String, bus: StreamBus, id: String): AutoCloseable? {
                if (bus == StreamBus.VOICE) {
                    voiceRequests++
                    if (voiceHeld) return null
                }
                return handle("$title/$bus/$id")
            }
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

    @Test
    fun expiryRecordsTheLastPeakBeforeDroppingColdCues() = crossing(background = false)

    @Test
    fun backgroundRecordsTheLastPeakBeforeRefundingEveryCue() = crossing(background = true)

    private fun crossing(background: Boolean) {
        for (extra in 0L..1L) with(Fake()) {
            var pinned = memory.hardBytes - 10
            memory.register(object : Pool {
                override val name = PoolKind.DECODED_PACKS.id
                override fun bytes() = pinned
                override fun trim(toBytes: Long) = Unit
            })
            budget.open(VisibleAudio("t", "a", listOf(cue("cold", 8))))
            budget.open(VisibleAudio("t", "b", listOf(cue("visible", 2))))
            assertEquals(10L, resident)
            pinned += extra // Another pool changes between the last admission and this disposal.
            time = 600_000L
            if (background) budget.background() else budget.expire()
            val action = memory.check()
            assertEquals(memory.hardBytes + extra, memory.peakBytes)
            assertEquals(extra == 1L, action.dropBackdrops)
            assertEquals(extra == 1L, action.requestStills)
            assertEquals(0L, action.overHardByBytes)
            assertEquals(if (background) 0L else 2L, resident)
            assertEquals(pinned + resident, action.remainingBytes)
            assertFalse(memory.check().requestStills)
            budget.background()
            assertTrue(live.isEmpty())
        }
    }

    @Test
    fun aVisitAtTheDeadlineReloadsTheExpiredSample() = with(Fake()) {
        val a = VisibleAudio("t", "a", listOf(cue("x")))
        budget.open(a)
        budget.open(VisibleAudio("t", "b", emptyList()))
        time = 600_000L
        budget.open(a)
        assertEquals(listOf("t/x"), closed)
        assertEquals(listOf("x", "x"), loads)
        assertTrue(budget.play(a, "x"))
        budget.background()
        assertTrue(live.isEmpty())
    }

    @Test
    fun retryExpiryAfterFailedPressureKeepsTheNewScreen() = retryExpiry(pressureFirst = false)

    @Test
    fun recoveredPressureBeforeExpiryKeepsTheNewScreen() = retryExpiry(pressureFirst = true)

    @Test
    fun sameVoiceInAnotherAppNeedsAFreshGrantEvenWhenExpiryFails() =
        retryExpiry(pressureFirst = true, sameVoice = true)

    private fun retryExpiry(pressureFirst: Boolean, sameVoice: Boolean = false) {
        for (tier in DeviceTier.entries) with(Fake(tier)) {
            val offline = IllegalStateException("Pack meter offline")
            var readable = true
            var pinned = memory.hardBytes - 10
            memory.register(object : Pool {
                override val name = PoolKind.DECODED_PACKS.id
                override fun bytes() = if (readable) pinned else throw offline
                override fun trim(toBytes: Long) = Unit
            })
            val shared = listOf(cue("shared", 2))
            val before = VisibleAudio("t", "b", shared, "bed", "old")
            val after = VisibleAudio("t", "c", shared, "bed", if (sameVoice) "old" else "new")
            budget.open(VisibleAudio("t", "a", listOf(cue("cold", 8))))
            budget.open(before)
            assertTrue(budget.play(before, "shared"))
            val late = completions.single()
            val original = live.toSet()
            readable = false
            time = 599_999L
            budget.expire()
            time++
            assertSame(offline, assertFailsWith<IllegalStateException> { budget.expire() })
            assertEquals(original, live)
            assertTrue(closed.isEmpty())
            voiceHeld = sameVoice
            assertSame(offline, assertFailsWith<IllegalStateException> { budget.open(after) })
            assertFalse(budget.play(before, "shared"))
            assertFalse(budget.play(after, "cold"))
            assertEquals(listOf("player1", "t/VOICE/old"), closed)
            assertEquals(2, voiceRequests)
            val retained = setOf("pool", "t/cold", "t/shared", "t/BED/bed")
            assertEquals(if (sameVoice) retained else retained + "t/VOICE/new", live)
            val slots = if (tier == DeviceTier.Lite) 4 else 6
            repeat(slots) { assertTrue(budget.play(after, "shared")) }
            val current = live.toSet()
            assertSame(offline, assertFailsWith<IllegalStateException> { memory.onPressure(PressureLevel.CRITICAL) })
            assertSame(offline, assertFailsWith<IllegalStateException> { budget.expire() })
            late()
            assertEquals(current, live)
            assertEquals(10L, resident)
            assertEquals(10L, budget.bytes())

            pinned++
            readable = true
            if (pressureFirst) memory.onPressure(PressureLevel.MODERATE)
            else budget.expire()
            assertEquals(current - "t/cold", live)
            assertEquals(2L, budget.bytes())
            assertEquals(2L, resident)
            budget.expire()
            memory.onPressure(PressureLevel.CRITICAL)
            voiceHeld = false
            budget.open(after)
            budget.open(VisibleAudio("t", "c", shared, "bed", after.voice))
            budget.open(after)
            repeat(2) { late() }
            assertEquals(if (sameVoice) 3 else 2, voiceRequests)
            assertEquals(current - "t/cold" + "t/VOICE/${after.voice}", live)
            assertEquals(listOf("player1", "t/VOICE/old", "t/cold"), closed)
            assertEquals(listOf("cold", "shared"), loads)
            assertFalse(budget.play(after, "shared"))
            val action = memory.check()
            assertEquals(memory.hardBytes + 1, memory.peakBytes)
            assertTrue(action.dropBackdrops && action.requestStills)
            assertEquals(pinned + 2, action.remainingBytes)
            assertFalse(memory.check().requestStills)
            completions[1]()
            assertTrue(budget.play(after, "shared"))
            late()
            assertFalse(budget.play(after, "shared"))
            if (sameVoice) {
                budget.open(VisibleAudio("u", "c", emptyList(), "bed", after.voice))
                assertEquals(4, voiceRequests)
                assertEquals(setOf("pool", "t/shared", "u/BED/bed", "u/VOICE/old"), live)
            }
            budget.background()
            assertTrue(live.isEmpty())
            assertEquals(pinned, memory.check().remainingBytes)
        }
    }

    @Test
    fun changedDefinitionCannotPlayThroughAnInterruptedOpen() = changeDefinition(refuse = false)

    @Test
    fun refusedReplacementKeepsSharedPlaybackAndRetriesWithAFreshSample() = changeDefinition(refuse = true)

    @Test
    fun interruptedBackgroundAfterRefusalReopensBesideAnUnpaidDraw() =
        changeDefinition(refuse = true, interruptBackground = true)

    private fun changeDefinition(refuse: Boolean, interruptBackground: Boolean = false) {
        val old = cue("bell", 2)
        val changes = listOf(old.copy(file = "other"), old.copy(decodedBytes = 3), old.copy(gain = 0.5f))
        for (tier in DeviceTier.entries) for (changed in changes) with(Fake(tier)) {
            val offline = IllegalStateException("Pack meter offline")
            var readable = true
            val pinned = memory.hardBytes - 10
            memory.register(object : Pool {
                override val name = PoolKind.DECODED_PACKS.id
                override fun bytes() = if (readable) pinned else throw offline
                override fun trim(toBytes: Long) = Unit
            })
            val shared = cue("shared", 2)
            val before = VisibleAudio("t", "b", listOf(shared, old), "bed", "old")
            val after = VisibleAudio("t", "b", listOf(shared, changed), "bed", "new")
            budget.open(VisibleAudio("t", "a", listOf(cue("cold", 6))))
            budget.open(before)
            val previous = checkNotNull(lastLoad).second
            assertTrue(budget.play(before, "bell"))
            assertSame(previous, lastPlay)
            val late = completions.single()
            time = 600_000L
            readable = false
            assertSame(offline, assertFailsWith<IllegalStateException> { budget.open(after) })
            assertFalse(budget.play(before, "bell"))
            assertFalse(budget.play(after, "bell"))
            assertEquals(1, completions.size)
            assertTrue(budget.play(after, "shared"))
            assertEquals(10L, budget.bytes())
            assertEquals(10L, resident)
            assertEquals(listOf("player1", "t/VOICE/old"), closed)
            assertEquals(setOf("pool", "t/cold", "t/bell", "t/shared", "t/BED/bed", "t/VOICE/new", "player2"), live)

            readable = true
            val expected = mutableListOf("cold", "shared", "bell", "bell")
            if (refuse) {
                failed = "bell"
                budget.open(after)
                repeat(2) { late() }
                memory.onPressure(PressureLevel.CRITICAL)
                assertEquals(listOf(CueIssue.LOAD_FAILED to changed.file), issues)
                assertEquals(expected, loads)
                assertEquals(listOf("player1", "t/VOICE/old", "t/cold", "t/bell"), closed)
                assertEquals(setOf("pool", "t/shared", "t/BED/bed", "t/VOICE/new", "player2"), live)
                assertFalse(budget.play(before, "bell"))
                assertFalse(budget.play(after, "bell"))
                assertEquals(2, completions.size)
                assertEquals(2L, resident)
                assertEquals(2L, budget.bytes())
                assertEquals(pinned + 2, memory.check().remainingBytes)
                failed = null
                if (interruptBackground) {
                    val sharedHandle = checkNotNull(lastPlay)
                    val stale = completions.toList()
                    val renderer = object : Pool {
                        override val name = PoolKind.ENGINE_RESOURCES.id
                        override fun bytes() = 0L
                        override fun trim(toBytes: Long) = Unit
                    }
                    memory.register(renderer)
                    val draw = checkNotNull(memory.tryReserve(renderer, 8))
                    check(draw.retain(8))
                    val reopened = VisibleAudio("t", "b", listOf(shared, changed), "bed", "new")
                    readable = false
                    assertSame(offline, assertFailsWith<IllegalStateException> { draw.release() })
                    assertSame(offline, assertFailsWith<IllegalStateException> { budget.background() })
                    assertSame(offline, assertFailsWith<IllegalStateException> { budget.open(reopened) })
                    assertEquals(1, created)
                    assertTrue(live.isEmpty())
                    assertEquals(0L, resident)
                    assertEquals(2L, budget.bytes())
                    assertEquals(8L, draw.bytes)
                    assertNull(draw.share())
                    assertEquals(1, closed.count { it == "player2" })
                    assertEquals(1, closed.count { it == "t/shared" })

                    readable = true
                    memory.onPressure(PressureLevel.CRITICAL)
                    assertEquals(memory.hardBytes, memory.check().remainingBytes)
                    budget.open(reopened)
                    assertEquals(2, created)
                    expected += "shared"
                    assertEquals(expected, loads)
                    assertEquals(listOf(CueIssue.LOAD_FAILED, CueIssue.DECODE_LIMIT), issues.map { it.first })
                    assertTrue(issues.all { it.second == changed.file })
                    assertFalse(budget.play(after, "shared"))
                    assertFalse(budget.play(reopened, "bell"))
                    assertTrue(budget.play(reopened, "shared"))
                    assertNotSame(sharedHandle, lastPlay)
                    val running = setOf("pool", "t/shared", "t/BED/bed", "t/VOICE/new", "player3")
                    assertEquals(running, live)
                    assertEquals(memory.hardBytes, memory.check().remainingBytes)

                    readable = false
                    assertSame(offline, assertFailsWith<IllegalStateException> { draw.release() })
                    repeat(2) { stale.forEach { finish -> finish() } }
                    assertEquals(running, live)
                    readable = true
                    assertEquals(8L, draw.bytes)
                    assertNull(memory.tryReserve(renderer, 1))
                    repeat(2) { draw.release() }
                    assertEquals(0L, draw.bytes)
                    assertEquals(pinned + 2, memory.check().remainingBytes)
                    budget.open(reopened)
                    assertEquals(expected + "bell", loads)
                    val (definition, fresh) = checkNotNull(lastLoad)
                    assertEquals(changed, definition)
                    assertNotSame(previous, fresh)
                    assertTrue(budget.play(reopened, "bell"))
                    assertSame(fresh, lastPlay)
                    draw.release()
                    repeat(2) { stale.forEach { finish -> finish() } }
                    assertEquals(running + "t/bell" + "player4", live)
                    assertEquals(2, created)
                    assertEquals(2, issues.size)
                    assertEquals(2L + changed.decodedBytes, resident)
                    assertEquals(pinned + resident, memory.check().remainingBytes)
                    assertEquals(memory.hardBytes, memory.peakBytes)
                    budget.background()
                    assertTrue(live.isEmpty())
                    assertEquals(0L, resident)
                    assertEquals(0L, budget.bytes())
                    assertEquals(pinned, memory.check().remainingBytes)
                    return@with
                }
                expected += "bell"
            }
            budget.open(after)
            repeat(2) { late() }
            assertEquals(listOf("player1", "t/VOICE/old", "t/cold", "t/bell"), closed)
            assertEquals(expected, loads)
            val (definition, fresh) = checkNotNull(lastLoad)
            assertEquals(changed, definition)
            assertNotSame(previous, fresh)
            assertTrue(budget.play(after, "bell"))
            assertSame(fresh, lastPlay)
            late()
            assertEquals(if (refuse) 1 else 0, issues.size)
            assertEquals(setOf("pool", "t/bell", "t/shared", "t/BED/bed", "t/VOICE/new", "player2", "player3"), live)
            assertEquals(2L + changed.decodedBytes, resident)
            assertEquals(pinned + resident, memory.check().remainingBytes)
            budget.background()
            assertTrue(live.isEmpty())
            assertEquals(pinned, memory.check().remainingBytes)
        }
    }

    @Test
    fun failedBackgroundAndWorkerRefundsCannotSpendTheReopenedCueOrPlayer() {
        for (tier in DeviceTier.entries) with(Fake(tier)) {
            val pinned = memory.hardBytes - 17
            val offline = IllegalStateException("Pack meter offline")
            var readable = true
            val packs = object : Pool {
                override val name = PoolKind.DECODED_PACKS.id
                override fun bytes() = if (readable) pinned else throw offline
                override fun trim(toBytes: Long) = Unit
            }
            memory.register(packs)
            val worker = checkNotNull(memory.tryReserve(packs, 7))
            val before = VisibleAudio("t", "a", listOf(cue("x", 10)), "bed", "speech")
            budget.open(before)
            assertTrue(budget.play(before, "x"))
            val late = completions.single()
            worker.cancel()
            readable = false
            assertSame(offline, assertFailsWith<IllegalStateException> { worker.release() })
            repeat(2) {
                assertSame(offline, assertFailsWith<IllegalStateException> { budget.background() })
                assertTrue(live.isEmpty())
                assertEquals(0L, resident)
                assertEquals(10L, budget.bytes())
            }
            val after = VisibleAudio("t", "a", listOf(cue("x", 10), cue("y", 7)), "bed", "speech")
            assertSame(offline, assertFailsWith<IllegalStateException> { budget.open(after) })
            assertEquals(1, created)
            readable = true
            memory.onPressure(PressureLevel.CRITICAL)
            assertEquals(memory.hardBytes, memory.check().remainingBytes)
            budget.open(after)
            assertEquals(2, created)
            assertEquals(listOf("x", "x"), loads)
            assertEquals(listOf(CueIssue.DECODE_LIMIT to "y"), issues)
            assertEquals(7L, worker.bytes)
            assertFalse(budget.play(before, "x"))
            assertFalse(budget.play(after, "y"))
            val voices = if (tier == DeviceTier.Lite) 4 else 6
            repeat(voices) { assertTrue(budget.play(after, "x")) }
            val reopened = live.toSet()
            repeat(2) { late() }
            assertEquals(reopened, live)
            assertFalse(budget.play(after, "x"))
            assertNull(memory.tryReserve(packs, 1))

            worker.release()
            assertEquals(memory.hardBytes - 7, memory.check().remainingBytes)
            assertEquals(listOf("x", "x"), loads)
            budget.open(after)
            assertEquals(listOf("x", "x", "y"), loads)
            assertEquals(17L, resident)
            completions[1]()
            assertTrue(budget.play(after, "y"))
            completions[1]()
            late()
            worker.release()
            assertFalse(budget.play(after, "y"))
            assertNull(memory.tryReserve(packs, 1))
            assertEquals(memory.hardBytes, memory.peakBytes)
            repeat(2) { budget.background() }
            assertTrue(live.isEmpty())
            assertEquals(pinned, memory.check().remainingBytes)
        }
    }
}
