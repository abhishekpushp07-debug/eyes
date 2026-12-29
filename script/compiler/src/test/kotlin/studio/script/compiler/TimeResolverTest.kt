package studio.script.compiler

import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.lowerMessage
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.compiler.resolve.TimeResolver
import studio.script.compiler.sem.EventKinds
import studio.script.model.Cast
import studio.script.model.EventPatternDef
import studio.script.model.TitleManifest
import studio.script.model.ir.Op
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
        // Two lines after a branch have no minute of their own (decision 86). Only the writer knows it.
        val places = listOf("e5.txt:199", "e6.txt:171")
        assertEquals(
            places.map { ProblemCode.STORY_ROAD_CLOCK to it },
            result.problems.map { it.code to "${it.ref?.file?.substringAfterLast('/')}:${it.ref?.line}" },
        )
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
    fun lowerDateLabelsSeparatelyFromRealMidnight() {
        val source = "= EP 1 | One | 1 Jan 2028 | Test\n@ Now\n1 Jan 2028 ME: Old\n00:00 ME: Now"
        val episode = assertNotNull(AstFixture.parse(source).getOrNull())
        val times = assertNotNull(TimeResolver.resolve(episode).getOrNull())
        val messages =
            episode.items.filterIsInstance<Item.Message>().flatMap {
                lowerMessage(it, ContactId("me"), null, times[it.ref])
            }
        val bubbles = messages.filterIsInstance<Op.Say>()
        assertEquals(listOf(true, false), bubbles.map { it.meta.dated })
        assertEquals(bubbles.first().at, bubbles.last().at)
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

    @Test
    fun missedCallsUseTheFieldOnlyWhenNoClockWasWrittenInFront() {
        val script =
            """
            = EP 1 | One | 1 Jan 2028 | Test
            * 23:50 · Opening
            * Missed voice call · Alex · 00.06
            * 0:08 · Missed voice call · Alex · 00.07
            * 2 missed voice calls · Alex
            * Call from Alex at 00.10
            """.trimIndent()
        val episode = assertNotNull(AstFixture.parse(script).getOrNull())
        val events = episode.items.filterIsInstance<Item.Event>()
        val defaults = assertNotNull(TimeResolver.resolve(episode).getOrNull())
        val afterMidnight = "2 Jan 2028"
        assertEquals(
            listOf(
                instant("1 Jan 2028", "23:50"),
                instant(afterMidnight, "00:06"),
                instant(afterMidnight, "00:08"),
                instant(afterMidnight, "00:08"),
            ),
            events.dropLast(CUSTOM_EVENT_COUNT).map { defaults[it.ref] },
        )
        val manifest =
            TitleManifest(
                TitleId("sample"),
                "Sample",
                FIRST,
                FIRST,
                seasons = emptyList(),
                eventPatterns = listOf(EventPatternDef("call.missed", """^Call from Alex at (?<at>[0-9.]+)$""")),
            )
        val resolved = ResolveEpisodes.resolve(listOf(episode), manifest, Cast(emptyList()))
        assertEquals(instant(afterMidnight, "00:10"), resolved.times[events.last().ref])
    }

    @Test
    fun theLoweredCallKeepsItsClockForPlayback() {
        val source = storySource("_fixtures/mini")
        val calls = storyPacks(source, storyTree(source)).first().ops.filterIsInstance<Op.Sys>()
        val missed = calls.single { it.event.kind == EventKinds.CALL_MISSED && "at" in it.event.fields }
        val expected = StoryClock.parse(missed.event.fields.getValue("at")).getOrNull()
        assertEquals(assertNotNull(expected), assertNotNull(missed.at).clock)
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
        const val CUSTOM_EVENT_COUNT = 1
        const val FIRST = 1
        const val THIRD = 3
        const val FOURTH = 4
    }
}
