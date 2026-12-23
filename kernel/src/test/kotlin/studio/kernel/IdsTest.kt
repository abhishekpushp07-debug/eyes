package studio.kernel

import org.junit.Test
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertIs

class IdsTest {
    @Test
    fun acceptsScriptIdentifiers() {
        val thread = Fixtures.read("titles/_fixtures/valid-thread-id").trim()
        assertEquals(thread, assertIs<Outcome.Ok<ThreadId>>(ThreadId.of(thread)).value.toString())
        assertEquals(Outcome.Ok(PinId("P07")), PinId.of("P07"))
        assertEquals(Outcome.Ok(FlagId("RIG")), FlagId.of("RIG"))
        assertEquals(Outcome.Ok(PinId("x_Y-2")), PinId.of("x_Y-2"))
        assertEquals(Outcome.Ok(FlagId("ONE_2")), FlagId.of("ONE_2"))
    }

    @Test
    fun rejectsMalformedIdsAtTheBoundary() {
        val factories =
            listOf(
                TitleId::of,
                SeasonId::of,
                EpisodeId::of,
                ThreadId::of,
                ContactId::of,
                AssetId::of,
                AppId::of,
                PlaceId::of,
                MeterId::of,
                CardId::of,
            )
        for (of in factories) {
            val limit = "a".repeat(MAX_SLUG)
            assertEquals(limit, assertIs<Outcome.Ok<*>>(of(limit)).value.toString())
            assertEquals("a-1", assertIs<Outcome.Ok<*>>(of("a-1")).value.toString())
            for (raw in listOf("", "A", "abc-", "-x", "a--b", "a\n", limit + "a")) {
                invalid(of(raw))
            }
        }
        invalid(PinId.of("P 07"))
        invalid(PinId.of("1"))
        invalid(PinId.of("P".repeat(TOO_LONG_PIN)))
        assertIs<Outcome.Ok<PinId>>(PinId.of("p".repeat(MAX_PIN)))
        invalid(FlagId.of("rig"))
        invalid(FlagId.of(""))
        invalid(FlagId.of("A-B"))
    }

    private fun invalid(result: Outcome<*>) {
        val error = assertIs<Outcome.Err>(result).problems.single()
        assertEquals(ProblemCode.ID_INVALID, error.code)
        assertEquals(Severity.ERROR, error.severity)
    }

    private companion object {
        const val MAX_SLUG = 48
        const val MAX_PIN = 24
        const val TOO_LONG_PIN = 25
    }
}
