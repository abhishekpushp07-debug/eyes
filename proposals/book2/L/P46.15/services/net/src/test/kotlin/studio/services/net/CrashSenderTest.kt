package studio.services.net

import org.junit.Test
import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.ConsentSnapshot
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.*
import studio.services.net.telemetry.*

class CrashSenderTest {
    private class Disk {
        var quota = CrashQuota()
        var pending = false
        var choices = ConsentSnapshot()
        var data = byteArrayOf()
    }

    private class Trial(val disk: Disk = Disk()) {
        var day = 10
        val quota get() = disk.quota
        var words = 1
        var online = true
        var atGate: () -> Unit = {}
        var atPost: () -> Unit = {}
        var atStart: () -> Unit = {}
        var atQuota: () -> Unit = {}
        var afterReplace: () -> Unit = {}
        var atRead: () -> Unit = {}
        var atWindow: () -> Unit = {}
        var allow = true
        var deferred: (() -> Unit)? = null
        var failReservation = false
        var reply: Int? = 204
        var interrupt = false
        val posts = mutableListOf<Int>()
        val encoded = mutableListOf<Int>()
        val settings = JournaledForgetSettings({ disk.pending }) { disk.pending = it }
        val queue = settings.queue(object : QueueFile {
            override fun read() = disk.data.copyOf().also { atRead() }
            override fun replace(bytes: ByteArray) {
                disk.data = bytes.copyOf()
                afterReplace()
            }
            override fun reportCorruptSnapshot() = error("bad snapshot")
        }) { day }
        val consent = AppConsentStore(ConsentSettings(disk.choices) { disk.choices = it },
            { words }, { day }, queue::clear)

        fun id(n: Int) = BatchId(0, n.toLong())
        fun grant() = consent.grant(Diagnostics, true)
        fun open(start: Long, build: CrashBuild = CrashBuild.Release) = CrashSender<Int>(
            build, queue, consent, { day }, {
                atWindow()
                SendWindow(0, online, false, true, settings.deletionPending)
            },
            { quota }, {
                if (failReservation && it.attempts > quota.attempts) error("quota write")
                val starting = it.start != quota.start
                disk.quota = it
                if (starting) atStart() else atQuota()
            }, { purpose ->
                check(purpose == Diagnostics)
                UsageGate { send ->
                    atGate()
                    if (allow) send() else deferred = send
                }
            }, { report, key, date ->
                check(key == id(report) && day == date)
                encoded += report
                if (report > 0) byteArrayOf(report.toByte()) else null
            }, { body ->
                val n = body.single().toInt()
                check(id(n) in queue.remembered())
                posts += n
                atPost()
                if (interrupt) error("process stopped")
                reply
            }
        ).also { it.start(start) }
    }

    @Test fun noRetrospectiveConsent() = with(Trial()) {
        val sender = open(1)
        consent.grant(Usage, true)
        check(!sender.incident(1, id(1), 1))
        consent.decline(Diagnostics)
        check(!sender.incident(1, id(2), 2))
        grant()
        val next = open(2)
        check(posts.isEmpty() && encoded.isEmpty())
        check(!sender.incident(1, id(3), 3))
        check(next.incident(2, id(4), 4))
        atGate = {
            consent.decline(Diagnostics)
            grant()
        }
        val fresh = open(3)
        check(posts.isEmpty() && queue.pending(Diagnostics).isEmpty())
        check(fresh.incident(3, id(5), 5))
        words++
        open(4)
        grant()
        open(5)
        check(posts.isEmpty() && queue.pending(Diagnostics).isEmpty())
    }

