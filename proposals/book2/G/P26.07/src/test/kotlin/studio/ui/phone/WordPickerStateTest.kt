package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.ui.phone.pick.WordPickerState

class WordPickerStateTest {
    private val words = listOf("a", "b", "c", "d")

    @Test fun everyPairPreservesReadingOrder() {
        for (first in words.indices) for (last in words.indices) {
            val picker = WordPickerState(words)
            assertNull(picker.selected())
            picker.tap(first)
            assertEquals(words[first], picker.selected())
            picker.tap(last)
            val range = minOf(first, last)..maxOf(first, last)
            assertEquals(range, picker.range)
            assertEquals(words.slice(range).joinToString(" "), picker.selected())
        }
    }

    @Test fun dragReversesAcrossWrappedRowsWithoutLosingAnchor() {
        val picker = WordPickerState(words)
        picker.tap(0)
        picker.beginDrag(2)
        picker.dragTo(0)
        assertEquals("a b c", picker.selected())
        picker.dragTo(3)
        assertEquals("c d", picker.selected())
        picker.tap(1)
        assertEquals("b", picker.selected())
    }

    @Test fun untouchedAndInvalidPointersNeverMakeSelections() {
        val picker = WordPickerState(words)
        picker.tap(-1)
        picker.dragTo(words.size)
        picker.beginDrag(Int.MAX_VALUE)
        assertNull(picker.range)
        val empty = WordPickerState(emptyList())
        empty.tap(0)
        assertNull(empty.selected())
    }

    @Test fun thirtyChangesRetainOneImmutableTokenList() {
        val source = words.toMutableList()
        val picker = WordPickerState(source)
        val fixed = picker.words
        source.clear()
        repeat(30) { i ->
            picker.dragTo(i % words.size)
            assertSame(fixed, picker.words)
            assertEquals(words, picker.words)
        }
    }
}
