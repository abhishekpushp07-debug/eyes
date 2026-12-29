package studio.services.net

import org.junit.Test
import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.*
import studio.services.net.telemetry.*

class CrashSenderTest {
    private class Trial {
        var day = 10
        var quota = CrashQuota()
        var words = 1
        var online = true
        var atGate: () -> Unit = {}
        var afterReplace: () -> Unit = {}
        var allow = true
        var deferred: (() -> Unit)? = null
        var failReservation = false
        var reply: Int? = 204
        var interrupt = false
        val posts = mutableListOf<Int>()
        val encoded = mutableListOf<Int>()
        val settings = JournaledForgetSettings({ false }, {})
        val queue = settings.queue(object : QueueFile {
            private var data = byteArrayOf()
            override fun read() = data.copyOf()
            override fun replace(bytes: ByteArray) {
                data = bytes.copyOf()
                afterReplace()
            }
            override fun reportCorruptSnapshot() = error("bad snapshot")
        }) { day }
        val consent = AppConsentStore(ConsentSettings(), { words }, { day }, queue::clear)

        fun id(n: Int) = BatchId(0, n.toLong())
        fun grant() = consent.grant(Diagnostics, true)
        fun open(start: Long, build: CrashBuild = CrashBuild.Release) = CrashSender<Int>(
            build, queue, consent, { day }, { SendWindow(0, online, false, true, settings.deletionPending) },
            { quota }, {
                if (failReservation && it.attempts > quota.attempts) error("quota write")
                quota = it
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
        ForgetRequest(queue, settings, { true }) { removed.addAll(it) }.request()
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
        ForgetRequest(queue, settings, { false }) { error("no references") }.trigger()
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
            ForgetRequest(queue, settings, { true }) { it == setOf(id(1)) }.request()
        }
        open(2)
        check(!settings.deletionPending && posts.isEmpty() && queue.remembered().isEmpty())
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