    @Test fun startupLimitAndDeletion() = with(Trial()) {
        grant()
        val sender = open(1)
        check(queue.append(Usage, id(20), byteArrayOf(20)))
        for (n in 1..6) check(sender.incident(1, id(n), n))
        check(!sender.incident(1, id(1), 1))
        sender.start(1)
        open(1)
        check(posts.isEmpty())
        open(2)
        check(posts == (1..5).toList() && quota == CrashQuota(2, day, 5))
        open(3)
        check(queue.pending(Diagnostics) == listOf(id(6)) && queue.pending(Usage) == listOf(id(20)))
        check(queue.remembered() == (1..5).map(::id))
        day++
        open(4)
        open(5)
        check(posts == (1..6).toList() && quota == CrashQuota(5, day, 1))
        consent.decline(Diagnostics)
        val removed = mutableSetOf<BatchId>()
        ForgetRequest(queue, settings, consent, { true }) { removed.addAll(it) }.request()
        check(removed == (1..6).map(::id).toSet() && queue.remembered().isEmpty())
    }

    @Test fun releaseOnlyAndAdult() {
        for (build in listOf(CrashBuild.Debug, CrashBuild.Internal)) with(Trial()) {
            grant()
            check(open(1).incident(1, id(1), 1))
            check(!open(2, build).incident(2, id(2), 2))
            check(posts.isEmpty() && encoded == listOf(1))
            consent.answerMinor()
            grant()
            check(!open(3).incident(3, id(3), 3))
            check(posts.isEmpty() && queue.pending(Diagnostics).isEmpty())
        }
    }

    @Test fun heldAndRefused() = with(Trial()) {
        grant()
        val sender = open(1)
        check(!sender.incident(1, id(0), 0))
        check(sender.incident(1, id(1), 1))
        online = false
        open(2)
        online = true
        allow = false
        open(3)
        checkNotNull(deferred).invoke()
        check(posts.isEmpty() && quota.attempts == 0)
        allow = true
        atGate = { settings.deletionPending = true }
        check(!open(4).incident(4, id(2), 2))
        check(posts.isEmpty() && encoded == listOf(0, 1))
        ForgetRequest(queue, settings, consent, { false }) { error("no references") }.trigger()
        open(5)
        check(posts.isEmpty() && queue.pending(Diagnostics).isEmpty())
    }

