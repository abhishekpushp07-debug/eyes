package studio.script.compiler

import kotlinx.serialization.json.Json
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.parse.RawEpisode
import studio.script.compiler.parse.RawItem
import studio.script.compiler.parse.RawJson
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class ParserParityTest {
    @Test
    fun sixCompleteTreesMatchTheReference() {
        val episodes = List(EPISODES) { index -> checkEpisode(index.inc()) }
        val items = episodes.flatMap { it.items }
        assertEquals(MESSAGES, items.count { it is RawItem.Message })
        assertEquals(EVENTS, items.count { it is RawItem.Event })
        assertEquals(PINS, items.count { it is RawItem.Pin })
        val choices = items.filterIsInstance<RawItem.Choice>()
        assertEquals(PROMPTS, choices.size)
        assertEquals(OPTIONS, choices.sumOf { it.options.size })
        assertEquals(LEDGER, items.count { it is RawItem.LedgerLine })
        assertEquals(NOTIFICATIONS, items.count { it is RawItem.Notif })
        assertEquals(BRANCHES, items.count { it is RawItem.BranchOpen })
        assertEquals(BRANCHES, items.count { it is RawItem.BranchClose })
    }

    private fun checkEpisode(number: Int): RawEpisode {
        val file = "titles/tareekh/seasons/s1/e$number.txt"
        val parsed = EpisodeParser.parse(Lexer.lines(Fixtures.read(file)), file)
        assertEquals(emptyList(), parsed.problemsOrEmpty().map { it.code to it.ref })
        val raw = assertNotNull(parsed.getOrNull())
        val fixture = "titles/_fixtures/golden/tareekh/e$number.items.json"
        val expected = Json.parseToJsonElement(Fixtures.read(fixture))
        val actual = Json.parseToJsonElement(RawJson.dump(raw, ledgerKind = "khata"))
        // Never print the full reference tree, which includes private notes.
        assertTrue(expected == actual, "Episode $number differs from its reference tree")
        return raw
    }

    private companion object {
        const val EPISODES = 6
        const val MESSAGES = 474
        const val EVENTS = 131
        const val PINS = 35
        const val PROMPTS = 90
        const val OPTIONS = 254
        const val LEDGER = 14
        const val NOTIFICATIONS = 6
        const val BRANCHES = 89
    }
}
