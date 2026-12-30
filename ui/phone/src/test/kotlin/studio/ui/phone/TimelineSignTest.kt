package studio.ui.phone

import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.signOf
import kotlin.test.Test
import kotlin.test.assertSame

class TimelineSignTest {
    /** A question that is answered on the line of the night shows the thread, and not the pin of all others. */
    @Test
    fun aQuestionOnTheLineShowsTheThread() = assertSame(Icons.Thread, signOf("timeline"))
}
