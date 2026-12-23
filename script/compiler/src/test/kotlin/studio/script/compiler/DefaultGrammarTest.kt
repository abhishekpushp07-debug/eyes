package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals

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

// Extract the private example from the pinned script during the test.
internal fun authorExcerpt(coordinates: String): String {
    val (episode, line, start, end) = coordinates.split(':')
    val script = Fixtures.read("titles/tareekh/seasons/s1/$episode.txt")
    return script.lineSequence().elementAt(line.toInt().dec()).substring(start.toInt(), end.toInt())
}
