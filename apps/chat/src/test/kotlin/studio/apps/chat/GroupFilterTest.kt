package studio.apps.chat

import kotlinx.coroutines.runBlocking
import studio.apps.chat.info.GroupFilter
import studio.apps.chat.info.GroupInfo
import studio.apps.chat.info.InfoLine
import studio.apps.chat.info.InfoSection
import studio.apps.chat.info.InfoTarget
import studio.apps.chat.list.ThreadLabel
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class GroupFilterTest {
    private val filter = GroupFilter(EmptyCoroutineContext)
    private val thread = ThreadLabel(ThreadId("private"), ThreadKind.GROUP, "Dispatch")
    private val target = InfoTarget("hidden")
    private val masked = InfoLine("•••• 42", listOf("Added 09:13"), target)
    private val other = InfoLine("Café")
    private val heading = InfoSection("Workers", listOf(masked, other))
    private val page = GroupInfo(thread, "Created", "Delivery", listOf(heading))

    @Test
    fun exactRenderedLabelsAreIndexedWithoutIdentifiersAndClearInPageOrder() =
        runBlocking {
            val find = filter.forPage(page)
            assertEquals(listOf(masked), find("09:13").toList())
            assertEquals(listOf(other), find("cafe").toList())
            assertTrue(find("hidden").isEmpty())
            assertTrue(find("private").isEmpty())
            val shown = listOf("Dispatch", "Created", "Delivery", "Workers", masked.text, other.text)
            assertEquals(shown, find("").map { it.text })
        }

    @Test
    fun replacedPageHasNoEarlierLabelsEvenAfterClearingTheFilter() =
        runBlocking {
            val earlier = filter.forPage(page)
            assertEquals(target, earlier("added").single().target)
            val current = filter.forPage(GroupInfo(thread, "Created", null, emptyList()))
            assertTrue(current("added").isEmpty())
            assertTrue(current("delivery").isEmpty())
            assertEquals(listOf(thread.title, "Created"), current(" ").map { it.text })
        }
}
