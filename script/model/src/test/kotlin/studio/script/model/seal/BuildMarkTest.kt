package studio.script.model.seal

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BuildMarkTest {
    @Test
    fun readsWhatAPersonTypes() {
        val mark = assertNotNull(BuildMark.of("K7QF2M10"))
        for (typed in listOf("k7qf-2m10", " K7QF 2M10 ", "K7QF\u20132MIO", "k7qf2mlo")) {
            assertEquals(mark, BuildMark.of(typed), typed)
        }
        assertEquals("K7QF-2M10", mark.toString())
    }

    @Test
    fun refusesWhatIsNoMark() {
        for (typed in listOf(
            "",
            "K7QF-2M1",
            "K7QF-2M10-5",
            "K7QF-2MU0",
            "K7QF_2M10",
            "K7QF.2M1",
            "\u0967234567\u0968",
        )) {
            assertNull(BuildMark.of(typed), typed)
        }
    }

    @Test
    fun everyRandomByteGivesAReadableSign() {
        for (value in Byte.MIN_VALUE..Byte.MAX_VALUE) {
            val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { value.toByte() })
            assertEquals(mark, BuildMark.of(mark.shown))
        }
    }
}
