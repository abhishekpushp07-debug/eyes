package studio.ui.phone

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.kernel.StoryInstant
import studio.ui.phone.lock.LockWidget
import studio.ui.phone.lock.LockWidgets
import studio.ui.phone.lock.WidgetSelection
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class LockWidgetsTest {
    private val countdown = LockWidget.Countdown("Due", StoryInstant(1_441L))
    private val widgets = LockWidgets({ key, value -> "$key $value" }, { label, minutes -> "$label $minutes" })

    @Test
    fun storyMinuteAcrossMidnightAndConditionRemoval() =
        runBlocking {
            val input = WidgetSelection(StoryInstant(1_439L), listOf(countdown))
            val next = input.copy(minute = StoryInstant(1_440L))
            val gone = next.copy(visible = emptyList())
            val actual = widgets.observe(flowOf(input, input, next, next, gone, gone)).toList()
            assertEquals(listOf(listOf("Due 2"), listOf("Due 1"), emptyList()), actual)
        }

    @Test
    fun noNegativeTimeAndOnlyTwoVisibleSlots() {
        val line = LockWidget.Line("Value", "7")
        val input = WidgetSelection(StoryInstant(1_445L), listOf(countdown, line, line))
        assertEquals(listOf("Due 0", "Value 7"), widgets.project(input))
        assertEquals(listOf("Value 7"), widgets.project(input.copy(minute = null)))
    }
}
