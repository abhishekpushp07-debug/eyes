package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.compiler.resolve.TimeResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class TimeResolverTest {
    @Test
    fun everyItemHasAnInstantAndAllMainPathsMoveForward() {
        val data = AstFixture.load()
        val source = data.source
        val result = ResolveEpisodes.resolve(data.episodes, source.manifest, source.cast, strict = true)
        assertTrue(result.problems.isEmpty(), result.problems.toString())
        assertEquals(data.items.size, result.times.size)
        val end =
            data.episodes
                .single { it.number == THIRD }
                .items
                .filterIsInstance<Item.Notif>()
                .last()
        val start =
            data.episodes
                .single { it.number == FOURTH }
                .items
                .filterIsInstance<Item.Event>()
                .first()
        assertEquals(instant("23 Feb 2028", "23:42"), result.times[end.ref])
        assertEquals(instant("24 Feb 2028", "00:02"), result.times[start.ref])
    }

    @Test
    fun anAlternativeAndAnOldConversationDoNotAdvanceTheMainClock() {
        val lines =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            * 21:40 · Opening
            % IF A | Alternate
            21:41 ME: Hi
            00:06 ME: Later
            % END
            @ ARCHIVE · Prior
            1 Jan 2026 ME: Old
            @ Now
            21:40 ME: Back
            """.trimIndent()
        val episode = assertNotNull(AstFixture.parse(lines).getOrNull())
        val result = TimeResolver.resolve(episode)
        assertTrue(result.problemsOrEmpty().isEmpty())
        val times = assertNotNull(result.getOrNull())
        val messages = episode.items.filterIsInstance<Item.Message>().map { times[it.ref] }
        val expected =
            listOf(
                instant("1 Jan 2028", "21:41"),
                instant("2 Jan 2028", "00:06"),
                instant("1 Jan 2026", "00:00"),
                instant("1 Jan 2028", "21:40"),
            )
        assertEquals(expected, messages)
    }

    @Test
    fun mainPathWarningsAndInvalidClocksNameTheirOwnLine() {
        val opening = "= EP 1 | One | 1 Jan 2028 | Test\n* 10:00 · Start\n"
        val back = assertNotNull(AstFixture.parse(opening + "09:59 ME: Earlier").getOrNull())
        val problem = TimeResolver.resolve(back).problemsOrEmpty().single()
        assertEquals(ProblemCode.SEMANTIC_CLOCK_BACK, problem.code)
        assertEquals(THIRD, problem.ref?.line)
        val invalid = assertNotNull(AstFixture.parse(opening + "! 25:61 · Later").getOrNull())
        assertEquals(
            ProblemCode.PARSE_TIME,
            TimeResolver
                .resolve(invalid)
                .problemsOrEmpty()
                .single()
                .code,
        )
    }

    private fun instant(
        date: String,
        time: String,
    ): StoryInstant =
        StoryInstant(
            assertNotNull(StoryDate.parse(date).getOrNull()),
            assertNotNull(StoryClock.parse(time).getOrNull()),
        )

    private companion object {
        const val THIRD = 3
        const val FOURTH = 4
    }
}
