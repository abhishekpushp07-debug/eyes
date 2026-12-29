package studio.ui.phone

import org.junit.Test
import studio.engine.query.ThreadBirth
import studio.engine.query.ThreadBirth.Position
import studio.engine.query.ThreadBirth.Reveal
import studio.kernel.AppId
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.notify.AppTones
import studio.ui.phone.notify.AppTones.Arrival
import studio.ui.phone.notify.AppTones.Source
import studio.ui.phone.notify.NoticeHaptic
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Compile alongside both drafts only in this check. Neither production module imports the other. */
@Suppress("MagicNumber")
class ThreadBirthTonesTest {
    private val group = ThreadId("room")
    private val direct = ThreadId("new")
    private val cues = NotifyCues()
    private val sounds = mutableListOf<String>()
    private val pulses = mutableListOf<NoticeHaptic>()

    @Test fun oneStrangerAttemptAcrossAnInterruptedFiveArrivalBurst() {
        val history = mutableListOf(Reveal(Position(1, 0), group))
        var threads = assertNotNull(ThreadBirth.resume(history).getOrNull())
        val tones = assertNotNull(AppTones.create(2, setOf("stranger"), stranger = "stranger").getOrNull())
        lateinit var live: AppTones.Live
        live = tones.resume(0, {
            sounds += it
            if (it == "stranger") live.interrupt()
        }, pulses::add)
        for (seq in 1..6) {
            val isPrivate = seq != 1 && seq != 4
            val item = Reveal(Position(1, seq), group, if (isPrivate) direct else null)
            history += item
            val emission = assertNotNull(threads.reveal(item).getOrNull())
            threads = emission.next
            val row = emission.rows.first()
            val arrival = if (isPrivate) {
                Arrival(seq.toLong(), Source.MESSAGES, AppId("inbox"), fresh = row.fresh)
            } else {
                Arrival(seq.toLong(), Source.CHAT, AppId("chat"), fresh = row.fresh)
            }
            val kind = if (isPrivate) NoticeKind.DIRECT else NoticeKind.GROUP
            val now = if (seq == 6) 1_900L else 900L + (seq - 1) * 20
            live.arrive(arrival, now) { cues.resolve(kind, Situation.LOCKED, Ringer.NORMAL) }
            if (seq == 2) {
                threads = assertNotNull(ThreadBirth.resume(history).getOrNull())
                assertEquals(Outcome.Ok(null), threads.reveal(item))
                live = tones.resume(seq.toLong(), sounds::add, pulses::add)
                live.arrive(arrival, now) { error("replayed stranger") }
            }
            if (seq == 5) assertEquals(listOf(Sounds.receiveOther, "stranger"), sounds)
        }
        assertEquals(listOf(Sounds.receiveOther, "stranger", Sounds.receive), sounds)
        val pair = NoticeHaptic.PAIR
        val locked = NoticeHaptic.LONG_SOFT
        assertEquals(listOf(locked, pair, locked, pair, pair), pulses)
    }
}
