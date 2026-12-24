package studio.app

import org.junit.Test
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class UnavailableLibraryTest {
    @Test
    fun failedCatalogReadDoesNotReportAnUninstalledTitle() {
        val library = unavailableLibrary(null)
        assertNull(library.message)
        assertNull(library.failedTitle)
        val id = TitleId("fixture")
        val solo = unavailableLibrary(id)
        assertEquals(id, solo.failedTitle)
        assertEquals("This story couldn’t open.", solo.message)
        assertNull(solo.savedId)
    }
}
