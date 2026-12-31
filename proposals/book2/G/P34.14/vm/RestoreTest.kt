package studio.engine.vm

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.*
import studio.script.model.ir.*

class RestoreTest {
    private val point = OutcomePoint(0, 0, 1, 1)
    private val card = Op.Sys(SysEvent("card", mapOf("series" to "a", "n" to "1")))
    private val step = choose(episode(listOf(Op.Hold(1), card), Op.Hold(9), Op.Say(me, Body.Text("send"))))
    private val json = Json { encodeDefaults = true }

    private val title = "a".repeat(64)
    private val episodeHash = "b".repeat(64)
    private val locks = mapOf(point to 125L)

    private inner class Run(
        val state: DirectorSnapshot,
        position: Int = 7,
        schedule: Map<OutcomePoint, Long> = locks,
        titleHash: String = title,
        contentHash: String = episodeHash,
    ) {
        val player = OutcomePlayback(step, position, schedule, state, titleHash, contentHash)
        val queue = ArrayDeque<() -> Unit>()
        val seen = mutableListOf<Int>()
        var token: StageSleep.Opening? = null

        init {
            player.schedule(
                { index, _, played -> if (!played) queue.add { seen.add(index) } },
                { queue.add(it) },
                { token = it },
            )
            queue.add { seen.add(5) }
            drain()
        }

        fun drain() {
            while (player.canReveal && queue.isNotEmpty()) queue.removeFirst()()
        }

        fun save(): DirectorSnapshot = json.decodeFromString(json.encodeToString(player.capture(state)))
    }

    @Test fun identicalPrefixOnBothSidesOfAcceptedWake() {
        val before = DirectorSnapshot(completedEmits = 4, revealed = 2, elapsedHoldMs = Long.MAX_VALUE)
        val first = Run(before)
        val old = first.token!!
        assertTrue(first.player.dark(old, 10))
        assertFalse(first.player.wake(old, 134))
        assertEquals(before, first.save())
        val second = Run(first.save())
        assertTrue(second.seen.isEmpty())
        val token = second.token!!
        assertFalse(second.player.dark(old, 1))
        assertTrue(second.player.dark(token, 1))
        assertFalse(second.player.wake(old, 126))
        assertTrue(second.player.wake(token, 126))
        val after = second.save()
        assertEquals(4, after.completedEmits)
        assertNotNull(after.outcomeWake)
        val resumed = Run(after)
        assertNull(resumed.token)
        assertEquals(listOf(4, 5), resumed.seen)
        assertNull(resumed.save().outcomeWake)
        assertNotNull(Run(after, 8).token)
    }

    @Test fun alreadyVisibleCardStillHasItsBoundary() {
        val run = Run(DirectorSnapshot(completedEmits = 3, revealed = 2))
        assertTrue(run.seen.isEmpty())
        assertNotNull(run.token)
        assertEquals(4, run.save().completedEmits)
    }

    @Test fun noNewKeyInLegacySnapshot() {
        val old = DirectorSnapshot(completedEmits = 4)
        assertFalse("outcomeWake" in json.encodeToString(old))
        assertEquals(old, json.decodeFromString<DirectorSnapshot>(json.encodeToString(old)))
        assertNotNull(Run(old.copy(revealed = 2)).token)
    }

    private fun accepted(schedule: Map<OutcomePoint, Long> = locks): DirectorSnapshot {
        val run = Run(DirectorSnapshot(completedEmits = 4, revealed = 2), schedule = schedule)
        val token = run.token!!
        assertTrue(run.player.dark(token, 0))
        assertTrue(run.player.wake(token, 125))
        return run.save()
    }

    @Test fun longerBarrierRequiresFreshDarknessAndWake() {
        val saved = accepted(mapOf(point to 0L))
        val run = Run(saved, schedule = mapOf(point to 4000L))
        assertTrue(run.seen.isEmpty())
        assertNull(run.save().outcomeWake)
        val token = run.token!!
        assertTrue(run.player.dark(token, 1))
        assertFalse(run.player.wake(token, 4000))
        assertTrue(run.player.wake(token, 4001))
        val resumed = Run(run.save(), schedule = mapOf(point to 4000L))
        resumed.drain()
        assertEquals(listOf(4, 5), resumed.seen)
        assertNull(resumed.save().outcomeWake)
    }

    @Test fun changedInstalledPackOrUnversionedReceiptRelocks() {
        val saved = accepted()
        assertNotNull(Run(saved, titleHash = "c".repeat(64)).token)
        assertNotNull(Run(saved, contentHash = "d".repeat(64)).token)
        val old = saved.copy(outcomeWake = saved.outcomeWake!!.copy(revision = ""))
        assertNotNull(Run(old).token)
    }

    @Test fun entireScheduleMattersButInsertionOrderDoesNot() {
        val other = OutcomePoint(1, 2, 3, 4)
        val saved = accepted(locks + (other to 5L))
        assertNotNull(Run(saved).token)
        assertNotNull(Run(saved, schedule = locks + (other to 6L)).token)
        assertEquals(listOf(4, 5), Run(saved, schedule = mapOf(other to 5L) + locks).seen)
    }
}
