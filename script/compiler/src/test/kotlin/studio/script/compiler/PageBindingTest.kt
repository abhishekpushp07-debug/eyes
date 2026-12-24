package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Binder
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PageBindingTest {
    private val source = storySource("_fixtures/mini")
    private val tree = storyTree(source)
    private val SeasonTree.bindingProblems get() = problems - tree.problems.toSet()
    private val answers =
        checkNotNull(tree.episodes.first().ast).items.filterIsInstance<Item.LedgerLine>().flatMap {
            it.answers
        }
    private val words = answers + "Other"

    private fun page(
        number: Int,
        bank: List<String>,
    ) = "[[page]]\nindex=$number\nbank=" + bank.joinToString(prefix = "[", postfix = "]") { "'$it'" } + "\n"

    private fun bind(text: String) = Binder.apply(tree, mapOf(FIRST to bindingFile(text)))

    @Test
    fun acceptsOnlyBanksWithAllTheAnswersAndUsesTheirOrder() {
        assertTrue(answers.isNotEmpty())
        val invalid = bind(page(FIRST, listOf("Other")))
        assertEquals(ProblemCode.BIND_INVALID, invalid.bindingProblems.single().code)
        val valid = bind(page(FIRST, words))
        assertEquals(tree.problems, valid.problems)
        assertEquals(
            words,
            storyPacks(source, valid)
                .first()
                .pages
                .single()
                .bank,
        )
    }

    @Test
    fun rejectsAnOutOfRangePage() {
        assertEquals(ProblemCode.BIND_INVALID, bind(page(FIRST.inc(), words)).bindingProblems.single().code)
    }

    @Test
    fun duplicatePagesAndPapersAreErrors() {
        val bindings =
            listOf(
                page(FIRST, words),
                "[[doc]]\nid='sample'\ntemplate='letter'\npages=['Page']\n",
                "[[log]]\nid='sample'\nrows=[{time='12:01',text='Open'}]\n",
                "[[info]]\nthread='nell'\n",
            )
        for (binding in bindings) {
            val issue = bind(binding + binding).bindingProblems.single()
            assertEquals(Severity.ERROR, issue.severity)
            assertEquals(ProblemCode.BIND_DUPLICATE_KEY, issue.code)
        }
    }

    @Test
    fun unmatchedBindingFileNamesWarnEvenWhenNoEpisodeHasABinding() {
        val names = listOf("e01.bind.toml", "E1.bind.toml", "e9.bind.toml")
        val paths = names.map { source.titleDir.resolve("seasons/s1/$it") }
        val files = TitleSource(source.titleDir, source.manifest, source.cast, emptyMap(), paths)
        val warnings = Binder.bind(files, tree).bindingProblems
        assertTrue(warnings.all { it.severity == Severity.WARNING && it.code == ProblemCode.BIND_INVALID })
        assertEquals(names, warnings.map { it.ref?.file?.substringAfterLast('/') })
    }

    private companion object {
        const val FIRST = 1
    }
}
