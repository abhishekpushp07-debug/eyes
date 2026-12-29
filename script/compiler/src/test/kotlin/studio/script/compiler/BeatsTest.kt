package studio.script.compiler

import studio.kernel.ContactId
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Segment
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class BeatsTest {
    @Test
    fun allSegmentsMatchTheReference() {
        val fixture = AstFixture.load()
        val source = fixture.source
        val grammar = EventGrammar(source.manifest)
        val beats = Beats(source.manifest, source.cast, grammar, fixture.episodes)
        val rows = mutableListOf<String>()
        for (episode in fixture.episodes) {
            var context: Context = Context.InScene
            for (item in episode.items) {
                if (item is Item.ThreadSwitch) {
                    context = Context.InThread(assertNotNull(source.cast.thread(item.name)).id)
                }
                if (item is Item.Event && grammar.classify(item.text).kind == EventKinds.LEDGER_OPEN) {
                    context = Context.InScene
                }
                if (item is Item.Choice) {
                    val prefix = episode.number.toString() + "\t" + item.ref.line + "\t"
                    val segments =
                        item.options.flatMap {
                            beats.split(it.outcome, context).also { parts ->
                                assertSpeakers(parts, source.cast)
                            }
                        }
                    rows.addAll(segments.map { prefix + it.kind + "\t" + spelling(it) })
                }
            }
        }
        val expected =
            Fixtures
                .read("titles/_fixtures/golden/tareekh/beats.tsv")
                .trimEnd()
                .lines()
                .drop(HEADER)
        assertEquals(TOTAL, rows.size)
        assertTrue(rows == expected, "Mismatch at segment " + rows.indices.firstOrNull { rows[it] != expected[it] })
    }

    @Test
    fun aForeignSpeakerEndsThePreviousSpeakersTurn() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val context = Context.InThread(assertNotNull(source.cast.thread("Nell")).id)
        val parts = Beats(source.manifest, source.cast).split("""Nell: "One" · Kit: "Two" · "Three"""", context)
        assertEquals(listOf("say", "narration.foreign", "say.cont"), parts.map { it.kind })
        assertEquals(listOf(ContactId("nell"), null, null), parts.map { it.speaker })
    }

    @Test
    fun speechInBentQuotesIsSpeechAndNarrationKeepsItsLetters() {
        val source = AstFixture.load("titles/_fixtures/mini").source
        val context = Context.InThread(assertNotNull(source.cast.thread("Nell")).id)
        val beats = Beats(source.manifest, source.cast)
        val straight = """Nell: "One · two" She waits. · "Three" · A minute later: "Four" · It is late. Nell: "Five""""
        val parts = beats.split(straight, context)
        assertEquals(listOf("say", "narration", "say.cont", "say.led", "narration", "say"), parts.map { it.kind })
        assertEquals(parts, beats.split(straight.replace(Regex("\"([^\"]+)\""), "“$1”"), context))
        val sign = "The sign says “Closed · back soon” in red"
        assertEquals(listOf(sign), beats.split(sign, context).map { it.text })
    }

    @Test
    fun directSpeechCanHaveANarrativeTail() {
        val source = AstFixture.load().source
        val context = Context.InThread(assertNotNull(source.cast.thread("Ratan Bhatia")).id)
        val input = authorExcerpt("e1:134:95:172")
        val parts = Beats(source.manifest, source.cast).split(input, context)
        assertEquals(listOf("say", "narration"), parts.map { it.kind })
    }

    private fun assertSpeakers(
        parts: List<Segment>,
        cast: Cast,
    ) {
        var last: ContactId? = null
        for (part in parts) {
            val speaker =
                when (part.kind) {
                    "say.me" -> cast.contacts.single { it.kind == ContactKind.ME }.id
                    "say" -> assertNotNull(cast.resolve(assertNotNull(part.alias))).id
                    "say.cont", "say.led" -> last
                    else -> null
                }
            assertEquals(speaker, part.speaker, part.kind)
            if (part.kind != "narration" && part.kind != "sys") last = speaker
        }
    }

    private fun spelling(s: Segment): String =
        when (s.kind) {
            "say", "say.me" -> s.alias + ": \"" + s.text + "\""
            "say.cont" -> "\"" + s.text + "\""
            "say.led" -> s.lead + ": \"" + s.text + "\""
            else -> s.text
        }

    private companion object {
        const val HEADER = 1
        const val TOTAL = 407
    }
}

// Coordinates refer to the pinned scripts. Only the local JVM test reads the selected text.
internal fun authorExcerpt(coordinates: String): String {
    val (episode, line, start, end) = coordinates.split(':')
    val script = Fixtures.read("titles/tareekh/seasons/s1/$episode.txt")
    return script.lineSequence().elementAt(line.toInt().dec()).substring(start.toInt(), end.toInt())
}
