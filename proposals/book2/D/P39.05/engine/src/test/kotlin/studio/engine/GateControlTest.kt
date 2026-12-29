package studio.engine

import java.security.MessageDigest
import kotlin.test.*
import studio.engine.director.GateControl
import studio.engine.director.GateControl.OpenNow
import studio.engine.director.GateControl.Reason
import studio.engine.director.GateControl.Result
import studio.engine.director.GateControl.SetGate

class GateControlTest {
    private var now = 9L
    private var selected: Long? = 1
    private val owner = GateControl({ now }, { selected })
    private val gate = SetGate(10, Reason.NextDay)
    private var starts = 0
    private val copy = assertNotNull(owner.begin(1, gate) { starts++ })

    @Test fun waitingRestoresUntilTheExactBoundary() {
        assertEquals(Result.Waiting, owner.resume(copy.copy()) { error("early") })
        assertEquals(copy, owner.saved)
        assertEquals(0, starts)
        now = 10
        assertEquals(Result.Released, owner.resume(copy.copy()) { true })
        assertNull(owner.saved)
        assertEquals(1, starts)
    }

    @Test fun pastGateClearsOnLoadEvenWhenThePackIsMissing() {
        now = 11
        assertEquals(Result.Held, owner.resume(copy) { false })
        val cleared = assertNotNull(owner.saved)
        assertNull(cleared.gate)
        now = 0
        assertEquals(Result.Held, owner.resume(copy) { true })
        assertEquals(Result.Released, owner.resume(cleared) { true })
        assertEquals(1, starts)
    }

    @Test fun oneTapReleasesOnceAcrossBothRolledBackCopies() {
        val backup = copy.copy()
        assertEquals(Result.Released, owner.resume(copy, OpenNow) { true })
        now = 100
        for (old in listOf(copy, backup)) {
            assertEquals(Result.Held, owner.resume(old) { true })
            assertNull(owner.begin(old.occurrence, old.gate) { error("duplicate") })
        }
        assertEquals(1, starts)
    }

    @Test fun wrongSelectionAlteredSaveAndLostOwnerHold() {
        selected = null
        assertEquals(Result.Held, owner.resume(copy, OpenNow) { true })
        selected = 1
        assertEquals(Result.Held, owner.resume(copy.copy(gate = null)) { true })
        val empty = GateControl({ now }, { selected })
        assertEquals(Result.Held, empty.resume(copy, OpenNow) { true })
        assertEquals(copy, owner.saved)
        assertEquals(0, starts)
    }

    @Test fun replacementAndWithdrawalDuringLookupCancelOldStarts() {
        val newer = assertNotNull(owner.begin(2, gate.copy(reason = Reason.StoryHour)) { starts++ })
        selected = 2
        assertEquals(Result.Held, owner.resume(copy, OpenNow) { true })
        assertEquals(Result.Held, owner.resume(newer, OpenNow) {
            owner.withdraw(2)
            true
        })
        assertNull(owner.saved)
        assertEquals(0, starts)
    }

    @Test fun ambiguousStartAndNestedLoadCannotIssueAgain() {
        selected = 2
        val key = GateControl.Saved(2, null)
        assertEquals(key, owner.begin(2, null) {
            starts++
            assertEquals(Result.Held, owner.resume(key) { true })
            error("lost reply")
        })
        assertFailsWith<IllegalStateException> { owner.resume(key) { true } }
        assertEquals(Result.Held, owner.resume(key.copy()) { true })
        assertEquals(1, starts)
    }

    @Test fun immediateAndWaitedSyntheticRoadsProduceIdenticalWorldDigestAndReplay() {
        fun road(wait: SetGate?, intent: OpenNow?): Pair<ByteArray, ByteArray> {
            var time = 0L
            val control = GateControl({ time }, { 1L })
            val replay = mutableListOf<Byte>()
            var world = 0
            val boundary = assertNotNull(control.begin(1, wait) {
                replay += 3.toByte()
                world = world * 7 + replay.last()
            })
            if (control.resume(boundary, intent) { true } == Result.Waiting) {
                time = 10
                assertEquals(Result.Released, control.resume(boundary.copy()) { true })
            }
            assertEquals(3, world)
            return MessageDigest.getInstance("SHA-256").digest(byteArrayOf(world.toByte())) to replay.toByteArray()
        }
        val immediate = road(null, null)
        for (actual in listOf(road(gate, null), road(gate, OpenNow))) {
            assertContentEquals(immediate.first, actual.first)
            assertContentEquals(immediate.second, actual.second)
        }
    }

    @Test fun rollbackShortensTheLiveGateAndRetiresBothLongerCopies() {
        var reads = 0
        val timed = GateControl({
            reads++
            now
        }, { selected })
        val first = assertNotNull(timed.beginTimed(1, gate, 6, { set, end, at ->
            assertEquals(6L, set)
            assertEquals(10L, end)
            minOf(end, at + (end - set))
        }) { starts++ })
        val backup = first.copy()
        now = 2
        assertEquals(Result.Waiting, timed.resume(first) { error("early") })
        val shorter = assertNotNull(timed.saved)
        assertEquals(6L, shorter.gate?.untilEpochMs)
        now = 5
        assertEquals(Result.Waiting, timed.resume(shorter) { error("extended") })
        assertEquals(shorter, timed.saved)
        for (stale in listOf(first, backup)) {
            assertEquals(Result.Held, timed.resume(stale, OpenNow) { true })
        }
        now = 6
        assertEquals(Result.Released, timed.resume(shorter.copy()) { true })
        assertEquals(Result.Held, timed.resume(shorter) { true })
        assertEquals(3, reads)
        assertEquals(1, starts)
    }

