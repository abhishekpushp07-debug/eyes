package studio.ui.hub

import org.junit.Test
import studio.kernel.TitleId
import kotlin.test.assertEquals

internal class UnavailableTitleTest {
    @Test
    fun fallbackSeparatesWordsAndPreservesNumbers() {
        val id = TitleId("late-train-24")
        val title = UnavailableTitle(id, BootProblem.RETRY)

        assertEquals("Late Train 24", title.displayName)
        assertEquals(id, title.id)
    }
}
