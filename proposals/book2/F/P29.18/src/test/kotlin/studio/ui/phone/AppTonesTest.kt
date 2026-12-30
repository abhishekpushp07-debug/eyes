package studio.ui.phone

import org.junit.Test
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.notify.AppTones
import studio.ui.phone.notify.AppTones.Arrival
import studio.ui.phone.notify.AppTones.Source
import studio.ui.phone.notify.NoticeHaptic
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeSound
import studio.ui.phone.notify.NotifyCue
import studio.ui.phone.notify.NotifyCues
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class AppTonesTest {
    private val app = AppId("inbox")
    private val contact = ContactId("one")
    private val chat = Arrival(0, Source.CHAT, AppId("chat"))
    private val message = Arrival(1, Source.MESSAGES, app)
    private val cues = NotifyCues()
    private val default = cues.resolve(NoticeKind.DIRECT, Situation.ELSEWHERE, Ringer.NORMAL)
    private val sounds = mutableListOf<String>()
    private val pulses = mutableListOf<NoticeHaptic>()

    private fun tones(limit: Int = 5) = assertNotNull(AppTones.create(limit).getOrNull())

    private fun AppTones.start(through: Long = -1) = resume(through, sounds::add, pulses::add)

    @Test fun directArrivalsUseDistinctStudioCuesAndPatterns() {
        val live = tones().start()
        live.arrive(chat, 0) { default }
        live.arrive(message, 0) { default }
        assertEquals(listOf("ui.notify", "ui.receive"), sounds)
        assertEquals(listOf(NoticeHaptic.SOFT, NoticeHaptic.PAIR), pulses)
    }

    @Test fun messagesHaveTheirOwnCueEvenNextToAChatGroupOnTheLockScreen() {
        val live = tones().start()
        live.arrive(chat, 0) { cues.resolve(NoticeKind.GROUP, Situation.LOCKED, Ringer.NORMAL) }
        live.arrive(message, 1) { cues.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.NORMAL) }
        assertEquals(listOf(Sounds.receiveOther, Sounds.receive), sounds)
        assertEquals(listOf(NoticeHaptic.LONG_SOFT, NoticeHaptic.PAIR), pulses)
    }

    @Test fun birthIsAnExceptionThenContactWinsOverAppAndExternalKeepsSystemCue() {
        val mutable = mutableMapOf(app to "custom")
        val custom = setOf("personal", "custom", "new")
        val result = AppTones.create(5, custom, mapOf(contact to "personal"), mutable, "new")
        val live = assertNotNull(result.getOrNull()).start()
        mutable.clear()
        val from = message.copy(sender = contact)
        live.arrive(from.copy(fresh = true), 0) { default }
        live.arrive(from.copy(order = 2), 1) { default }
        live.arrive(message.copy(order = 3), 2) { default }
        val external = from.copy(order = 4, source = Source.EXTERNAL, fresh = true)
        live.arrive(external, 3) { cues.resolve(NoticeKind.APP, Situation.LOCKED, Ringer.NORMAL) }
        assertEquals(listOf("new", "personal", "custom", "ui.notify"), sounds)
        assertEquals(NoticeHaptic.LONG_SOFT, pulses.last())
    }

    @Test fun oneSlidingWindowCoversFiveArrivalsAcrossAppsAndTheSecondBoundary() {
        val live = tones(2).start()
        val counts = listOf(900L, 999L, 1000L, 1300L, 1899L, 1900L, 1999L).mapIndexed { index, time ->
            val next = if (index % 2 == 0) chat else message
            live.arrive(next.copy(order = index.toLong()), time) { default }
            sounds.size
        }
        assertEquals(listOf(1, 2, 2, 2, 2, 3, 4), counts)
        live.arrive(message.copy(order = 7), 1500) { default }
        assertEquals(4, sounds.size)
        assertEquals(8, pulses.size)
    }

    @Test fun interruptedHandoffAndSuppressedArrivalsCannotBeReplayed() {
        val session = assertNotNull(AppTones.create(1, stranger = Sounds.call).getOrNull())
        val first = chat.copy(fresh = true)
        lateinit var live: AppTones.Live
        live = session.resume(-1, {
            sounds += it
            live.arrive(first, 5) { throw AssertionError("reentrant replay") }
            error("lost acknowledgement")
        }, pulses::add)
        assertFailsWith<IllegalStateException> { live.arrive(first, 5) { default } }
        val resumed = session.start()
        resumed.arrive(message, 500) { default }
        resumed.arrive(first, 1100) { error("replayed stranger") }
        resumed.arrive(message, 1100) { error("replayed suppressed arrival") }
        resumed.arrive(chat.copy(order = 2), 1100) { default }
        assertEquals(listOf(Sounds.call, Sounds.notify), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR, NoticeHaptic.SOFT), pulses)
    }

    @Test fun silentAndVibrateChannelsStayMutedWithoutSpendingSoundBudget() {
        val live = tones(1).start()
        live.arrive(chat, 0) { cues.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.SILENT) }
        live.arrive(message, 0) { cues.resolve(NoticeKind.DIRECT, Situation.ELSEWHERE, Ringer.VIBRATE) }
        live.arrive(chat.copy(order = 2), 0) { default }
        tones(0).start().arrive(chat, 0) { default }
        assertEquals(listOf(Sounds.notify), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR, NoticeHaptic.SOFT, NoticeHaptic.SOFT), pulses)
    }

    @Test fun unknownReferencesFailTogetherBeforeAnyInstallation() {
        val result = AppTones.create(1, setOf(""), mapOf(contact to "message.incoming"), mapOf(app to ""), "wrong")
        assertEquals(List(3) { ProblemCode.BIND_CUE_UNKNOWN }, result.problemsOrEmpty().map { it.code })
        assertNull(result.getOrNull())
    }

    @Test fun everyStudioSoundResolvesWithoutSupplyingACatalog() {
        assertEquals(13, Sounds.all.distinct().size)
        for (id in Sounds.all) {
            val session = assertNotNull(AppTones.create(1, apps = mapOf(app to id)).getOrNull())
            session.start().arrive(message, 0) { default }
        }
        assertEquals(Sounds.all, sounds)
    }

    @Test fun explicitNoneKeepsHapticsAndNoTitleCanUnmuteAChannel() {
        val result = AppTones.create(1, contacts = mapOf(contact to "none"), apps = mapOf(app to Sounds.pin))
        val live = assertNotNull(result.getOrNull()).start()
        live.arrive(message.copy(sender = contact), 0) { default }
        live.arrive(message.copy(order = 2), 0) { NotifyCue(null, null) }
        live.arrive(message.copy(order = 3), 0) { NotifyCue(NoticeSound.NOTIFY, null) }
        assertEquals(listOf(Sounds.pin), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR), pulses)
    }

    @Test fun interruptionDuringResolutionSilencesBothChannelsAndDoesNotReserveSound() {
        val session = tones(1)
        val live = session.start()
        live.arrive(chat, 0) {
            live.interrupt()
            default
        }
        assertTrue(sounds.isEmpty() && pulses.isEmpty())
        val next = session.start()
        live.interrupt()
        live.arrive(message.copy(order = 100), 0) { error("retired listener") }
        next.arrive(chat, 0) { error("interrupted replay") }
        next.arrive(message, 0) { default }
        assertEquals(listOf(Sounds.receive), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR), pulses)
    }

    @Test fun interruptionAndImmediateResumeInsideSoundRetiresTheOldVibration() {
        val session = tones(1)
        lateinit var previous: AppTones.Live
        lateinit var current: AppTones.Live
        previous = session.resume(-1, {
            sounds += it
            previous.interrupt()
            current = session.start()
        }, pulses::add)
        previous.arrive(chat, 0) { default }
        assertTrue(pulses.isEmpty())
        current.arrive(chat, 1) { error("old sound") }
        current.arrive(message, 999) { default }
        current.arrive(chat.copy(order = 2), 1000) { default }
        assertEquals(listOf(Sounds.notify, Sounds.notify), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR, NoticeHaptic.SOFT), pulses)
    }

    @Test fun silentArrivalDuringResolutionCancelsTheStaleStrangerWithoutSpendingItsSlot() {
        val session = assertNotNull(AppTones.create(1, stranger = Sounds.call).getOrNull())
        val live = session.start()
        val first = chat.copy(fresh = true)
        live.arrive(first, 0) {
            live.arrive(message, 0) { cues.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.SILENT) }
            default
        }
        assertEquals(emptyList(), sounds)
        assertEquals(emptyList(), pulses)
        live.arrive(first, 1) { error("superseded stranger") }
        live.arrive(message, 1) { error("silent replay") }
        live.arrive(message.copy(order = 2), 1) { default }
        assertEquals(listOf(Sounds.receive), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR), pulses)
    }

    @Test fun vibrateArrivalInsideSoundKeepsOnlyItsOwnPulseAndTheSoundStillCounts() {
        val session = tones(1)
        lateinit var live: AppTones.Live
        live = session.resume(-1, {
            sounds += it
            live.arrive(message, 0) { cues.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.VIBRATE) }
        }, pulses::add)
        live.arrive(chat, 0) { default }
        assertEquals(listOf(NoticeHaptic.PAIR), pulses)
        live.interrupt()
        val next = session.start(1)
        next.arrive(message, 1) { error("restored replay") }
        next.arrive(chat.copy(order = 2), 999) { default }
        assertEquals(listOf(Sounds.notify), sounds)
        next.arrive(message.copy(order = 3), 1000) { default }
        assertEquals(listOf(Sounds.notify, Sounds.receive), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR, NoticeHaptic.SOFT, NoticeHaptic.PAIR), pulses)
    }

    @Test fun restoredAndPausedHistoryStaysSilentAcrossRebinding() {
        val session = tones()
        val old = session.start(199)
        repeat(200) { old.arrive(chat.copy(order = it.toLong()), 0) { error("restored") } }
        old.interrupt()
        old.arrive(chat.copy(order = 200), 0) { error("paused") }
        val current = session.start(200)
        current.arrive(chat.copy(order = 200), 0) { error("paused replay") }
        current.arrive(chat.copy(order = 201), 0) { default }
        assertEquals(listOf(Sounds.notify), sounds)
        assertEquals(listOf(NoticeHaptic.SOFT), pulses)
    }

    private fun Arrival.at(seq: Int, part: Int = 0) = copy(order = (seq.toLong() shl Int.SIZE_BITS) + part)

    @Test fun restartInsideResolutionLetsTheFirstNewRowRingDespiteTheOldHighOrder() {
        val session = assertNotNull(AppTones.create(1, stranger = Sounds.call).getOrNull())
        val previous = assertNotNull(session.resumePlayback(4, 9, 0, sounds::add, pulses::add))
        lateinit var current: AppTones.Live
        previous.arrive(4, chat.at(10), 0) {
            previous.interrupt()
            current = assertNotNull(session.resumePlayback(5, 0, 0, sounds::add, pulses::add))
            default
        }
        previous.arrive(4, chat.at(100), 1) { error("retired listener") }
        assertTrue(sounds.isEmpty() && pulses.isEmpty())
        val first = message.at(1).copy(fresh = true)
        current.arrive(5, first, 1) { default }
        current.arrive(5, first, 2) { error("duplicate stranger") }
        assertEquals(listOf(Sounds.call), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR), pulses)
    }

    @Test fun restartInsideSoundDropsOldPulseAndStaleFramesWithoutRefillingTheBudget() {
        val session = tones(1)
        lateinit var current: AppTones.Live
        val previous = assertNotNull(session.resumePlayback(6, 8, 0, {
            sounds += it
            current = assertNotNull(session.resumePlayback(7, 1, 3, sounds::add, pulses::add))
        }, pulses::add))
        previous.arrive(6, chat.at(9), 0) { default }
        assertTrue(pulses.isEmpty())
        current.arrive(6, chat.at(100), 1) { error("stale high order delivered on new listener") }
        current.arrive(7, message.at(3, Int.MAX_VALUE), 2) { error("last restored part") }
        current.arrive(7, message.at(4), 999) { default }
        assertEquals(listOf(Sounds.notify), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR), pulses)
        current.arrive(7, message.at(4, 1), 1000) { default }
        assertEquals(listOf(Sounds.notify, Sounds.receive), sounds)
        assertEquals(listOf(NoticeHaptic.PAIR, NoticeHaptic.PAIR), pulses)
    }

    @Test fun samePlaybackRewindAndLateOlderResumeCannotReopenHistoryOrReplaceTheLiveListener() {
        val session = tones()
        val old = assertNotNull(session.resumePlayback(3, 7, 4, sounds::add, pulses::add))
        old.arrive(3, chat.at(7, 3), 0) { error("already revealed") }
        old.arrive(3, chat.at(8, 1), 0) { cues.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.SILENT) }
        old.interrupt()
        val current = assertNotNull(session.resumePlayback(3, 2, 0, sounds::add, pulses::add))
        current.arrive(3, chat.at(8, 1), 1) { error("replayed after rewind") }
        assertNull(session.resumePlayback(2, 200, 0, sounds::add, pulses::add))
        assertTrue(sounds.isEmpty() && pulses.isEmpty())
        current.arrive(3, chat.at(8, 2), 2) { default }
        assertEquals(listOf(Sounds.notify), sounds)
        assertEquals(listOf(NoticeHaptic.SOFT), pulses)
    }
}
