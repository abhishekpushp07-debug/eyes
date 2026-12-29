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
    private val question = NudgeQuestion()
    private val policy = NudgePolicy().apply { active = question }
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
            policy.pulse(question, ms, frame)?.let { moves.add(ms to it) }
        }
        assertEquals(listOf(25_000L, 51_000L, 79_000L, 104_000L, 124_000L, 144_000L), moves.map { it.first })
        assertEquals(Nudge.entries + Nudge.entries, moves.map { it.second })
    }

    @Test fun blockedFramesSpendNothing() {
        for (frame in listOf(
            ready.copy(stuck = 0), ready.copy(stuck = -1), ready.copy(stuck = 4),
            ready.copy(urgent = true), ready.copy(motionAllowed = false),
            ready.copy(pill = false, proofStrip = false, hintLink = false),
        )) assertNull(policy.pulse(question, 0, frame))
        val link = ready.copy(pill = false, proofStrip = false)
        assertEquals(Nudge.HintLink, policy.pulse(question, 0, link))
        assertNull(policy.pulse(question, 19_999, link))
        assertEquals(Nudge.HintLink, policy.pulse(question, 20_000, link))
        assertNull(policy.pulse(question, 40_000, link))
        assertEquals(Nudge.Pill, policy.pulse(question, 40_000, ready))
    }

    @Test fun restoredPresentersShareTheBudgetWithinOnePrompt() {
        val prompt = Any()
        var current = NudgeQuestion(prompt, 7, 23)
        policy.active = current
        for ((index, signal) in (Nudge.entries + Nudge.entries).withIndex()) {
            val ms = 20_000L * index
            assertEquals(signal, policy.pulse(current, ms, ready))
            val old = current
            assertNull(policy.restore(old, Any(), 7, 23))
            assertNull(policy.restore(old, prompt, 8, 23))
            assertNull(policy.restore(old, prompt, 7, 24))
            current = assertNotNull(policy.restore(old, prompt, 7, 23))
            assertNull(policy.restore(old, prompt, 7, 23))
            assertNull(policy.pulse(old, Long.MAX_VALUE, ready))
            assertNull(policy.pulse(current, ms + 19_999, ready))
        }
        assertNull(policy.pulse(current, 120_000, ready))
        val fresh = NudgeQuestion(Any(), 7, 23)
        policy.active = fresh
        assertEquals(Nudge.Pill, policy.pulse(fresh, 120_000, ready))
    }

    @Test fun returningQuestionRetainsBudgetAndClockIsShared() {
        val second = NudgeQuestion()
        val strip = ready.copy(pill = false, hintLink = false)
        assertEquals(Nudge.ProofStrip, policy.pulse(question, 0, strip))
        policy.active = null
        assertNull(policy.pulse(question, 20_000, strip))
        policy.active = second
        assertNull(policy.pulse(question, Long.MAX_VALUE, strip))
        assertNull(policy.pulse(second, 19_999, strip))
        assertEquals(Nudge.ProofStrip, policy.pulse(second, 20_000, strip))
        policy.active = question
        assertNull(policy.pulse(question, 45_000, strip.copy(onCall = true)))
        assertNull(policy.pulse(question, 40_000, strip))
        assertEquals(Nudge.ProofStrip, policy.pulse(question, Long.MAX_VALUE - 20_000, strip))
        assertNull(policy.pulse(question, Long.MAX_VALUE, strip))
        assertEquals(Nudge.Pill, policy.pulse(question, Long.MAX_VALUE, ready))
    }
}
