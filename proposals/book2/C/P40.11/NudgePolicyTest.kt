package studio.ui.phone

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.engine.query.GuidanceTable
import studio.engine.query.StuckFacts
import studio.engine.query.stuckLevel
import studio.ui.phone.guide.*

class NudgePolicyTest {
    private val policy = NudgePolicy()
    private val owner = Any()
    private val prompt = Any()
    private val view = Any()
    private val question = assertNotNull(policy.select(owner, 7, 23, prompt, view))
    private val ready = NudgeFrame(stuck = 1, pill = true, proofStrip = true, hintLink = true)

    @Test fun threeMinutes() {
        val table = GuidanceTable(missLimit = 4)
        val moves = mutableListOf<Pair<Long, Nudge>>()
        for (ms in 0L..180_000L step 100L) {
            val frame = ready.copy(
                stuck = stuckLevel(StuckFacts(ms, 0, 0, 0, 0), table),
                readingHistory = ms in 45_000L..<51_000L,
                phonesAway = ms in 71_000L..<79_000L,
                onCall = ms in 99_000L..<104_000L,
            )
            policy.pulse(question, view, ms, frame)?.let { moves.add(ms to it) }
        }
        assertEquals(listOf(25_000L, 51_000L, 79_000L, 104_000L, 124_000L, 144_000L), moves.map { it.first })
        assertEquals(Nudge.entries + Nudge.entries, moves.map { it.second })
    }

    @Test fun blockedFramesSpendNothing() {
        for (frame in listOf(
            ready.copy(stuck = 0), ready.copy(stuck = -1), ready.copy(stuck = 4),
            ready.copy(urgent = true), ready.copy(motionAllowed = false),
            ready.copy(pill = false, proofStrip = false, hintLink = false),
        )) assertNull(policy.pulse(question, view, 0, frame))
        val link = ready.copy(pill = false, proofStrip = false)
        assertEquals(Nudge.HintLink, policy.pulse(question, view, 0, link))
        assertNull(policy.pulse(question, view, 19_999, link))
        assertEquals(Nudge.HintLink, policy.pulse(question, view, 20_000, link))
        assertNull(policy.pulse(question, view, 40_000, link))
        assertEquals(Nudge.Pill, policy.pulse(question, view, 40_000, ready))
    }

    @Test fun restoredPresentersShareTheBudgetWithinOnePrompt() {
        var current = question
        for ((index, signal) in (Nudge.entries + Nudge.entries).withIndex()) {
            val ms = 20_000L * index
            assertEquals(signal, policy.pulse(current, view, ms, ready))
            val old = current
            assertNull(policy.restore(old, Any(), 7, 23, view))
            assertNull(policy.restore(old, prompt, 8, 23, view))
            assertNull(policy.restore(old, prompt, 7, 24, view))
            assertNull(policy.restore(old, prompt, 7, 23, null))
            current = assertNotNull(policy.restore(old, prompt, 7, 23, view))
            assertNull(policy.restore(old, prompt, 7, 23, view))
            assertNull(policy.pulse(old, view, Long.MAX_VALUE, ready))
            assertNull(policy.pulse(current, view, ms + 19_999, ready))
        }
        assertNull(policy.pulse(current, view, 120_000, ready))
        val fresh = assertNotNull(policy.select(Any(), 7, 23, Any(), view))
        assertEquals(Nudge.Pill, policy.pulse(fresh, view, 120_000, ready))
    }

    @Test fun returningQuestionRetainsBudgetAndClockIsShared() {
        val strip = ready.copy(pill = false, hintLink = false)
        assertEquals(Nudge.ProofStrip, policy.pulse(question, view, 0, strip))
        policy.leave(question)
        assertNull(policy.pulse(question, view, 20_000, strip))
        val second = assertNotNull(policy.select(owner, 7, 24, Any(), view))
        assertNull(policy.pulse(question, view, Long.MAX_VALUE, strip))
        assertNull(policy.pulse(second, view, 19_999, strip))
        assertEquals(Nudge.ProofStrip, policy.pulse(second, view, 20_000, strip))
        val back = assertNotNull(policy.select(owner, 7, 23, prompt, view))
        assertNull(policy.pulse(back, view, 45_000, strip.copy(onCall = true)))
        assertNull(policy.pulse(back, view, 40_000, strip))
        assertEquals(Nudge.ProofStrip, policy.pulse(back, view, Long.MAX_VALUE - 20_000, strip))
        assertNull(policy.pulse(back, view, Long.MAX_VALUE, strip))
        assertEquals(Nudge.Pill, policy.pulse(back, view, Long.MAX_VALUE, ready))
    }

