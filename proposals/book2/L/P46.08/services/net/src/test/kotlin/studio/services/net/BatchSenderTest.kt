package studio.services.net

import java.io.IOException
import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage
import studio.services.core.telemetry.BatchId
import studio.services.core.telemetry.BatchQueue
import studio.services.core.telemetry.ForgetRequest
import studio.services.core.telemetry.JournaledForgetSettings
import studio.services.core.telemetry.QueueFile
import studio.services.net.telemetry.BatchSender
import studio.services.net.telemetry.SendWindow
import studio.services.net.telemetry.UsageGate

object BatchSenderTest {
    private fun id(n: Int) = BatchId(0, n.toLong())

    private class Storage : QueueFile {
        var pending = false
        var failMove = false
        private var data = byteArrayOf()
        override fun read() = data.copyOf()
        override fun replace(bytes: ByteArray) {
            if (failMove) {
                failMove = false
                throw IOException("interrupted before atomic move")
            }
            data = bytes.copyOf()
        }
        override fun reportCorruptSnapshot() = error("corrupt fixture")
    }

    private class Trial(storage: Storage = Storage()) {
        var day = 1
        var words = 1
        var now = SendWindow(0L, online = true, handlingInput = false, openOrClosing = true, deletionPending = false)
        var status: Int? = 204
        var gate = UsageGate { it() }
        var atRead: () -> Unit = {}
        var atGate: () -> Unit = {}
        var atWindow: () -> Unit = {}
        var atDay: () -> Unit = {}
        var duringPost: () -> Unit = {}
        var daysDuringPost = 0
        val bodies = mutableListOf<Int>()
        val settings = JournaledForgetSettings({ storage.pending }) { storage.pending = it }
        val queue = settings.queue(object : QueueFile by storage {
            override fun read() = storage.read().also { atRead() }
        }) {
            val sample = atDay
            atDay = {}
            sample()
            day
        }
        val consent = AppConsentStore(ConsentSettings(), { words }, { day }, queue::clear)
        val sender = BatchSender(queue, consent, {
            atWindow()
            now
        }, UsageGate { block ->
            atGate()
            gate.send(block)
        }, { bytes ->
            bodies += bytes.single().toInt()
            duringPost()
            day += daysDuringPost
            status
        }, { 1234L })

        fun enqueue(n: Int) = check(queue.append(Usage, id(n), byteArrayOf(n.toByte())))
        fun onBodyRead(change: () -> Unit) {
            atGate = {
                atGate = {}
                var reads = 0
                atRead = {
                    if (++reads == 2) { // Reserve, then read the body once.
                        atRead = {}
                        change()
                    }
                }
            }
        }
        fun triggerAt(ms: Long) {
            now = now.copy(elapsedMillis = ms)
            sender.trigger()
        }
    }

