package studio.ui.phone

import java.time.LocalTime
import kotlin.test.*
import studio.services.core.access.*
import studio.ui.hub.live.*

class IdleRowTest {
    @Test fun oneDisplayChangeAtDeadlineAfterAQuietMinute() {
        var now = 0L
        val policy = AccessPolicy { now }
        val title = TitleSnapshot(Handover.Next, Pace.Live, Gate(60_000, WaitReason.NextDay))
        val cadence = ChoiceCadence(true, Pace.Live, LocalTime.NOON, LocalTime.of(22, 0), LocalTime.of(7, 0))
        val meter = IdleMeter { now }
        var visit: Visit? = null
        var formats = 0
        val row = WaitingRow({
            val access = policy.access(title)
            if (visit?.access != access) {
                visit = Visit("fixture", Surface.TitlePage, 1, access, cadence, NotificationPermission.Disabled)
            }
            visit
        }, {
            formats++
            it.toString()
        }, { error("unexpected open") })
        var display: WaitingRow.Display? = null
        fun observe() {
            val next = assertNotNull(row.observe())
            if (next !== display) {
                display = next
                meter.recomposed()
                meter.drewFrame()
            }
        }
        observe()
        assertIs<EpisodeAccess.Waiting>(display?.access)
        fun advance(ms: Long) {
            repeat(ms.toInt()) {
                now++
                observe()
            }
        }
        meter.hold(Rest.TITLE_WAITING, 5_000, ::advance)
        meter.hold(Rest.TITLE_WAITING, 54_999, ::advance)
        advance(1)
        assertSame(EpisodeAccess.Ready, display?.access)
        assertEquals(1, formats)
        assertEquals(2, meter.recompositions)
        assertEquals(2, meter.frames)
    }
}
