package studio.app

import org.junit.Test
import studio.kernel.TitleId
import kotlin.test.assertEquals

internal class SoloRootTest {
    @Test
    fun soloGoesStraightToItsOnlyPackEvenAfterProcessDeath() {
        val id = TitleId("mini")
        val expected = RootState.Booting(id)
        assertEquals(expected, initialRoot(id, null))
        assertEquals(expected, initialRoot(id, "previous"))
        assertEquals(RootState.Hub(), initialRoot(null, null))
        if (BuildConfig.SOLO_TITLE == id.value) assertEquals(expected, initialRoot(soloTitle, "previous"))
    }
}
