package studio.services.core

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.util.zip.CRC32
import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.Purpose.Usage
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.telemetry.*

private class Disk(private val file: Path, var kill: Boolean = false) : QueueFile {
    private val temp = file.resolveSibling("staging")
    var failMove = false
    var faults = 0
    override fun reportCorruptSnapshot() { faults++ }
    override fun read(): ByteArray {
        Files.deleteIfExists(temp)
        return if (Files.notExists(file)) byteArrayOf() else Files.readAllBytes(file)
    }

    override fun replace(bytes: ByteArray) {
        Files.write(temp, bytes)
        FileChannel.open(temp, WRITE).use { it.force(true) }
        if (kill) Runtime.getRuntime().halt(79)
        if (failMove) throw IOException("interrupted before atomic move")
        Files.move(temp, file, REPLACE_EXISTING, ATOMIC_MOVE)
    }
}

object BatchQueueTest {
    private fun id(n: Int) = BatchId(0L, n.toLong())

    private fun haltBeforeCommit(file: Path, vararg operation: String) {
        val child = ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", System.getProperty("java.class.path"), BatchQueueTest::class.java.name, file.toString(), *operation
        ).inheritIO().start()
        check(child.waitFor() == 79 && Files.exists(file.resolveSibling("staging")))
    }

    private fun retryAge(file: Path) {
        var day = 10
        val disk = Disk(file)
        val q = BatchQueue(disk) { day }
        val batch = id(20)
        fun timeout(sent: Int = 10) {
            day = 10
            check(q.append(Usage, batch, byteArrayOf(1)))
            day = sent
            check(q.reserveUsage(batch) == BatchQueue.Reservation.First)
        }
        fun retry(at: Int): BatchQueue.UsageSelection {
            day = at
            val ticket = checkNotNull(q.selectUsage())
            check(q.reserveUsage(ticket) == BatchQueue.Reservation.Retry)
            return ticket
        }
        fun expires(sent: Int) {
            val reopened = BatchQueue(disk) { day }
            day = sent + 29
            check(reopened.remembered() == listOf(batch)) { "Missing reference on day $day" }
            day++
            check(reopened.remembered().isEmpty()) { "Stale reference on day $day" }
        }

        timeout()
        val original = disk.read()
        q.withDeletionSelection { ids ->
            val ticket = retry(11)
            q.cancelUsage(ticket)
            check(ids.isEmpty() && !q.currentUsage(ticket))
            q.finishUsage(ticket, accepted = true)
            true
        }
        check(disk.read().contentEquals(original))
        val withdrawn = retry(12)
        q.clear(Usage)
        q.cancelUsage(withdrawn)
        expires(10)

        timeout()
        val replaced = retry(11)
        day = 12
        check(q.reserveUsage(batch) == BatchQueue.Reservation.Retry)
        q.cancelUsage(replaced)
        q.cancelUsage(retry(13))
        expires(12)

        timeout(12)
        val rolledBack = retry(11)
        q.finishUsage(rolledBack, accepted = true)
        expires(12)

        timeout()
        val late = retry(11)
        day = 40
        q.cancelUsage(late)
        check(disk.read().isEmpty())

        timeout()
        haltBeforeCommit(file, "cancel")
        expires(11) // The staged cancellation never committed. The dispatch remains uncertain on restart.
        check(!Files.exists(file.resolveSibling("staging")) && disk.faults == 0)
    }

    private fun interruptedRollback(file: Path) {
        val body = byteArrayOf(5)
        val key = id(40)
        val other = id(41)
        for (retry in listOf(false, true)) {
            var day = 10
            val disk = Disk(file)
            val original = BatchQueue(disk) { day }
            check(original.append(Usage, key, body) && original.append(Diagnostics, other, body))
            if (retry) check(original.reserveUsage(key) == BatchQueue.Reservation.First)
            day = 11
            val old = checkNotNull(original.selectUsage())
            val kind = if (retry) BatchQueue.Reservation.Retry else BatchQueue.Reservation.First
            check(original.reserveUsage(old) == kind)
            val committed = Files.readAllBytes(file)
            disk.failMove = true
            check(runCatching { original.cancelUsage(old) }.exceptionOrNull() is IOException)
            val staged = file.resolveSibling("staging")
            check(Files.readAllBytes(file).contentEquals(committed))
            check(!Files.readAllBytes(staged).contentEquals(committed) && original.currentUsage(old))

            // Stop the failed writer. Reopening must discard the staged cancellation, even on a first send.
            day = 12
            val recovered = Disk(file)
            val queue = BatchQueue(recovered) { day }
            val live = checkNotNull(queue.selectUsage())
            check(!Files.exists(staged) && recovered.read().contentEquals(committed))
            check(queue.reserveUsage(live) == BatchQueue.Reservation.Retry)
            queue.cancelUsage(old)
            queue.finishUsage(old, accepted = false)
            check(!queue.currentUsage(old) && queue.currentUsage(live))
            check(queue.usageBody(live)?.contentEquals(body) == true)
            queue.clear(Usage)
            queue.cancelUsage(live)
            check(queue.pending(Usage).isEmpty() && queue.pending(Diagnostics) == listOf(other))
            day = 40
            check(queue.remembered() == listOf(key))
            day++
            check(queue.remembered().isEmpty() && recovered.read().isEmpty() && recovered.faults == 0)
        }
    }

    private fun clockReplacement(file: Path) {
        var atDay: (() -> Unit)? = null
        val q = BatchQueue(Disk(file)) {
            val action = atDay
            atDay = null
            action?.invoke()
            11
        }
        val key = id(21)
        val bytes = byteArrayOf(7)
        fun reset() {
            q.clearPending()
            q.forget(setOf(key))
        }
        fun usage(reserve: Boolean): BatchQueue.UsageSelection {
            reset()
            check(q.append(Usage, key, bytes))
            val ticket = checkNotNull(q.selectUsage())
            if (reserve) check(q.reserveUsage(ticket) == BatchQueue.Reservation.First)
            return ticket
        }
        fun replaceUsage(reserve: Boolean = true, call: (BatchQueue.UsageSelection) -> Unit) {
            val old = usage(reserve)
            lateinit var replacement: BatchQueue.UsageSelection
            atDay = { replacement = usage(true) }
            call(old)
            check(q.currentUsage(replacement) && q.usageBody(replacement)?.contentEquals(bytes) == true)
            check(q.remembered() == listOf(key))
        }
        replaceUsage(false) { check(q.reserveUsage(it) == null) }
        replaceUsage { check(q.usageBody(it) == null) }
        replaceUsage { q.cancelUsage(it) }
        replaceUsage { q.finishUsage(it, accepted = false) }
        replaceUsage { q.finishUsage(it, accepted = true) }

        fun crash(reserve: Boolean): BatchQueue.CrashSelection {
            reset()
            check(q.append(Diagnostics, key, bytes))
            val ticket = q.selectCrashes().single()
            if (reserve) check(q.reserveCrash(ticket)?.contentEquals(bytes) == true)
            return ticket
        }
        val pending = crash(false)
        lateinit var replacement: BatchQueue.CrashSelection
        atDay = { replacement = crash(false) }
        check(q.reserveCrash(pending) == null && q.pendingCrash(replacement))
        val admitted = crash(true)
        atDay = { replacement = crash(true) }
        q.finishCrash(admitted, rejected = true)
        check(q.currentCrash(replacement))
        check(q.withDeletionSelection { ids ->
            val copied = ids.toSet()
            check(copied == setOf(key))
            atDay = { replacement = crash(true) }
            q.forget(copied)
            ids.isEmpty() && q.currentCrash(replacement)
        })
    }

    private fun clockReentry(file: Path) {
        var atDay: (() -> Unit)? = null
        var deleting = false
        val q = BatchQueue(Disk(file), { deleting }) {
            val action = atDay
            atDay = null
            action?.invoke()
            12
        }
        val usage = id(30)
        val crash = id(31)
        val bytes = byteArrayOf(7)
        check(q.append(Usage, usage, bytes))
        check(q.append(Diagnostics, crash, bytes))
        val ticket = checkNotNull(q.selectUsage())
        atDay = { check(q.reserveUsage(ticket) == BatchQueue.Reservation.First) }
        check(q.reserveUsage(ticket) == null) { "One ticket acquired two reservations" }
        check(q.currentUsage(ticket))
        q.cancelUsage(ticket)
        check(q.remembered().isEmpty() && q.reserveUsage(ticket) == null)

        for (selectInside in listOf(false, true)) {
            var inner = checkNotNull(q.selectUsage())
            atDay = {
                if (selectInside) inner = checkNotNull(q.selectUsage())
                check(q.reserveUsage(inner) == BatchQueue.Reservation.First)
            }
            check(q.selectUsage() == null && q.currentUsage(inner))
            q.cancelUsage(inner)
        }
        lateinit var report: BatchQueue.CrashSelection
        atDay = { report = q.selectCrashes().single() }
        check(q.selectCrashes().isEmpty() && q.pendingCrash(report))

        val held = checkNotNull(q.selectUsage())
        fun blocked(action: () -> Boolean) {
            atDay = { deleting = true }
            check(action() && deleting)
            deleting = false
        }
        blocked { !q.append(Usage, id(32), bytes) }
        blocked { q.pending(Diagnostics).isEmpty() }
        blocked { q.body(Usage, usage) == null }
        blocked { q.reserveUsage(held) == null }
        blocked { q.reserveCrash(report) == null }
        check(q.pending(Usage) == listOf(usage) && q.pendingCrash(report) && q.remembered().isEmpty())

        // An immediate purge can finish before the clock returns, even with no bodies to clear.
        atDay = { q.clearPending() }
        check(!q.append(Usage, usage, bytes))
        atDay = { q.clear(Diagnostics) }
        check(!q.append(Diagnostics, crash, bytes))
        atDay = { q.clear(Diagnostics) }
        check(q.append(Usage, usage, bytes))
        check(q.pending(Usage) == listOf(usage) && q.pending(Diagnostics).isEmpty())
    }

    private fun ambiguousIds(file: Path) {
        val disk = Disk(file)
        fun frames(day: Int, write: BatchQueue.() -> Unit): ByteArray {
            disk.replace(byteArrayOf())
            BatchQueue(disk) { day }.write()
            return disk.read().let { it.copyOfRange(4, it.size) }
        }
        fun BatchQueue.add(n: Int, crash: Boolean = false) {
            check(append(if (crash) Diagnostics else Usage, id(n), byteArrayOf(n.toByte())))
        }
        fun BatchQueue.reference(n: Int) {
            add(n)
            check(sent(id(n)))
        }
        // Join valid snapshots under one checksum. A usage body followed by its reservation is legal.
        val first = frames(0) {
            add(1)
            add(2)
            add(3, crash = true)
            reference(4)
            reference(5)
            reference(6)
            add(7)
            check(reserveUsage(id(7)) == BatchQueue.Reservation.First)
            add(8, crash = true)
        }
        val second = frames(1) {
            add(1)
            add(2, crash = true)
            reference(3)
            add(4)
            reference(5)
            add(9)
        }
        val bytes = ByteArray(4) + first + second
        ByteBuffer.wrap(bytes).putInt(CRC32().apply { update(bytes, 4, bytes.size - 4) }.value.toInt())
        disk.replace(bytes)
        val queue = BatchQueue(disk) { 1 }
        check(queue.pending(Usage) == listOf(id(7), id(9)))
        check(queue.pending(Diagnostics) == listOf(id(8)))
        check(queue.remembered().sortedBy { it.low } == (3..7).map(::id))
        check(queue.reserveUsage(id(7)) == BatchQueue.Reservation.Retry)
        check(disk.faults == 1)
        check(BatchQueue(disk) { 30 }.remembered().toSet() == setOf(id(3), id(5), id(7)))
        check(BatchQueue(disk) { 31 }.remembered().isEmpty() && disk.faults == 1)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        if (args.isNotEmpty()) {
            val disk = Disk(Path.of(args.first()))
            if (args.size == 1) {
                disk.kill = true
                BatchQueue(disk) { 0 }.append(Usage, id(2), byteArrayOf(7))
            } else {
                check(args[1] == "cancel")
                val q = BatchQueue(disk) { 11 }
                val retry = checkNotNull(q.selectUsage())
                check(q.reserveUsage(retry) == BatchQueue.Reservation.Retry)
                disk.kill = true
                q.cancelUsage(retry)
            }
            error("expected process termination before commit")
        }
        val root = Files.createTempDirectory(Path.of("build/l3"), "queue-")
        try {
            retryAge(root.resolve("retry"))
            interruptedRollback(root.resolve("interrupted"))
            clockReplacement(root.resolve("turnover"))
            clockReentry(root.resolve("reentry"))
            var today = 10
            val ages = BatchQueue(Disk(root.resolve("ages"))) { today }
            check(ages.append(Usage, id(1), byteArrayOf(1)))
            val ticket = checkNotNull(ages.selectUsage())
            check(ages.reserveUsage(ticket) == BatchQueue.Reservation.First)
            check(ages.usageBody(ticket)!!.single() == 1.toByte())
            for (at in listOf(9, 10, 16, 17)) {
                today = at
                check(ages.freshUsage(ticket) == (at in 10..16))
            }
            today = Int.MAX_VALUE
            check(ages.append(Usage, id(2), byteArrayOf(2)))
            val latestDay = checkNotNull(ages.selectUsage())
            check(ages.freshUsage(latestDay))
            today = Int.MIN_VALUE
            check(!ages.freshUsage(latestDay))
            ambiguousIds(root.resolve("ambiguous"))
            var day = 0
            val file = root.resolve("queue")
            fun reopen() = BatchQueue(Disk(file)) { day }
            val q = reopen()
            q.append(Usage, id(1), byteArrayOf(1))
            haltBeforeCommit(file)
            check(reopen().pending(Usage) == listOf(id(1)) && !Files.exists(root.resolve("staging")))
            var deleting = false
            val guarded = BatchQueue(Disk(file), { deleting }) { day }
            val selected = guarded.pending(Usage).single()
            deleting = true
            check(guarded.body(Usage, selected) == null)
            check(guarded.pending(Usage).isEmpty())
            check(!guarded.append(Diagnostics, id(2), byteArrayOf(2)))
            deleting = false
            check(guarded.pending(Usage) == listOf(selected) && guarded.pending(Diagnostics).isEmpty())
            val intact = Files.readAllBytes(file)
            val corrupt = intact.copyOf()
            corrupt[corrupt.lastIndex] = 9
            Files.write(file, corrupt)
            val damaged = Disk(file)
            check(BatchQueue(damaged) { day }.body(Usage, id(1)) == null)
            check(damaged.faults == 1 && Files.size(file) == 0L)
            Files.write(file, intact)
            check(!q.append(Usage, id(1), byteArrayOf(9)))
            check(!q.append(Usage, id(2), ByteArray(32769)))
            for (n in 2..201) q.append(Usage, id(n), byteArrayOf(1))
            check(reopen().pending(Usage) == (2..201).map(::id))
            q.clear(Usage)
            check(Files.size(file) == 0L)
            for (n in 1..8) q.append(Usage, id(n), ByteArray(32768))
            check(reopen().pending(Usage) == (2..8).map(::id) && Files.size(file) <= 262144)
            q.clear(Usage)
            q.append(Usage, id(3), byteArrayOf(3))
            day = 1
            q.append(Usage, id(4), byteArrayOf(4))
            day = 7
            check(reopen().pending(Usage) == listOf(id(4)))
            check(q.sent(id(4)) && !q.sent(id(4)))
            val consent = AppConsentStore(ConsentSettings(), { 1 }, { day }, q::clear)
            consent.grant(Usage, true)
            consent.grant(Diagnostics, true)
            q.append(Diagnostics, id(5), byteArrayOf(5))
            val baseline = Files.readAllBytes(file)
            q.append(Usage, id(6), ByteArray(500) { 6 })
            check(!q.discard(Diagnostics, id(6)) && !q.discard(Usage, id(4)))
            check(q.append(Usage, id(7), byteArrayOf(7)))
            check(q.discard(Usage, id(7)) && !reopen().discard(Usage, id(7)))
            check(reopen().remembered() == listOf(id(4)))
            check(reopen().pending(Usage) == listOf(id(6)))
            val stale = q.pending(Usage).single()
            consent.decline(Usage)
            check(Files.readAllBytes(file).contentEquals(baseline))
            check(reopen().pending(Diagnostics) == listOf(id(5)))
            consent.grant(Usage, true)
            check(q.body(Usage, stale) == null && !q.sent(stale))
            day = 8
            check(q.sent(id(5)))
            day = 6
            check(reopen().remembered() == listOf(id(4), id(5)))
            day = 36
            check(reopen().remembered() == listOf(id(4), id(5)))
            day = 37
            check(reopen().remembered() == listOf(id(5)))
            day = 38
            check(reopen().remembered().isEmpty() && Files.size(file) == 0L)
            check(q.append(Usage, id(8), byteArrayOf(8)) && q.sent(id(8)))
            check(q.append(Diagnostics, id(9), byteArrayOf(9)) && q.sent(id(9)))
            check(q.append(Usage, id(10), byteArrayOf(10)))
            check(q.append(Diagnostics, id(11), byteArrayOf(11)))
            q.forget(setOf(id(8), id(10)))
            check(reopen().pending(Usage) == listOf(id(10)))
            q.clearPending()
            check(reopen().pending(Usage).isEmpty() && reopen().pending(Diagnostics).isEmpty())
            check(reopen().remembered() == listOf(id(9)))
            q.forget(setOf(id(9)))
            check(Files.size(file) == 0L)
            check(q.append(Usage, id(12), byteArrayOf(12)))
            check(q.reserveUsage(id(12)) == BatchQueue.Reservation.First)
            day += 6
            check(reopen().reserveUsage(id(12)) == BatchQueue.Reservation.Retry)
            check(reopen().remembered() == listOf(id(12)))
            day++
            check(reopen().pending(Usage).isEmpty() && q.reserveUsage(id(12)) == null)
            day += 28
            check(reopen().remembered() == listOf(id(12)))
            day++
            check(reopen().remembered().isEmpty())
            check(q.append(Usage, id(13), byteArrayOf(1)))
            val old = checkNotNull(q.selectUsage())
            check(reopen().reserveUsage(old) == null && q.usageBody(old) == null)
            q.clearPending()
            check(q.append(Usage, old.id, byteArrayOf(1)))
            check(q.reserveUsage(old) == null && q.remembered().isEmpty())
            val pick = checkNotNull(q.selectUsage())
            check(q.append(Diagnostics, id(14), byteArrayOf(3)))
            check(q.reserveUsage(pick) == BatchQueue.Reservation.First)
            check(q.currentUsage(pick) && !reopen().currentUsage(pick))
            check(q.usageBody(pick)!!.single() == 1.toByte())
            q.clear(Usage)
            check(q.usageBody(pick) == null)
            check(!q.currentUsage(pick))
            q.cancelUsage(pick)
            check(reopen().remembered().isEmpty() && q.pending(Diagnostics) == listOf(id(14)))
            check(q.append(Usage, old.id, byteArrayOf(2)))
            val replaced = checkNotNull(q.selectUsage())
            check(q.reserveUsage(replaced) == BatchQueue.Reservation.First)
            q.clearPending()
            q.forget(setOf(old.id))
            check(q.append(Usage, old.id, byteArrayOf(4)))
            check(q.reserveUsage(old.id) == BatchQueue.Reservation.First)
            q.cancelUsage(replaced)
            check(q.usageBody(replaced) == null && q.remembered() == listOf(old.id))
            val retry = checkNotNull(q.selectUsage())
            check(q.reserveUsage(retry) == BatchQueue.Reservation.Retry)
            q.discard(Usage, retry.id)
            q.cancelUsage(retry)
            check(reopen().remembered() == listOf(retry.id))
            check(q.append(Diagnostics, id(15), byteArrayOf(5)) && q.sent(id(15)))
            q.withDeletionSelection { ids ->
                check(ids == setOf(retry.id, id(15)))
                q.forget(setOf(retry.id))
                check(q.append(Usage, retry.id, byteArrayOf(4)) && q.sent(retry.id))
                check(ids == setOf(id(15)))
                true
            }
            check(q.append(Usage, id(16), byteArrayOf(6)))
            check(q.reserveUsage(id(16)) == BatchQueue.Reservation.First)
            q.withDeletionSelection { ids ->
                check(id(16) in ids)
                // A same-day retry replaces the reference even when the file bytes are identical.
                check(q.reserveUsage(id(16)) == BatchQueue.Reservation.Retry)
                check(ids == setOf(retry.id, id(15)))
                true
            }
            check(reopen().remembered().toSet() == setOf(retry.id, id(15), id(16)))
            val sent = checkNotNull(q.selectUsage())
            check(q.reserveUsage(sent) == BatchQueue.Reservation.Retry)
            q.clear(Usage)
            day++
            q.finishUsage(sent, accepted = true)
            day += 29
            check(reopen().remembered() == listOf(sent.id) && q.pending(Usage).isEmpty())
            day++
            check(reopen().remembered().isEmpty())
            check(q.append(Usage, id(17), byteArrayOf(7)))
            val first = checkNotNull(q.selectUsage())
            check(q.reserveUsage(first) == BatchQueue.Reservation.First)
            check(q.reserveUsage(first.id) == BatchQueue.Reservation.Retry)
            check(!q.currentUsage(first))
            q.finishUsage(first, accepted = false)
            q.finishUsage(first, accepted = true)
            check(reopen().pending(Usage) == listOf(first.id) && reopen().remembered() == listOf(first.id))
            val latest = checkNotNull(q.selectUsage())
            check(q.reserveUsage(latest) == BatchQueue.Reservation.Retry)
            q.finishUsage(latest, accepted = false)
            check(reopen().pending(Usage).isEmpty() && reopen().remembered() == listOf(first.id))
            check(q.append(Diagnostics, id(18), byteArrayOf(8)))
            val prior = q.selectCrashes().single()
            check(q.pendingCrash(prior))
            check(!q.ownsCrash(prior))
            check(q.reserveCrash(prior)!!.single() == 8.toByte())
            check(!q.pendingCrash(prior))
            check(q.append(Usage, id(19), byteArrayOf(9)))
            check(q.currentCrash(prior) && !reopen().currentCrash(prior))
            check(q.ownsCrash(prior) && !reopen().ownsCrash(prior))
            q.forget(setOf(id(18)))
            check(q.append(Diagnostics, id(18), byteArrayOf(8)))
            check(!q.currentCrash(prior) && q.reserveCrash(prior) == null)
            val replacement = q.selectCrashes().single()
            check(q.reserveCrash(replacement) != null)
            q.finishCrash(prior, rejected = true)
            check(q.currentCrash(replacement))
            check(q.ownsCrash(replacement) && !q.ownsCrash(prior))
            q.finishCrash(replacement, rejected = false)
            check(!q.ownsCrash(replacement))
            q.finishCrash(replacement, rejected = true)
            check(!q.currentCrash(replacement) && id(18) in reopen().remembered())
            q.withPost {
                val failure = runCatching { q.withPost { error("interrupted") } }
                check(failure.exceptionOrNull()?.message == "interrupted")
                check(!q.withDeletionSelection { error("post still active") })
            }
            check(q.withDeletionSelection { id(18) in it })
            println("BatchQueueTest PASS bounds, halt, consent, expiry, rollback, two failed moves and replies")
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