    private fun interruptedRollback(retry: Boolean) {
        val storage = Storage()
        with(Trial(storage)) {
            consent.grant(Usage, true)
            enqueue(1)
            check(queue.append(Diagnostics, id(2), byteArrayOf(2)))
            if (retry) {
                status = null
                sender.trigger()
            }
            day = 2
            onBodyRead {
                now = now.copy(online = false)
                storage.failMove = true
            }
            check(runCatching { triggerAt(601_234) }.exceptionOrNull() is IOException)
            check(bodies == if (retry) listOf(1) else emptyList())
        }
        with(Trial(storage)) {
            day = 3
            check(queue.remembered() == listOf(id(1)) && queue.pending(Usage) == listOf(id(1)))
            val deletion = ForgetRequest(queue, settings, consent, { true }) { error("purge not committed") }
            storage.failMove = true
            check(runCatching { deletion.request() }.exceptionOrNull() is IOException)
            check(storage.pending && queue.pending(Usage).isEmpty() && queue.pending(Diagnostics).isEmpty())
        }
        with(Trial(storage)) {
            day = 3
            consent.grant(Usage, true)
            // Even a stale open window must respect the marker restored before producers start.
            sender.trigger()
            check(bodies.isEmpty() && queue.remembered() == listOf(id(1)))
            val deleted = mutableListOf<Set<BatchId>>()
            val deletion = ForgetRequest(queue, settings, consent, { true }) { deleted.add(it) }
            repeat(2) { deletion.trigger() }
            check(!storage.pending && deleted == listOf(setOf(id(1))) && storage.read().isEmpty())
            enqueue(3)
            sender.trigger()
            check(bodies == listOf(3) && queue.pending(Usage).isEmpty() && queue.remembered() == listOf(id(3)))
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        interruptedRollback(false)
        interruptedRollback(true)
        for (retry in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            if (retry) {
                status = null
                sender.trigger()
            }
            val due = if (retry) 601_234L else 0L
            val before = if (retry) listOf(1) else emptyList()
            val uncertain = if (retry) listOf(id(1)) else emptyList()
            onBodyRead { now = now.copy(online = false) }
            triggerAt(due)
            check(!now.online && bodies == before) { "Offline dispatch, retry=$retry bodies=$bodies" }
            check(queue.pending(Usage) == listOf(id(1)) && queue.remembered() == uncertain)
            check(sender.rejected == 0)

            // Reconnect at the same instant. Only a real attempt starts the next interval.
            now = now.copy(online = true)
            status = 400
            onBodyRead { now = now.copy(elapsedMillis = due + 7) }
            sender.trigger()
            check(bodies == before + 1 && sender.rejected == 1 && queue.pending(Usage).isEmpty())
            check(queue.remembered() == uncertain)
            val removed = mutableListOf<Set<BatchId>>()
            val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
            deletion.request()
            check(removed == if (retry) listOf(setOf(id(1))) else emptyList())
            check(!deletion.pending && queue.remembered().isEmpty())
            status = 204
            enqueue(2)
            triggerAt(due + 300_006)
            check(bodies == before + 1)
            triggerAt(due + 300_007)
            check(bodies == before + 1 + 2 && queue.remembered() == listOf(id(2)))
        }
        for (retry in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            if (retry) {
                status = null
                sender.trigger()
            }
            val prior = if (retry) listOf(1) else emptyList()
            status = 204
            onBodyRead {
                atWindow = {
                    atWindow = {}
                    // The recovery marker can become visible after sampling the final send window.
                    atDay = { settings.deletionPending = true }
                }
            }
            triggerAt(601_234)
            check(settings.deletionPending && bodies == prior && sender.rejected == 0)
            check(queue.remembered() == if (retry) listOf(id(1)) else emptyList())
            val removed = mutableListOf<Set<BatchId>>()
            val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
            repeat(2) { deletion.trigger() }
            check(!deletion.pending && queue.remembered().isEmpty() && queue.pending(Usage).isEmpty())
            check(removed == if (retry) listOf(setOf(id(1))) else emptyList())
            enqueue(2)
            sender.trigger()
            check(bodies == prior + 2 && queue.remembered() == listOf(id(2)))
        }
        for (retry in listOf(false, true)) {
            for (at in listOf(0, 1, 7, 8, Int.MIN_VALUE)) with(Trial()) {
                day = if (at == Int.MIN_VALUE) Int.MAX_VALUE else 1
                consent.grant(Usage, true)
                enqueue(1)
                if (retry) {
                    status = null
                    sender.trigger()
                    status = 204
                }
                if (at == Int.MIN_VALUE) {
                    enqueue(2)
                    check(queue.append(Diagnostics, id(3), byteArrayOf(3)))
                } else day = 7
                onBodyRead { atWindow = { day = at } }
                triggerAt(601_234L)
                check(day == at)
                val eligible = at in 1..7
                check(bodies.size == (if (retry) 1 else 0) + (if (eligible) 1 else 0))
                if (at == Int.MIN_VALUE) {
                    day = Int.MAX_VALUE
                    check(queue.pending(Usage) == listOf(id(2)) && queue.pending(Diagnostics) == listOf(id(3)))
                } else check(queue.pending(Usage).isEmpty())
                check(queue.remembered() == if (retry || eligible) listOf(id(1)) else emptyList())
            }
        }
        for (replace in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            onBodyRead {
                atWindow = {
                    atWindow = {}
                    atDay = {
                        if (replace) {
                            queue.clearPending()
                            queue.forget(setOf(id(1)))
                            enqueue(1)
                        } else consent.invalidatePendingWork()
                    }
                }
            }
            sender.trigger()
            check(bodies.isEmpty() && queue.pending(Usage) == listOf(id(1)) && queue.remembered().isEmpty())
            sender.trigger()
            check(bodies == listOf(1) && queue.pending(Usage).isEmpty() && queue.remembered() == listOf(id(1)))
        }
        for (replace in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            onBodyRead {
                atWindow = {
                    atWindow = {}
                    if (replace) {
                        queue.clearPending()
                        queue.forget(setOf(id(1)))
                        check(queue.append(Usage, id(1), byteArrayOf(2)))
                        check(queue.reserveUsage(id(1)) == BatchQueue.Reservation.First)
                    } else consent.invalidatePendingWork()
                }
            }
            sender.trigger()
            check(bodies.isEmpty() && queue.pending(Usage) == listOf(id(1)))
            check(queue.remembered() == if (replace) listOf(id(1)) else emptyList())
            sender.trigger()
            check(bodies.single() == if (replace) 2 else 1)
        }
        for (retry in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            if (retry) {
                status = null
                sender.trigger()
                check(bodies == listOf(1))
            }
            onBodyRead { words++ }
            triggerAt(700_000)
            check(words == 2 && bodies.size == (if (retry) 1 else 0)) { "terms=$words bodies=$bodies" }
            check(queue.pending(Usage).isEmpty())
            check(queue.remembered() == if (retry) listOf(id(1)) else emptyList())
            consent.grant(Usage, true)
            enqueue(2)
            status = 204
            sender.trigger()
            check(bodies.last() == 2)
        }

        for (reply in listOf(200, 400)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            day += 6
            daysDuringPost = 1
            status = reply
            sender.trigger()
            check(bodies == listOf(1) && queue.pending(Usage).isEmpty())
            if (reply == 200) {
                check(sender.rejected == 0 && queue.remembered() == listOf(id(1)))
                day += 29
                check(queue.remembered() == listOf(id(1)))
                day++
                check(queue.remembered().isEmpty())
            } else {
                check(sender.rejected == 1 && queue.remembered().isEmpty())
            }
        }
        with(Trial()) {
            consent.grant(Usage, true)
            check(queue.append(Diagnostics, id(9), byteArrayOf(9)))
            for (n in 1..3) enqueue(n)
            triggerAt(0)
            triggerAt(299_999)
            check(bodies == listOf(1) && queue.remembered() == listOf(id(1)))
            status = 400
            triggerAt(300_000)
            check(bodies == listOf(1, 2) && sender.rejected == 1)
            check(queue.remembered() == listOf(id(1)) && queue.pending(Usage) == listOf(id(3)))
            check(queue.pending(Diagnostics) == listOf(id(9)))
        }
        with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            enqueue(2)
            status = 500
            triggerAt(0)
            triggerAt(601_233)
            check(bodies == listOf(1) && queue.pending(Usage) == listOf(id(1), id(2)))
            status = null
            triggerAt(601_234)
            triggerAt(1_802_467)
            check(bodies == listOf(1, 1) && queue.pending(Usage) == listOf(id(1), id(2)))
            check(queue.remembered() == listOf(id(1)))
            status = 200
            triggerAt(1_802_468)
            triggerAt(2_102_468)
            check(bodies == listOf(1, 1, 1, 2) && queue.remembered() == listOf(id(1), id(2)))
        }
        with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            status = null
            triggerAt(0)
            status = 400
            triggerAt(601_234)
            check(sender.rejected == 1 && queue.pending(Usage).isEmpty())
            check(queue.remembered() == listOf(id(1)))
        }
        with(Trial()) {
            consent.grant(Diagnostics, true)
            enqueue(1) // Deliberately seed stale data behind a closed gate.
            sender.trigger()
            consent.decline(Usage)
            enqueue(2)
            sender.trigger()
            consent.answerMinor()
            consent.grant(Usage, true)
            enqueue(3)
            sender.trigger()
            check(bodies.isEmpty())
        }
        with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            val ready = now
            gate = UsageGate {}
            sender.trigger()
            gate = UsageGate { it() }
            for (blocked in listOf(ready.copy(online = false), ready.copy(handlingInput = true),
                ready.copy(openOrClosing = false), ready.copy(deletionPending = true))) {
                now = ready
                atGate = { now = blocked }
                sender.trigger()
            }
            check(bodies.isEmpty() && queue.pending(Usage) == listOf(id(1)))
            now = ready
            atGate = {
                consent.decline(Usage)
                consent.grant(Usage, true)
                enqueue(2)
            }
            sender.trigger()
            check(bodies.isEmpty() && queue.pending(Usage) == listOf(id(2)))
            atGate = { words++ }
            sender.trigger()
            check(bodies.isEmpty() && queue.pending(Usage).isEmpty())
            consent.grant(Usage, true)
            enqueue(3)
            atGate = { day += 7 }
            sender.trigger()
            check(bodies.isEmpty() && queue.pending(Usage).isEmpty())
            atGate = {}
            enqueue(4)
            sender.trigger()
            check(bodies == listOf(4))
        }
        for (fault in listOf(null, IllegalStateException("gate failed"))) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            lateinit var stale: () -> Unit
            gate = UsageGate {
                stale = it
                if (fault != null) throw fault
            }
            check(runCatching(sender::trigger).exceptionOrNull() === fault)
            stale()
            check(bodies.isEmpty() && queue.remembered().isEmpty() && queue.pending(Usage) == listOf(id(1)))
            gate = UsageGate {
                stale()
                check(bodies.isEmpty())
                it()
            }
            sender.trigger()
            check(bodies == listOf(1))
        }
        with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            status = 500
            gate = UsageGate { attempt ->
                gate = UsageGate { it() }
                sender.trigger()
                check(bodies.isEmpty())
                attempt()
                now = now.copy(elapsedMillis = 601_234)
                attempt()
            }
            sender.trigger()
            check(bodies == listOf(1) && queue.pending(Usage) == listOf(id(1)))
            status = 204
            sender.trigger()
            check(bodies == listOf(1, 1) && queue.pending(Usage).isEmpty())
        }
        with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            atGate = {
                consent.decline(Usage)
                consent.grant(Usage, true)
                check(queue.append(Usage, id(1), byteArrayOf(2)))
            }
            sender.trigger()
            check(bodies.isEmpty() && queue.remembered().isEmpty())
            atGate = {}
            sender.trigger()
            check(bodies == listOf(2))
        }
        with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            atGate = {
                check(queue.discard(Usage, id(1)))
                check(queue.append(Usage, id(1), byteArrayOf(2)))
            }
            sender.trigger()
            check(bodies.isEmpty() && queue.remembered().isEmpty())
            atGate = {}
            sender.trigger()
            check(bodies == listOf(2))
        }
        for (retry in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            if (retry) check(queue.reserveUsage(id(1)) == BatchQueue.Reservation.First)
            var reads = 0
            BatchSender(queue, consent, {
                if (++reads == 3) check(queue.discard(Usage, id(1)))
                now
            }, gate, { error("cancelled after reservation") }).trigger()
            check(reads == 3 && queue.pending(Usage).isEmpty())
            check(queue.remembered() == if (retry) listOf(id(1)) else emptyList())
        }
        for (reply in listOf(204, 400, 500, null)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            status = reply
            duringPost = { consent.decline(Usage) }
            sender.trigger()
            triggerAt(4_000_000)
            check(bodies == listOf(1) && queue.pending(Usage).isEmpty())
            check(queue.remembered() == if (reply == 400) emptyList() else listOf(id(1)))
            check(sender.rejected == if (reply == 400) 1 else 0)
        }
        for (reply in listOf(200, 400)) {
            for (replacement in listOf(null, Usage, Diagnostics)) with(Trial()) {
                consent.grant(Usage, true)
                enqueue(1)
                status = reply
                duringPost = {
                    queue.clearPending()
                    queue.forget(setOf(id(1)))
                    if (replacement != null) {
                        check(queue.append(replacement, id(1), byteArrayOf(2)))
                        if (replacement == Usage) check(queue.reserveUsage(id(1)) == BatchQueue.Reservation.First)
                    }
                }
                sender.trigger()
                check(bodies == listOf(1) && sender.rejected == if (reply == 400) 1 else 0)
                check(queue.remembered() == if (replacement == Usage) listOf(id(1)) else emptyList())
                if (replacement == null) check(queue.pending(Usage).isEmpty())
                else check(queue.body(replacement, id(1))?.single() == 2.toByte())
            }
        }
        for (reply in listOf(204, 400, 500, null)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            status = reply
            val removed = mutableListOf<Set<BatchId>>()
            val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
            duringPost = {
                deletion.request()
                check(deletion.pending && removed.isEmpty())
            }
            sender.trigger()
            check(bodies == listOf(1) && deletion.pending)
            repeat(2) { deletion.trigger() }
            if (reply == 400) check(removed.isEmpty()) else check(removed.single() == setOf(id(1)))
            check(!deletion.pending && queue.pending(Usage).isEmpty() && queue.remembered().isEmpty())
        }
        for (forget in listOf(false, true)) with(Trial()) {
            consent.grant(Usage, true)
            enqueue(1)
            val removed = mutableListOf<Set<BatchId>>()
            val deletion = ForgetRequest(queue, settings, consent, { true }) { removed.add(it) }
            duringPost = {
                if (forget) deletion.request()
                throw java.net.SocketTimeoutException()
            }
            sender.trigger()
            check(queue.remembered() == listOf(id(1)) && removed.isEmpty())
            check(deletion.pending == forget && sender.rejected == 0)
            duringPost = {}
            deletion.trigger()
            check(!deletion.pending)
            triggerAt(601_233)
            check(bodies == listOf(1))
            triggerAt(601_234)
            if (forget) {
                check(removed.single() == setOf(id(1)) && queue.remembered().isEmpty())
                check(bodies == listOf(1))
            } else {
                check(removed.isEmpty() && queue.remembered() == listOf(id(1)))
                check(bodies == listOf(1, 1))
            }
            check(queue.pending(Usage).isEmpty())
        }
        println("BatchSenderTest PASS including two interrupted rollbacks, retry timing, withdrawal and deletion")
    }
}
