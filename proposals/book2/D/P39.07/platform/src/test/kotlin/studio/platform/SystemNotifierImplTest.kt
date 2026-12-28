package studio.platform

import org.junit.Assert.*
import org.junit.Test
import studio.platform.notify.ArrivalNotification
import studio.platform.notify.PublicArrival
import studio.platform.notify.SystemNotifierImpl

class SystemNotifierImplTest {
    private val a = ArrivalNotification("a", "s", "x", PublicArrival("t", "p"))
    private var channels = 0
    private val posted = mutableListOf<ArrivalNotification>()
    private val cancelled = mutableListOf<String>()
    private val host = SystemNotifierImpl({ channels++ }, { posted.add(it) }, { cancelled.add(it) })

    @Test fun firstScheduleCreatesChannelOnlyAndPublicViewHasNoPrivateFields() {
        assertEquals(0, channels)
        val send = host.schedule(a)
        val other = host.schedule(a.copy(titleId = "b"))
        assertEquals(1, channels)
        assertTrue(posted.isEmpty())
        repeat(2) { send() }
        val notice = posted.single()
        assertEquals("s", notice.sender)
        assertEquals("x", notice.line)
        assertEquals("t", notice.subText)
        assertTrue(notice.privateVisibility)
        assertEquals(PublicArrival("t", "p"), notice.publicVersion)
        assertNull(notice.category)
        assertNull(notice.shortcutId)
        host.opened("a")
        assertEquals(listOf("a"), cancelled)
        other()
        assertEquals(listOf("a", "b"), posted.map { it.titleId })
    }

    @Test fun openingOrEqualReplacementInvalidatesTheOldReceiver() {
        val old = host.schedule(a)
        val fresh = host.schedule(a)
        old()
        assertTrue(posted.isEmpty())
        fresh()
        val last = host.schedule(a.copy())
        host.opened("a")
        last()
        assertEquals(listOf(a), posted)
    }

    @Test fun uncertainHandoffAndNestedUseCannotSendTwice() {
        lateinit var release: () -> Unit
        val target = SystemNotifierImpl({}, {
            posted.add(it)
            release()
            throw java.io.IOException()
        }, {})
        release = target.schedule(a)
        assertThrows(java.io.IOException::class.java) { release() }
        release()
        assertEquals(listOf(a), posted)
    }
}
