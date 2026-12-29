package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.SysEvent
import studio.script.model.story.StoryEvents
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DefaultGrammarTest {
    @Test
    fun everyEventMatchesTheReferenceAtItsSourceLine() {
        val fixture = AstFixture.load()
        val grammar = EventGrammar(fixture.source.manifest)
        val actual =
            fixture.episodes.flatMap { episode ->
                episode.items.filterIsInstance<Item.Event>().map { event ->
                    val classified = grammar.classify(event.text)
                    listOf(
                        episode.number.toString(),
                        event.ref.line.toString(),
                        classified.clock?.format().orEmpty(),
                        classified.kind,
                    )
                }
            }
        val expected =
            Fixtures
                .read("titles/_fixtures/golden/tareekh/events.tsv")
                .trimEnd()
                .lines()
                .drop(HEADER)
                .map { it.split('\t').take(COLUMNS) }
        assertEquals(expected, actual)
        val kinds = actual.map { it.last() }
        val typed = kinds.filterNot { it == EventKinds.NARRATION }
        assertEquals(TOTAL, kinds.size)
        assertEquals(TYPED, typed.size)
        assertEquals(KINDS, typed.distinct().size)
        assertEquals(NARRATION, kinds.size - typed.size)
        assertEquals(CARDS, kinds.count { it == EventKinds.CARD })
    }

    /** Narration and places become rows of another type. Every other kind must reach the player even without words. */
    @Test
    fun thePhoneKnowsEveryKindTheGrammarWrites() {
        val names = EventKinds::class.java.fields.filter { it.type == String::class.java }
        val kinds = names.map { it.get(null).toString() }
        val pills = kinds - setOf(EventKinds.NARRATION, EventKinds.LOCATION)
        assertTrue(EventKinds.CARD in pills)
        assertEquals(emptyList(), pills.filter { StoryEvents.isSilent(SysEvent(it)) })
    }

    @Test
    fun groupChangesExcludeSentencePunctuationAndAppNotices() {
        val grammar = EventGrammar(AstFixture.load().source.manifest)
        assertEquals(EventKinds.APP_NOTICE, grammar.classify(authorExcerpt("e5:30:10:51")).kind)
        assertEquals(EventKinds.NARRATION, grammar.classify("He added another line.").kind)
    }

    private companion object {
        const val HEADER = 1
        const val COLUMNS = 4
        const val TOTAL = 131
        const val TYPED = 72
        const val KINDS = 29
        const val NARRATION = 59
        const val CARDS = 7
    }
}
