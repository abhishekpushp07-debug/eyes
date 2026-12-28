package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.screen.*
import studio.apps.calls.screen.CallLapse.*
import studio.engine.session.CallFact.LengthOnly
import studio.engine.session.CallSelector
import studio.engine.session.CallState

internal class CallLapseTest {
    private val event = LengthOnly("l", "a", 0, 400, "n")
    private val revealed = mutableListOf<LengthOnly>()
    private val issuer = CallLapse { revealed.add(it) }

    @Test fun virtualTimeEasesToSixFortyAndRevealsOnlyAfterEnd() {
        val grant = assertNotNull(issuer.authorize(event, true))
        val host = assertNotNull(issuer.attach(grant, event))
        val values = mutableSetOf<String>()
        repeat(40) {
            val frame = assertNotNull(host.frame(false))
            assertTrue(frame.roomTone)
            values.add(frame.time)
            if (it == 0) assertEquals("0:00", frame.time)
            if (it == 20) assertEquals("5:00", frame.time)
            host.advance(if (it == 39) 99 else 100)
        }
        assertTrue(values.size >= 10)
        assertEquals("6:39", host.frame(false)?.time)
        assertTrue(revealed.isEmpty())
        host.advance(1)
        assertNull(host.frame(false))
        val fact = revealed.single()
        assertEquals(Ended("s", "6:40", NarrationRow("n")), fact.ended("s"))
        assertEquals(CallState.Ended("a", 400, "n"), CallSelector().apply { accept(fact) }.call)
    }

    @Test fun reducedMotionDoesNotPublishEarlyOrAddSoundOrNarration() {
        val silent = event.copy(note = null)
        val host = assertNotNull(issuer.attach(issuer.authorize(silent, false, 2000), silent))
        assertEquals(Connected("6:40", false), host.frame(true))
        host.advance(1999)
        assertTrue(revealed.isEmpty())
        host.advance(1)
        assertNull(revealed.single().ended("s").narration)
    }

    @Test fun detachRetainsTheLastMillisecondAndRejectsAnotherOrigin() {
        val grant = assertNotNull(issuer.authorize(event, false))
        assertNull(issuer.attach(null, event))
        assertNull(issuer.attach(Grant(event, false), event))
        assertNull(issuer.attach(grant, event.copy(time = 1)))
        val old = assertNotNull(issuer.attach(grant, event))
        old.advance(3999)
        assertNull(issuer.attach(grant, event))
        old.detach()
        val fresh = assertNotNull(issuer.attach(grant, event.copy()))
        old.advance(hurry = true)
        assertNull(old.frame(false))
        assertEquals("6:39", fresh.frame(false)?.time)
        assertTrue(revealed.isEmpty())
        fresh.advance(1)
        assertEquals(listOf(event), revealed)
    }

    @Test fun actualZeroAndZeroSampleDoNotHurryOrReissueOnUncertainDelivery() {
        lateinit var host: Window
        val writer = CallLapse {
            revealed.add(it)
            host.advance(hurry = true)
            error("uncertain")
        }
        val zero = event.copy(seconds = 0)
        val grant = assertNotNull(writer.authorize(zero, false))
        host = assertNotNull(writer.attach(grant, zero))
        host.advance(0)
        assertEquals("0:00", host.frame(false)?.time)
        assertTrue(revealed.isEmpty())
        assertFailsWith<IllegalStateException> { host.advance(hurry = true) }
        for (copy in listOf(zero.copy(), zero.copy())) {
            assertNull(writer.attach(grant, copy))
            assertNull(writer.authorize(copy, false))
        }
        assertEquals(listOf(zero), revealed)
    }

    @Test fun withdrawalAndExtremeDurationNeverLeakATerminalFact() {
        val max = event.copy(seconds = Int.MAX_VALUE)
        val grant = assertNotNull(issuer.authorize(max, true, 8000))
        val host = assertNotNull(issuer.attach(grant, max))
        host.advance(7999)
        assertEquals("35791394:07", host.frame(true)?.time)
        assertEquals("35791393:33", host.frame(false)?.time)
        issuer.withdraw(grant)
        host.advance(Long.MAX_VALUE)
        assertNull(issuer.attach(grant, max))
        assertNull(issuer.authorize(max, true))
        assertTrue(revealed.isEmpty())
    }
}
