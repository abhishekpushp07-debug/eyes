package studio.apps.chat

import studio.apps.chat.gesture.SwipeAxis
import studio.apps.chat.gesture.SwipeReply
import kotlin.test.Test
import kotlin.test.assertEquals

// Physical gesture distances are in dp.
@Suppress("MagicNumber")
class SwipeReplyTest {
    @Test
    fun replyArmsAtExactlyFiftySixInBothDirections() {
        for (outgoing in listOf(false, true)) {
            val direction = if (outgoing) -1f else 1f
            var ticks = 0
            var replies = 0
            val swipe = SwipeReply(outgoing, { ticks++ }, { replies++ })
            swipe.begin(false)
            swipe.move(55f * direction, 0f)
            assertEquals(0, ticks)
            swipe.move(56f * direction, 0f)
            assertEquals(1, ticks)
            swipe.end()
            assertEquals(1, replies)
        }
    }

    @Test
    fun armOnceRespectDirectionAndCancelOnRetreat() {
        var ticks = 0
        var replies = 0
        val swipe = SwipeReply(false, { ticks++ }, { replies++ })
        swipe.begin(false)
        assertEquals(SwipeAxis.UNDECIDED, swipe.move(8f, 4f))
        assertEquals(SwipeAxis.BUBBLE, swipe.move(60f, 5f))
        swipe.move(140f, 10f)
        assertEquals(72f, swipe.shiftDp)
        swipe.end()
        swipe.end()
        assertEquals(1, ticks)
        assertEquals(1, replies)
        swipe.begin(false)
        swipe.move(40f, 2f)
        swipe.end()
        swipe.begin(false)
        swipe.move(60f, 0f)
        swipe.move(20f, 0f)
        swipe.end()
        assertEquals(1, replies)
    }

    @Test
    fun diagonalAndEdgeGesturesNeverArm() {
        val swipe = SwipeReply(true, { error("tick") }, { error("reply") })
        swipe.begin(false)
        assertEquals(SwipeAxis.LIST, swipe.move(-12f, 12f))
        assertEquals(SwipeAxis.LIST, swipe.move(-72f, 15f))
        swipe.end()
        swipe.begin(true)
        assertEquals(SwipeAxis.LIST, swipe.move(-72f, 0f))
        swipe.end()
    }
}
