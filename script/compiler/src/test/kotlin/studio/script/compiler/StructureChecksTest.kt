package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.check.StructureChecks
import studio.script.compiler.report.Stats
import studio.script.compiler.resolve.SeasonTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class StructureChecksTest {
    private val source = storySource()
    private val original = storyTree(source)
    private val keywords = assertNotNull(Stats.proofKeywords(source.titleDir.resolve("rules.toml")).getOrNull())

    @Test
    fun everyStructuralRulePassesAcrossAllSixEpisodes() {
        val results = StructureChecks.check(original, keywords)
        assertEquals(STRUCTURE_RESULTS, results.size)
        assertTrue(results.all { it.passed })
        assertTrue(results.filter { it.id == "hook" }.all { it.severity == Severity.WARNING })
    }

    @Test
    fun sixIndependentDamageCases() {
        val first = original.episodes.first()
        val ast = assertNotNull(first.ast)
        val pin = ast.items.filterIsInstance<Item.Pin>().first()
        only("parsed", replace(null))
        only("numbering", replace(ast.copy(number = GAP)))
        only("hook", replace(ast.copy(logline = "Short.")))
        only("ending", replace(ast.copy(items = ast.items.dropLast(LAST))))
        only("pin-once.${pin.id.value}", replace(ast.copy(items = listOf(pin) + ast.items)))
        val items =
            ast.items.map { item ->
                if (item is Item.Choice) item.copy(options = item.options.take(SINGLE)) else item
            }
        val title = replace(ast.copy(items = items))
        only("proof-options", title)
    }

    private fun replace(ast: EpisodeAst?): SeasonTree {
        val first = original.episodes.first().copy(ast = ast)
        return original.copy(episodes = listOf(first) + original.episodes.drop(SINGLE))
    }

    private fun only(
        id: String,
        tree: SeasonTree,
    ) {
        val failures = StructureChecks.check(tree, keywords).filterNot { it.passed }
        assertEquals(listOf(id), failures.map { it.id })
    }

    private companion object {
        const val STRUCTURE_RESULTS = 68
        const val GAP = 8
        const val LAST = 1
        const val SINGLE = 1
    }
}
