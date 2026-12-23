package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.compare.ComparePick

class ComparePickTest {
    @Test
    fun modifyingThePublishedListCannotIntroduceAnUnseenCandidate() {
        val revealed = mutableListOf("one", "two")
        val picker = ComparePick(revealed, setOf(Unit)) { Unit }
        revealed.add("hidden")
        assertThrows(UnsupportedOperationException::class.java) {
            (picker.candidates as MutableList<String>).add("hidden")
        }
        assertFalse(picker.pick("hidden"))
        assertEquals(listOf("one", "two"), picker.candidates)
    }

    @Test
    fun confirmationUsesTheRevealedInstanceEvenWhenAnOlderCopyHasTheSameId() {
        val current = String(charArrayOf('x'))
        val earlier = String(charArrayOf('x'))
        val picker = ComparePick(listOf(current), setOf(Unit)) { Unit }
        assertTrue(picker.pick(earlier))
        val pick = checkNotNull(picker.selected)
        assertTrue(picker.confirm(pick) { submitted -> assertTrue(submitted === current) })
        assertFalse(picker.confirm(pick) { error("duplicate") })
    }

    @Test
    fun swappingAndChoosingUnlistedItemsStayIndependentOfWriterOptions() {
        val files = listOf("file-a", "file-b")
        val picker = ComparePick(files + "pin-a", setOf("file")) { it.substringBefore('-') }
        val submitted = mutableListOf<String>()
        assertEquals(files, picker.candidates)
        assertFalse(picker.pick("pin-a"))
        assertTrue(picker.pick(files.first()))
        val earlier = checkNotNull(picker.selected)
        assertTrue(picker.pick(files.last()))
        assertFalse(picker.confirm(earlier, submitted::add))
        assertTrue(submitted.isEmpty())
        assertTrue(picker.confirm(checkNotNull(picker.selected), submitted::add))
        assertTrue(picker.pick(files.first()))
        assertFalse(picker.confirm(earlier, submitted::add))
        assertTrue(picker.confirm(checkNotNull(picker.selected), submitted::add))
        assertEquals(files.reversed(), submitted)
    }
}