    @Test fun reselectionKeepsSeparateCountsForEqualOwnersAndRepeatingLocalIds() {
        data class Owner(val title: Int)
        val a = Owner(9)
        val b = Owner(9)
        val link = ready.copy(pill = false, proofStrip = false)
        var old = question
        for ((index, player) in listOf(a, b, a, b, a, b).withIndex()) {
            val ms = index * 20_000L
            val current = assertNotNull(policy.select(player, 7, 23, Any(), view))
            policy.leave(old, finished = true)
            assertNull(policy.pulse(old, view, Long.MAX_VALUE, link))
            assertNull(policy.pulse(current, view, ms - 1, link))
            assertEquals(if (index < 4) Nudge.HintLink else null, policy.pulse(current, view, ms, link))
            old = current
        }
        for ((id, n) in listOf(8 to 23L, 7 to 24L)) {
            val next = assertNotNull(policy.select(a, id, n, Any(), view))
            assertEquals(Nudge.HintLink, policy.pulse(next, view, n * 20_000L, link))
        }
    }

    @Test fun wrongPhoneAndOldViewsCannotSpendCountsOrAdvanceTime() {
        assertEquals(Nudge.Pill, policy.pulse(question, view, 0, ready))
        val other = NudgePolicy()
        val foreign = assertNotNull(other.select(owner, 7, 23, prompt, view))
        assertNull(other.pulse(question, view, 1, ready))
        assertNull(other.restore(question, prompt, 7, 23, view))
        assertNull(policy.pulse(foreign, view, Long.MAX_VALUE, ready))
        assertNull(policy.select(owner, 7, 23, prompt, null))
        assertNull(policy.pulse(question, null, Long.MAX_VALUE, ready))
        assertNull(policy.pulse(question, view, Long.MAX_VALUE, ready))
        assertNull(policy.restore(question, prompt, 7, 23, view))
        val newView = Any()
        assertNull(policy.pulse(question, newView, Long.MAX_VALUE, ready))
        val resumed = assertNotNull(policy.restore(question, prompt, 7, 23, newView))
        assertNull(policy.pulse(resumed, view, Long.MAX_VALUE, ready))
        assertNull(policy.pulse(resumed, newView, 19_999, ready))
        assertEquals(Nudge.ProofStrip, policy.pulse(resumed, newView, 20_000, ready))
        policy.leave(resumed, finished = true)
        val fresh = assertNotNull(policy.select(owner, 7, 23, Any(), newView))
        assertNull(policy.pulse(fresh, newView, 39_999, ready))
        assertEquals(Nudge.Pill, policy.pulse(fresh, newView, 40_000, ready))
    }

    @Test fun inactiveAnswerAndResetLeaveTheSelectedPlayerAndPhoneClockIntact() {
        val other = Any()
        assertEquals(Nudge.Pill, policy.pulse(question, view, 0, ready))
        val next = assertNotNull(policy.select(owner, 7, 24, Any(), view))
        assertEquals(Nudge.Pill, policy.pulse(next, view, 20_000, ready))
        val away = assertNotNull(policy.select(other, 7, 23, Any(), view))
        policy.finish(owner, 7, 23)
        assertEquals(Nudge.Pill, policy.pulse(away, view, 40_000, ready))
        val again = assertNotNull(policy.select(owner, 7, 23, Any(), view))
        assertEquals(Nudge.Pill, policy.pulse(again, view, 60_000, ready))
        val retained = assertNotNull(policy.select(owner, 7, 24, Any(), view))
        assertEquals(Nudge.ProofStrip, policy.pulse(retained, view, 80_000, ready))
        val back = assertNotNull(policy.select(other, 7, 23, Any(), view))
        policy.reset(owner)
        assertNull(policy.pulse(back, view, 99_999, ready))
        assertEquals(Nudge.ProofStrip, policy.pulse(back, view, 100_000, ready))
        policy.reset(other)
        assertNull(policy.pulse(back, view, Long.MAX_VALUE, ready))
        val fresh = assertNotNull(policy.select(owner, 7, 24, Any(), view))
        assertEquals(Nudge.Pill, policy.pulse(fresh, view, 120_000, ready))
    }
}
