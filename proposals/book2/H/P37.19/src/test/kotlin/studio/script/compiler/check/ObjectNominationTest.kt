package studio.script.compiler.check

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.script.compiler.check.ObjectHold.*

class ObjectNominationTest {
    private val cited = setOf("a")
    private val first = StateEstimate(
        400_000L, mapOf("left" to setOf("x"), "right" to setOf("y")), setOf("x", "y"), "left",
    )
    private val second = first.copy(bytes = 300_000L)
    private val both = listOf(first, second)

    private fun review(states: List<StateEstimate>) = reviewNomination("a", cited, cited, cited, states, heldLight = true)

    @Test fun nominationAloneReportsCostButCannotAuthorizeABlock() {
        for (owners in listOf(emptySet(), setOf("A", "aa", "a "))) {
            val result = reviewNomination("a", cited, cited, owners, both)
            assertEquals(NominationReview("a", 700_000L, BIND_MODEL_NOT_APPROVED), result)
        }
        assertEquals(BIND_MODEL_NOT_APPROVED, reviewNomination("", cited, cited, setOf(""), emptyList()).hold)
    }

    @Test fun ownerCannotReplaceCitationOrWriter() {
        assertEquals(NO_SINGLE_THING_CITATION, reviewNomination("a", setOf("b"), cited, cited, both).hold)
        assertEquals(WRITER_BRIEF_MISSING, reviewNomination("a", cited, setOf("b"), cited, both).hold)
    }

    @Test fun chargeAllStatesIncludingTheLastByte() {
        assertEquals(NominationReview("a", 700_000L, null), review(both))
        assertEquals(NominationReview("a", 700_001L, OVER_BUDGET), review(both + first.copy(bytes = 1)))
        assertEquals(NominationReview("a", 400_000L, null), review(listOf(first, second.copy(bytes = 0))))
    }

    @Test fun invalidAndOverflowingQuotesCannotShrinkTheTotal() {
        val unknown = NominationReview("a", null, COST_UNKNOWN)
        assertEquals(unknown, review(emptyList()))
        assertEquals(unknown, review(listOf(first.copy(bytes = 0))))
        for (bytes in listOf(null, -1L, Long.MAX_VALUE)) {
            assertEquals(unknown, review(listOf(first, second.copy(bytes = bytes), second.copy(bytes = 1))))
        }
    }

    @Test fun everyStateNeedsTwoDistinctStillsAndItsOwnRakingStill() {
        val one = second.copy(stillRegions = mapOf("left" to setOf("x", "y")))
        assertEquals(BIND_MODEL_STATE_STILLS, review(listOf(first, one)).hold)
        assertEquals(BIND_MODEL_RAKING_STILL, review(listOf(first, second.copy(rakingStill = "other"))).hold)
        val unlit = listOf(first.copy(rakingStill = null))
        assertEquals(BIND_MODEL_RAKING_STILL, review(unlit).hold)
        assertEquals(null, reviewNomination("a", cited, cited, cited, unlit).hold)
    }

    @Test fun anotherStateCannotSupplyAMissingPick() {
        val missing = second.copy(stillRegions = mapOf("left" to setOf("x"), "right" to emptySet()))
        assertEquals(UNANSWERABLE_IN_STILLS, review(listOf(first, missing)).hold)
        assertEquals(null, review(listOf(first, missing.copy(requiredRegions = setOf("x")))).hold)
    }

    @Test fun reportIsStableAndRetainsTheHoldForEveryNominee() {
        val a = reviewNomination("a", cited, cited, emptySet(), both)
        val b = reviewNomination("b2", setOf("b2"), emptySet(), emptySet(), emptyList())
        val expected = """
            # Object nominees

            ## `a`

            Estimated cost is 700000 bytes.
            Nothing may be modelled until the owner approves this pin in `approvals.toml`.

            - What does the reverse side show?
            - How much of anything it was attached to may be shown?
            - May the player handle it at all?

            ## `b2`

            Byte estimate pending.
            Nothing may be modelled until the owner approves this pin in `approvals.toml`.

            - What does the reverse side show?
            - How much of anything it was attached to may be shown?
            - May the player handle it at all?
        """.trimIndent() + "\n"
        assertEquals(expected, nominationReport(listOf(b, a)))
        assertEquals(expected, nominationReport(listOf(a, b)))
        assertEquals("# Object nominees\n", nominationReport(emptyList()))
    }

    @Test fun reportRejectsDuplicateOrMalformedPinIdsAndImpossibleCosts() {
        val valid = review(both)
        assertThrows(IllegalArgumentException::class.java) {
            nominationReport(listOf(valid, valid.copy(pin = "other"), valid.copy(bytes = null)))
        }
        for (id in listOf("", " a", "1", "a ", "a\n## b", "a`", "../a", "a|b", "a\u0000")) {
            assertThrows(IllegalArgumentException::class.java) { nominationReport(listOf(valid.copy(pin = id))) }
        }
        assertThrows(IllegalArgumentException::class.java) { nominationReport(listOf(valid.copy(bytes = -1))) }
    }
}
