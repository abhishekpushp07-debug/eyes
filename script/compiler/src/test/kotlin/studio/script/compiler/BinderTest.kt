package studio.script.compiler

import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Binder
import studio.script.compiler.report.Coverage
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

internal class BinderTest {
    private companion object {
        const val NONE = 0
    }

    @Test
    fun emptyFilesKeepLevelZeroPacksIdentical() {
        val source = storySource()
        val tree = storyTree(source)
        val empty = bindingFile("")
        val bound = Binder.apply(tree, tree.episodes.associate { it.number to empty })
        assertEquals(storyPacks(source, tree), storyPacks(source, bound))
        val report = Coverage.markdown(bound)
        assertEquals(tree.episodes.map { Coverage(it.number, NONE, NONE, NONE, NONE) }, Coverage.measure(bound))
        for (episode in tree.episodes) {
            episode.ast?.items.orEmpty().filterIsInstance<Item.Choice>().forEach {
                assertContains(report, "line " + it.ref.line)
            }
        }
    }
}
