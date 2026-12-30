package studio.script.compiler.report

import org.junit.Test
import studio.script.compiler.bind.THREADS
import studio.script.compiler.bind.WrittenTitle
import kotlin.test.assertContains
import kotlin.test.assertNotNull

internal class OpenThreadsTest {
    /** Two flags keep the promise, so there are three kinds of road on which it stays open. The writer needs all of them. */
    @Test
    fun aPromiseIsNamedOpenOnEveryRoadThatLeavesIt() {
        val copy = "'e3 message(floor, 08:31, \"I found the copy\")'"
        val both = "'e4 message(floor, 08:52, \"The folder is back, and so is Sedge\")'"
        val title = WrittenTitle().change(THREADS, copy to both)
        val page = assertNotNull(OpenThreads.page(title.source, listOf(title.season())))
        assertContains(page, "kept e4 line 29 · open on the road -SHOP and on -QUIET and on -QUIET-SHOP. For example:")
    }
}