    @Test fun recheckAfterReservation() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        afterReplace = {
            afterReplace = {}
            consent.decline(Diagnostics)
            grant()
        }
        open(2)
        open(3)
        check(posts.isEmpty() && queue.pending(Diagnostics).isEmpty() && queue.remembered().isEmpty())
        check(quota.attempts == 1)
    }

    @Test fun completedDeletionRetiresReservation() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        afterReplace = {
            afterReplace = {}
            ForgetRequest(queue, settings, consent, { true }) { it == setOf(id(1)) }.request()
        }
        open(2)
        check(!settings.deletionPending && posts.isEmpty() && queue.remembered().isEmpty())
    }

    @Test fun deletionCompletesDuringFinalCheck() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        afterReplace = {
            afterReplace = {}
            atWindow = {
                atWindow = {}
                ForgetRequest(queue, settings, consent, { true }) { it == setOf(id(1)) }.request()
            }
        }
        open(2)
        check(!settings.deletionPending && posts.isEmpty() && queue.remembered().isEmpty())
    }

    @Test fun restartBeforeOrDuringPostThenWithdrawAndDelete() {
        for (duringPost in listOf(false, true)) {
            val disk = Disk()
            with(Trial(disk)) {
                grant()
                val sender = open(1)
                for (n in 1..2) check(sender.incident(1, id(n), n))
                if (duringPost) interrupt = true else afterReplace = { error("process stopped") }
                check(runCatching { open(2) }.exceptionOrNull()?.message == "process stopped")
                check(posts == if (duringPost) listOf(1) else emptyList<Int>())
            }
            with(Trial(disk)) {
                check(queue.pending(Diagnostics) == listOf(id(2)) && quota.attempts == 1)
                consent.decline(Diagnostics)
                consent.grant(Usage, true)
                check(!open(3).incident(3, id(3), 3))
                check(posts.isEmpty() && queue.pending(Diagnostics).isEmpty())
                check(queue.remembered() == listOf(id(1)) && disk.data.size == 4 + 25)
                ForgetRequest(queue, settings, consent, { false }) { error("offline") }.request()
                check(disk.pending)
            }
            with(Trial(disk)) {
                grant()
                check(!open(4).incident(4, id(4), 4))
                val removed = mutableListOf<Set<BatchId>>()
                val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
                repeat(2) { deletion.trigger() }
                check(removed == listOf(setOf(id(1))) && !disk.pending && disk.data.isEmpty())
                check(open(5).incident(5, id(5), 5))
                open(6)
                check(posts == listOf(5) && quota.attempts == 2)
                day += 29
                check(queue.remembered() == listOf(id(5)))
                day++
                check(queue.remembered().isEmpty() && disk.data.isEmpty())
            }
        }
    }

    @Test fun quotaWriteCannotSubstituteAnotherBody() {
        for (purpose in listOf(Diagnostics, Usage)) with(Trial()) {
            grant()
            check(open(1).incident(1, id(1), 1))
            atQuota = {
                check(queue.discard(Diagnostics, id(1)))
                check(queue.append(purpose, id(1), byteArrayOf(2)))
            }
            open(2)
            check(posts.isEmpty() && queue.remembered().isEmpty())
            check(quota.attempts == 1)
            check(queue.body(purpose, id(1))!!.single() == 2.toByte())
        }
    }

    @Test fun startupWriteCannotAdmitReportsFromThisLaunch() {
        for (turnover in listOf(false, true)) with(Trial()) {
            grant()
            check(open(1).incident(1, id(1), 1))
            val original = consent.state(Diagnostics)
            atStart = {
                if (turnover) {
                    consent.decline(Diagnostics)
                    grant()
                    check(original == consent.state(Diagnostics) && original !== consent.state(Diagnostics))
                }
                check(queue.append(Diagnostics, id(2), byteArrayOf(2)))
            }
            open(2)
            check(posts == if (turnover) emptyList<Int>() else listOf(1))
            check(queue.pending(Diagnostics) == listOf(id(2)) && quota.attempts == posts.size)
            atStart = {}
            open(3)
            check(posts == if (turnover) listOf(2) else listOf(1, 2))
        }
    }

    @Test fun offlineAtQuotaCommitCostsOneSlotAndKeepsTheUnattemptedBody() {
        val disk = Disk()
        with(Trial(disk)) {
            grant()
            val sender = open(1)
            for (n in 1..6) check(sender.incident(1, id(n), n))
            atQuota = { online = false }
            open(2)
            check(posts.isEmpty() && quota == CrashQuota(2, day, 1))
            check(queue.remembered().isEmpty() && queue.pending(Diagnostics) == (1..6).map(::id))
        }
        with(Trial(disk)) {
            open(2)
            check(posts.isEmpty())
            open(3)
            check(posts == (1..4).toList() && quota == CrashQuota(3, day, 5))
            day++
            open(4)
            check(posts == (1..6).toList() && quota == CrashQuota(4, day, 2))
        }
    }

    @Test fun stopAfterCommittedQuotaBeforeQueueWrite() {
        val disk = Disk()
        with(Trial(disk)) {
            grant()
            check(open(1).incident(1, id(1), 1))
            atQuota = { error("stop after quota") }
            check(runCatching { open(2) }.exceptionOrNull()?.message == "stop after quota")
            check(posts.isEmpty() && disk.quota == CrashQuota(2, day, 1))
        }
        with(Trial(disk)) {
            check(queue.pending(Diagnostics) == listOf(id(1)) && queue.remembered().isEmpty())
            open(2)
            check(posts.isEmpty())
            open(3)
            open(4)
            check(posts == listOf(1) && quota.attempts == 2 && queue.remembered() == listOf(id(1)))
        }
    }

    @Test fun deletionInterruptedDuringQuotaWriteSurvivesSameDayRegrant() {
        val disk = Disk()
        with(Trial(disk)) {
            grant()
            val sender = open(1)
            for (n in 1..3) check(sender.incident(1, id(n), n))
            atQuota = {
                if (quota.attempts == 2) {
                    ForgetRequest(queue, settings, consent, { true }) {
                        check(it == setOf(id(1)))
                        error("stop during deletion")
                    }.request()
                }
            }
            check(runCatching { open(2) }.exceptionOrNull()?.message == "stop during deletion")
            check(posts == listOf(1) && disk.pending && quota == CrashQuota(2, day, 2))
        }
        with(Trial(disk)) {
            val previous = consent.state(Diagnostics)
            consent.decline(Diagnostics)
            grant()
            check(previous == consent.state(Diagnostics) && previous !== consent.state(Diagnostics))
            check(!open(3).incident(3, id(4), 4) && posts.isEmpty() && disk.pending)
            val removed = mutableListOf<Set<BatchId>>()
            val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
            repeat(2) { deletion.trigger() }
            check(removed == listOf(setOf(id(1))) && !disk.pending && disk.data.isEmpty())
            val fresh = open(4)
            for (n in 5..8) check(fresh.incident(4, id(n), n))
            open(5)
            check(posts == listOf(5, 6, 7) && quota == CrashQuota(5, day, 5))
            check(queue.pending(Diagnostics) == listOf(id(8)))
        }
    }

    @Test fun expiryAtGateCostsNoSlot() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        day += 6
        atGate = { day++ }
        open(2)
        check(posts.isEmpty() && quota.attempts == 0 && disk.data.isEmpty())
    }

    @Test fun changedTermsDuringFinalReadBlockDispatchAndReplay() = with(Trial()) {
        grant()
        val sender = open(1)
        check(sender.incident(1, id(1), 1) && sender.incident(1, id(2), 2))
        afterReplace = {
            afterReplace = {}
            atRead = {
                atRead = {}
                words++
            }
        }
        open(2)
        check(words == 2 && posts.isEmpty()) { "terms=$words posts=$posts" }
        check(quota == CrashQuota(2, day, 1))
        check(queue.pending(Diagnostics).isEmpty() && queue.remembered().isEmpty())
        grant()
        val fresh = open(3)
        check(posts.isEmpty() && fresh.incident(3, id(3), 3))
        open(4)
        check(posts == listOf(3) && queue.remembered() == listOf(id(3)))
    }

    @Test fun offlineDuringReferenceReadSpendsOnlyTheReservedSlot() = with(Trial()) {
        grant()
        val sender = open(1)
        for (n in 1..6) check(sender.incident(1, id(n), n))
        afterReplace = {
            afterReplace = {}
            atRead = {
                atRead = {}
                online = false
            }
        }
        open(2)
        check(!online && posts.isEmpty()) { "online=$online posts=$posts" }
        check(quota == CrashQuota(2, day, 1))
        check(queue.remembered().isEmpty() && queue.pending(Diagnostics) == (2..6).map(::id))
        online = true
        open(3)
        check(posts == (2..5).toList() && quota == CrashQuota(3, day, 5))
        check(queue.remembered() == posts.map(::id) && queue.pending(Diagnostics) == listOf(id(6)))
        day++
        open(4)
        check(posts == (2..6).toList() && quota == CrashQuota(4, day, 1))
    }

    @Test fun finalWindowCannotSubstituteANewReferenceUnderTheSameId() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        afterReplace = {
            afterReplace = {}
            atRead = {
                atRead = {}
                atWindow = {
                    atWindow = {}
                    queue.forget(setOf(id(1)))
                    check(queue.append(Diagnostics, id(1), byteArrayOf(2)) && queue.sent(id(1)))
                }
            }
        }
        open(2)
        check(posts.isEmpty() && quota == CrashQuota(2, day, 1))
        check(queue.remembered() == listOf(id(1)) && queue.pending(Diagnostics).isEmpty())
    }

    @Test fun midnightDuringFinalReadCannotChargeYesterdayForTodaysPost() = with(Trial()) {
        grant()
        val sender = open(1)
        for (n in 1..7) check(sender.incident(1, id(n), n))
        afterReplace = {
            afterReplace = {}
            atRead = {
                atRead = {}
                day++
            }
        }
        open(2)
        check(day == 11 && posts == (2..6).toList()) { "day=$day posts=$posts" }
        check(quota == CrashQuota(2, day, 5) && queue.remembered() == posts.map(::id))
        check(queue.pending(Diagnostics) == listOf(id(7)))
        open(3)
        check(posts.size == 5)
        day++
        open(4)
        check(posts == (2..7).toList() && quota == CrashQuota(4, day, 1))
    }

    @Test fun purgeCannotChargeForAlreadyRemovedTickets() = with(Trial()) {
        grant()
        val sender = open(1)
        for (n in 1..6) check(sender.incident(1, id(n), n))
        val deletion = ForgetRequest(queue, settings, consent, { true }) { error("nothing dispatched") }
        atQuota = {
            atQuota = {}
            deletion.request()
        }
        val fresh = open(2)
        check(posts.isEmpty() && quota == CrashQuota(2, day, 1) && disk.data.isEmpty())
        for (n in 7..11) check(fresh.incident(2, id(n), n))
        open(3)
        check(posts == (7..10).toList() && quota.attempts == 5)
        check(queue.pending(Diagnostics) == listOf(id(11)))
    }

    @Test fun deletionInsideCrashPostWaitsForRecovery() {
        for (status in listOf(204, 400, 500, null)) {
            val disk = Disk()
            with(Trial(disk)) {
                grant()
                val sender = open(1)
                for (n in 1..3) check(sender.incident(1, id(n), n))
                reply = status
                atPost = {
                    ForgetRequest(queue, settings, consent, { true }) { error("post outstanding") }.request()
                    check(disk.pending && queue.remembered() == listOf(id(1)))
                }
                open(2)
                check(posts == listOf(1) && disk.pending && quota == CrashQuota(2, day, 1))
            }
            with(Trial(disk)) {
                val removed = mutableListOf<Set<BatchId>>()
                val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
                repeat(2) { deletion.trigger() }
                if (status == 400) check(removed.isEmpty()) else check(removed.single() == setOf(id(1)))
                open(3)
                check(!disk.pending && disk.data.isEmpty() && posts.isEmpty() && quota.attempts == 1)
            }
        }
    }

    @Test fun replyCannotRetireANewerReference() {
        for (purpose in listOf(Diagnostics, Usage)) for (status in listOf(400, 204, 500, null)) with(Trial()) {
            grant()
            check(open(1).incident(1, id(1), 1))
            reply = status
            atPost = {
                queue.forget(setOf(id(1)))
                check(queue.append(purpose, id(1), byteArrayOf(2)))
                if (purpose == Diagnostics) check(queue.sent(id(1)))
                else check(queue.reserveUsage(id(1)) == BatchQueue.Reservation.First)
            }
            open(2)
            check(posts == listOf(1) && queue.remembered() == listOf(id(1)))
            if (purpose == Usage) check(queue.body(Usage, id(1))!!.single() == 2.toByte())
            check(Trial(disk).queue.remembered() == listOf(id(1)))
        }
    }

    @Test fun replacedReservationCannotAdmitAnOldBody() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        afterReplace = {
            afterReplace = {}
            queue.forget(setOf(id(1)))
            check(queue.append(Diagnostics, id(1), byteArrayOf(2)) && queue.sent(id(1)))
        }
        open(2)
        check(posts.isEmpty() && queue.remembered() == listOf(id(1)))
    }

    @Test fun failedReservationAndAmbiguousDispatch() = with(Trial()) {
        grant()
        check(open(1).incident(1, id(1), 1))
        failReservation = true
        check(runCatching { open(2) }.exceptionOrNull()?.message == "quota write")
        check(posts.isEmpty() && queue.pending(Diagnostics) == listOf(id(1)))
        failReservation = false
        interrupt = true
        check(runCatching { open(3) }.exceptionOrNull()?.message == "process stopped")
        interrupt = false
        check(open(4).incident(4, id(2), 2))
        reply = null
        check(open(5).incident(5, id(3), 3))
        reply = 400
        open(6)
        open(7)
        check(posts == listOf(1, 2, 3) && quota.attempts == 3)
        check(queue.remembered() == listOf(id(1), id(2)))
    }
}
