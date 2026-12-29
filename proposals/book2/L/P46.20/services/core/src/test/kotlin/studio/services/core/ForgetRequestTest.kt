package studio.services.core

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.Purpose
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.BatchId
import studio.services.core.telemetry.BatchQueue
import studio.services.core.telemetry.ForgetRequest
import studio.services.core.telemetry.ForgetSettings
import studio.services.core.telemetry.JournaledForgetSettings
import studio.services.core.telemetry.QueueFile
import studio.services.core.telemetry.encodeDeletion

object ForgetRequestTest {
    @JvmStatic
    fun main(args: Array<String>) {
        val signed = linkedSetOf(BatchId(Long.MIN_VALUE, -1), BatchId(1, 0))
        val expected = """{"ids":["8000000000000000ffffffffffffffff","00000000000000010000000000000000"]}"""
        check(encodeDeletion(signed).decodeToString() == expected)
        check(runCatching { encodeDeletion(emptySet()) }.exceptionOrNull() is IllegalArgumentException)
        var day = 1
        var online = false
        var ack = true
        val settings = object : ForgetSettings() { override var deletionPending = false }
        val file = object : QueueFile {
            var data = byteArrayOf()
            var fail = false
            override fun read() = data.copyOf()
            override fun replace(bytes: ByteArray) {
                if (fail) throw java.io.IOException()
                data = bytes.copyOf()
            }
            override fun reportCorruptSnapshot() = error("corrupt fixture")
        }
        val queue = BatchQueue(file) { day }
        val consent = AppConsentStore(ConsentSettings(), { 1 }, { day }, queue::clear)
        val calls = mutableListOf<Set<BatchId>>()
        var duringReply: () -> Unit = {}
        fun open() = ForgetRequest(queue, settings, consent, { online }) { ids ->
            check(settings.deletionPending)
            calls += ids
            duringReply()
            ack
        }
        fun id(n: Int) = BatchId(0, n.toLong())
        fun add(purpose: Purpose, n: Int, sent: Boolean = false) {
            check(queue.append(purpose, id(n), byteArrayOf(n.toByte())))
            if (sent) check(queue.sent(id(n)))
        }

        consent.grant(Usage, true)
        consent.grant(Diagnostics, true)
        add(Usage, 1, sent = true)
        add(Diagnostics, 2, sent = true)
        add(Usage, 3)
        add(Diagnostics, 4)
        open().trigger()
        check(!settings.deletionPending && queue.pending(Usage) == listOf(id(3)))
        open().request()
        check(open().pending && calls.isEmpty())
        check(Purpose.entries.all { queue.pending(it).isEmpty() })
        consent.decline(Usage)
        consent.decline(Diagnostics)
        val resumed = open()
        resumed.trigger()
        check(resumed.pending && calls.isEmpty())
        online = true
        duringReply = resumed::trigger
        resumed.trigger()
        open().trigger()
        check(calls == listOf(setOf(id(1), id(2))))
        check(!resumed.pending && file.data.isEmpty())

        consent.grant(Usage, true)
        add(Usage, 5, sent = true)
        consent.decline(Usage)
        ack = false
        duringReply = {}
        resumed.request()
        check(resumed.pending && queue.remembered() == listOf(id(5)))
        ack = true
        duringReply = {
            // Simulate a late completion and a stray append while the fake reply is outstanding.
            add(Diagnostics, 6, sent = true)
            add(Usage, 7)
        }
        resumed.trigger()
        check(calls.drop(1) == listOf(setOf(id(5)), setOf(id(5))))
        check(!resumed.pending && queue.remembered() == listOf(id(6)) && queue.pending(Usage).isEmpty())
        online = false
        resumed.request()
        check(resumed.pending)
        day += 30
        online = true
        resumed.trigger()
        check(!resumed.pending && calls.size == 3 && file.data.isEmpty())
        resumed.request()
        check(!resumed.pending && calls.size == 3)
        calls.clear()
        var marker = false
        var failMarker = true
        fun settingsOnDisk() = JournaledForgetSettings({ marker }) {
            if (failMarker) throw java.io.IOException()
            marker = it
        }
        var journal = settingsOnDisk()
        fun guardedRequest() = ForgetRequest(journal.queue(file) { day }, journal, consent, { online }) {
            calls += it
            true
        }
        add(Usage, 8, sent = true)
        add(Diagnostics, 9)
        check(runCatching { guardedRequest().request() }.exceptionOrNull() is java.io.IOException)
        check(!marker && journal.deletionPending && journal.queue(file) { day }.body(Diagnostics, id(9)) == null)
        online = false
        check(runCatching { guardedRequest().trigger() }.exceptionOrNull() is java.io.IOException)
        check(!marker && queue.pending(Diagnostics) == listOf(id(9)))
        failMarker = false
        file.fail = true
        check(runCatching { guardedRequest().trigger() }.exceptionOrNull() is java.io.IOException)
        check(marker && calls.isEmpty())
        journal = settingsOnDisk()
        file.fail = false
        val guarded = journal.queue(file) { day }
        check(guarded.body(Diagnostics, id(9)) == null && !guarded.append(Usage, id(10), byteArrayOf(1)))
        online = false
        guardedRequest().trigger()
        check(marker && calls.isEmpty() && queue.pending(Diagnostics).isEmpty())
        online = true
        failMarker = true
        check(runCatching { guardedRequest().trigger() }.exceptionOrNull() is java.io.IOException)
        check(marker && journal.deletionPending && file.data.isEmpty())
        failMarker = false
        journal = settingsOnDisk()
        guardedRequest().trigger()
        check(!marker && !guardedRequest().pending && calls.single() == setOf(id(8)))
        calls.clear()
        val many = (10..945).map(::id)
        for (n in 10..945) add(Usage, n, sent = true)
        duringReply = {
            open().trigger() // A recreated client shares the in-flight guard.
            ack = calls.size == 1
        }
        open().request()
        check(open().pending && calls.map { it.size } == listOf(935, 1))
        check(calls.map { encodeDeletion(it).size } == listOf(32_734, 44))
        check(runCatching { encodeDeletion(many.toSet()) }.exceptionOrNull() is IllegalArgumentException)
        check(calls.flatten() == many && queue.remembered() == many.takeLast(1))
        // The remote accepted the final chunk but the local retirement failed.
        duringReply = { file.fail = true }
        ack = true
        check(runCatching { open().trigger() }.exceptionOrNull() is java.io.IOException)
        file.fail = false
        check(open().pending && queue.remembered() == many.takeLast(1))
        duringReply = {}
        open().trigger()
        check(calls.size == 4 && calls.drop(1).all { it == setOf(many.last()) })
        check(!open().pending && file.data.isEmpty())
        calls.clear()
        add(Usage, 1, sent = true)
        add(Diagnostics, 2, sent = true)
        duringReply = {
            queue.forget(setOf(id(1)))
            add(Usage, 1, sent = true)
        }
        open().request()
        check(!open().pending && calls.single() == setOf(id(1), id(2)))
        check(queue.remembered() == listOf(id(1)))
        duringReply = {}
        open().trigger()
        check(calls.size == 1)
        open().request()
        check(calls.last() == setOf(id(1)) && !open().pending && file.data.isEmpty())
        calls.clear()
        val live = journal.queue(file) { day }
        check(live.append(Usage, id(20), byteArrayOf(1)))
        check(live.reserveUsage(id(20)) == BatchQueue.Reservation.First)
        check(live.append(Diagnostics, id(21), byteArrayOf(2)))
        check(live.append(Diagnostics, id(22), byteArrayOf(3)))
        val ticket = live.selectCrashes().first()
        val request = ForgetRequest(live, journal, consent, { true }) { calls.add(it) }
        live.withPost {
            check(live.reserveCrash(ticket) != null)
            request.request()
            request.trigger()
            check(marker && calls.isEmpty() && live.currentCrash(ticket))
            check(file.data.size == 4 + 2 * 25)
            check(!live.append(Usage, id(23), byteArrayOf(4)))
        }
        // Reopen with the durable marker and references, without a live dispatch.
        journal = settingsOnDisk()
        online = false
        val recovered = guardedRequest()
        recovered.trigger()
        check(recovered.pending && calls.isEmpty())
        online = true
        repeat(2) { recovered.trigger() }
        check(calls.single() == setOf(id(20), id(21)) && !marker && file.data.isEmpty())
        calls.clear()
        consent.grant(Usage, true)
        consent.grant(Diagnostics, true)
        val before = Purpose.entries.map(consent::state)
        add(Usage, 24, sent = true)
        add(Diagnostics, 25)
        file.fail = true
        check(runCatching { guardedRequest().request() }.exceptionOrNull() is java.io.IOException)
        check(marker && calls.isEmpty())
        Purpose.entries.forEachIndexed { index, purpose ->
            check(before[index] == consent.state(purpose) && before[index] !== consent.state(purpose))
        }

        // The app-wide purge survives a change of player and a new decision while offline.
        file.fail = false
        online = false
        consent.decline(Usage)
        consent.decline(Diagnostics)
        consent.grant(Diagnostics, true)
        val whilePending = consent.state(Diagnostics)
        guardedRequest().trigger()
        check(marker && calls.isEmpty() && queue.pending(Diagnostics).isEmpty())
        online = true
        guardedRequest().trigger()
        check(!marker && calls.single() == setOf(id(24)) && file.data.isEmpty())
        check(consent.state(Usage) == studio.services.core.consent.ConsentState.Declined)
        val after = consent.state(Diagnostics)
        check(after == whilePending && after !== whilePending)
        guardedRequest().trigger()
        check(after === consent.state(Diagnostics) && calls.size == 1)
        println("ForgetRequestTest PASS exact IDs, offline, restart, chunks, late reply, overlapping reservations")
    }
}