    @Test fun invalidReplacementCannotDisarmAndOpenNowDoesNotDependOnClock() {
        val timed = GateControl({ error("clock") }, { selected })
        val current = assertNotNull(timed.beginTimed(1, gate, 9, { _, _, _ -> error("cap") }) { starts++ })
        assertNull(timed.beginTimed(2, gate, 11, { _, _, _ -> 0L }) { error("invalid") })
        assertEquals(Result.Held, timed.resume(current, OpenNow) { false })
        val cleared = assertNotNull(timed.saved)
        assertNull(cleared.gate)
        assertEquals(Result.Held, timed.resume(current) { true })
        assertEquals(Result.Released, timed.resume(cleared) { true })
        assertEquals(1, starts)
    }

    private val initial = GateControl.Receipt(copy, 6)
    private var record: GateControl.Receipt? = initial
    private var loseReply = false
    private val journal = object : GateControl.Journal {
        override fun selected() = record?.takeIf { it.initial.occurrence == selected }
        override fun replace(previous: GateControl.Receipt, next: GateControl.Receipt): Boolean {
            if (selected() != previous) return false
            record = next
            if (loseReply && next.current == null) error("uncertain spend")
            return true
        }
    }

    private fun restore(id: Long? = selected, reveal: () -> Unit = { starts++ }) =
        GateControl.recover(id, journal, { now }, { set, end, at -> minOf(end, at + (end - set)) }, reveal)

    @Test fun recoveredOwnersRaceForOneStartEvenAfterBothSavesRollBack() {
        val first = assertNotNull(restore {
            starts++
            error("lost reveal")
        })
        val stale = assertNotNull(restore())
        val copies = List(2) { copy.copy() }
        assertEquals(Result.Waiting, first.resume(copy) { error("early") })
        now = 10
        assertFailsWith<IllegalStateException> { first.resume(copy) { true } }
        for (rollback in copies) {
            assertNull(restore())
            assertEquals(Result.Held, stale.resume(rollback, OpenNow) { true })
        }
        assertEquals(1, starts)
    }

    @Test fun missingPackPersistsExitAndStaleOwnerCannotClaimIt() {
        val active = assertNotNull(restore())
        val stale = assertNotNull(restore())
        assertEquals(Result.Held, active.resume(copy, OpenNow) { false })
        val cleared = copy.copy(gate = null)
        assertEquals(cleared, record?.current)
        assertEquals(Result.Held, stale.resume(copy, OpenNow) { true })
        val fresh = assertNotNull(restore())
        assertEquals(Result.Held, fresh.resume(copy) { true })
        assertEquals(Result.Released, fresh.resume(cleared) { true })
        assertEquals(1, starts)
    }

    @Test fun lostSpendReplyNeverStartsOrRearms() {
        loseReply = true
        val active = assertNotNull(restore())
        assertFailsWith<IllegalStateException> { active.resume(copy, OpenNow) { true } }
        assertNull(active.saved)
        assertNull(restore())
        assertNull(active.begin(2, null) { error("untrusted") })
        assertEquals(0, starts)
    }

    @Test fun restoredShorterWaitKeepsTheOriginalCapAndRejectsOldCopies() {
        now = 2
        val active = assertNotNull(restore())
        assertEquals(Result.Waiting, active.resume(copy) { false })
        val shorter = copy.copy(gate = gate.copy(untilEpochMs = 6))
        assertEquals(shorter, record?.current)
        now = 3
        val fresh = assertNotNull(restore())
        assertEquals(Result.Held, fresh.resume(copy, OpenNow) { true })
        assertEquals(Result.Waiting, fresh.resume(shorter) { false })
        assertEquals(shorter, fresh.saved)
        now = 6
        assertEquals(Result.Released, fresh.resume(shorter) { true })
        assertEquals(1, starts)
    }

    @Test fun missingOrMismatchedAuthorityHolds() {
        assertNull(restore(null))
        assertNull(restore(2))
        record = initial.copy(current = copy.copy(gate = gate.copy(untilEpochMs = 11)))
        assertNull(restore())
        record = initial
        val active = assertNotNull(restore())
        assertEquals(Result.Held, active.resume(copy, OpenNow) {
            selected = null
            true
        })
        assertNull(restore(1))
        assertEquals(0, starts)
    }

    @Test fun clearedWaitCannotReturnAsWaitingFromAnOlderHandle() {
        val stale = assertNotNull(restore())
        val fresh = assertNotNull(restore())
        assertEquals(Result.Held, fresh.resume(copy, OpenNow) { false })
        repeat(2) {
            assertEquals(Result.Held, stale.resume(copy.copy()) { error("obsolete") })
        }
        assertEquals(Result.Released, fresh.resume(assertNotNull(fresh.saved)) { true })
        assertEquals(1, starts)
    }

    @Test fun rollbackCapReplacesTheDeadlineForEveryReaderOfTheOccurrence() {
        val stale = assertNotNull(restore())
        val fresh = assertNotNull(restore())
        now = 2
        assertEquals(Result.Waiting, fresh.resume(copy) { error("early") })
        now = 6
        assertEquals(Result.Held, stale.resume(copy) { error("obsolete") })
        assertEquals(Result.Released, fresh.resume(assertNotNull(fresh.saved)) { true })
        assertEquals(1, starts)
    }
}
