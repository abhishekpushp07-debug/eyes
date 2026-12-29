package studio.services.core

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentDecision
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.ConsentSnapshot
import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentState.Unknown
import studio.services.core.consent.Purpose
import studio.services.core.consent.Withdrawal
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage

object ConsentTest {
    @JvmStatic fun main(args: Array<String>) {
        var cases = 0
        fun case(body: () -> Unit) {
            body()
            cases++
        }
        val settings = ConsentSettings()
        val queue = mutableListOf<Purpose>()
        var usageVersion = 1
        var fail = false
        fun reopen() = AppConsentStore(settings, { if (it == Usage) usageVersion else 1 }, { 12 }) { target ->
            if (fail && target == Usage) error("synthetic clear failure")
            queue.removeAll { it == target }
        }
        val store = reopen()
        case {
            check(Purpose.entries.all { store.state(it) == Unknown })
            store.grant(Usage, false)
            check(store.state(Usage) == Unknown && !store.minor)
        }
        case {
            store.grant(Diagnostics, false)
            check(store.state(Diagnostics) == Granted(1, 12) && store.state(Usage) == Unknown)
            store.grant(Usage, true)
            check(reopen().state(Usage) == Granted(1, 12))
        }
        case {
            queue.addAll(listOf(Usage, Diagnostics, Usage))
            store.decline(Usage)
            check(queue == listOf(Diagnostics) && store.state(Usage) == Declined)
            check(store.state(Diagnostics) == Granted(1, 12))
        }
        case {
            store.grant(Usage, true)
            queue.add(Usage)
            usageVersion++
            check(reopen().state(Usage) == Unknown && queue == listOf(Diagnostics))
            check(store.state(Diagnostics) == Granted(1, 12))
        }
        case {
            store.grant(Usage, true)
            check(store.state(Usage) == Granted(2, 12))
            queue.add(Usage)
            fail = true
            check(runCatching { store.decline(Usage) }.isFailure)
            check(runCatching { reopen().grant(Usage, true) }.isFailure)
            check(store.state(Usage) == Declined)
            fail = false
            reopen().grant(Usage, true)
            check(store.state(Usage) == Granted(2, 12) && Usage !in queue)
        }
        case {
            queue.add(Usage)
            store.answerMinor()
            check(queue.isEmpty() && store.minor)
            val again = reopen()
            Purpose.entries.forEach { again.grant(it, true) }
            check(again.minor && Purpose.entries.all { again.state(it) == Declined })
        }
        case {
            val other = ConsentSettings()
            val pending = Purpose.entries.toMutableSet()
            fun recover(failure: Boolean) = AppConsentStore(other, { 1 }, { 12 }) {
                if (failure && it == Usage) error("synthetic clear failure")
                pending.remove(it)
            }
            val first = recover(true)
            Purpose.entries.forEach { first.grant(it, true) }
            check(runCatching { first.answerMinor() }.isFailure)
            check(pending == setOf(Usage) && Purpose.entries.all { first.state(it) == Declined })
            val next = recover(false)
            check(pending.isEmpty() && next.minor)
            next.grant(Usage, true)
            check(next.state(Usage) == Declined)
        }
        var saved = ConsentSnapshot()
        val writes = mutableListOf<ConsentSnapshot>()
        val cleared = mutableListOf<Purpose>()
        var failWrite = false
        var failClear = false
        fun freshStore(): AppConsentStore {
            val fresh = ConsentSettings(saved) {
                if (failWrite) error("write interrupted")
                writes.add(it)
                saved = it
            }
            return AppConsentStore(fresh, { usageVersion }, { 14 }) {
                if (failClear && it == Usage) error("purge interrupted")
                cleared.add(it)
            }
        }
        case {
            val first = freshStore()
            failWrite = true
            check(runCatching { first.grant(Usage, true) }.exceptionOrNull()?.message == "write interrupted")
            check(first.state(Usage) == Unknown && saved == ConsentSnapshot())
            failWrite = false
            first.grant(Usage, true)
            first.grant(Diagnostics, false)
            check(freshStore().state(Usage) == Granted(2, 14))
        }
        case {
            failClear = true
            check(runCatching { freshStore().decline(Usage) }.exceptionOrNull()?.message == "purge interrupted")
            check(saved.usage == ConsentDecision(Declined, pendingClear = true))
            check(saved.diagnostics == ConsentDecision(Granted(2, 14)))
            failClear = false
            val next = freshStore()
            check(cleared == listOf(Usage) && saved.usage == ConsentDecision(Declined))
            next.grant(Usage, true)
            check(freshStore().state(Usage) == Granted(2, 14))
        }
        case {
            val first = freshStore()
            failWrite = true
            check(runCatching { first.decline(Usage) }.exceptionOrNull()?.message == "write interrupted")
            check(first.state(Usage) == Declined && cleared == listOf(Usage, Usage))
            check(runCatching { first.grant(Usage, true) }.isFailure && first.state(Usage) == Declined)
            failWrite = false
            first.decline(Usage)
            check(freshStore().state(Usage) == Declined)
        }
        case {
            freshStore().grant(Usage, true)
            usageVersion++
            failClear = true
            check(runCatching { freshStore().state(Usage) }.exceptionOrNull()?.message == "purge interrupted")
            check(saved.usage == ConsentDecision(Unknown, pendingClear = true))
            failClear = false
            val next = freshStore()
            check(next.state(Usage) == Unknown && saved.usage == ConsentDecision())
            next.grant(Usage, true)
            next.grant(Diagnostics, false)
            check(saved.diagnostics == ConsentDecision(Granted(3, 14)))
        }
        case {
            writes.clear()
            cleared.clear()
            failClear = true
            check(runCatching { freshStore().answerMinor() }.exceptionOrNull()?.message == "purge interrupted")
            val blocked = ConsentDecision(Declined, pendingClear = true)
            check(writes.first() == ConsentSnapshot(blocked, blocked, minor = true))
            check(cleared == listOf(Diagnostics))
            check(saved == writes.first().copy(diagnostics = ConsentDecision(Declined)))
            failClear = false
            val next = freshStore()
            check(cleared == listOf(Diagnostics, Usage) && next.minor)
            Purpose.entries.forEach { next.grant(it, true) }
            check(Purpose.entries.all { next.state(it) == Declined })
            check(saved.usage == ConsentDecision(Declined) && saved.minor)
        }
        case {
            val granted = ConsentDecision(Granted(1, 1))
            check(runCatching { granted.copy(pendingClear = true) }.isFailure)
            check(runCatching { saved.copy(usage = granted) }.isFailure)
        }
        case {
            val original = ConsentSnapshot(usage = ConsentDecision(Granted(1, 9)))
            var disk = original
            var unavailable = true
            val waiting = mutableListOf(Usage, Diagnostics, Usage)
            val authority = ConsentSettings(disk) {
                if (unavailable) error("settings unavailable")
                disk = it
            }
            fun retry() = AppConsentStore(authority, { 1 }, { 9 }) { purpose ->
                if (unavailable) error("queue unavailable")
                waiting.removeAll { it == purpose }
            }
            val first = retry()
            check(runCatching { first.decline(Usage) }.isFailure)
            check(first.state(Usage) == Declined && disk == original && Usage in waiting)
            check(runCatching { first.grant(Usage, true) }.isFailure)
            check(runCatching { retry() }.isFailure)
            check(first.state(Usage) == Declined)
            unavailable = false
            val next = retry()
            check(waiting == listOf(Diagnostics) && disk.usage == ConsentDecision(Declined))
            next.grant(Usage, true)
            check(disk == original && waiting == listOf(Diagnostics))
        }
        case {
            check(runCatching { Withdrawal(Granted(1, 9), null, false) }.isFailure)
            check(runCatching { Withdrawal(null, Declined, true) }.isFailure)
            check(runCatching { Withdrawal(null, null, false) }.isFailure)
        }
        for (minor in listOf(false, true)) for (settingsFirst in listOf(false, true)) case {
            val grant = ConsentDecision(Granted(1, 9))
            val original = ConsentSnapshot(grant, grant)
            var disk = original
            var blockSettings = true
            var blockQueue = true
            val waiting = Purpose.entries.toMutableSet()
            val journal = object : ConsentSettings.Journal {
                var mark: Withdrawal? = null
                var blockRetirement = false
                override fun read() = mark
                override fun replace(withdrawal: Withdrawal?) {
                    if (withdrawal == null && blockRetirement) error("retirement interrupted")
                    mark = withdrawal
                }
            }
            fun restart(): AppConsentStore {
                val authority = ConsentSettings(disk, journal) {
                    if (blockSettings) error("settings unavailable")
                    disk = it
                }
                return AppConsentStore(authority, { 1 }, { 9 }) {
                    if (blockQueue) error("queue unavailable")
                    waiting.remove(it)
                }
            }
            val first = restart()
            check(runCatching { if (minor) first.answerMinor() else first.decline(Usage) }.isFailure)
            check(disk == original && waiting.size == 2 && journal.mark != null)
            check(first.state(Usage) == Declined && first.minor == minor)
            check(runCatching { restart() }.isFailure)
            blockSettings = !settingsFirst
            blockQueue = settingsFirst
            check(runCatching { restart() }.isFailure && journal.mark != null)
            check((Usage in waiting) == blockQueue)
            blockQueue = false
            blockSettings = false
            journal.blockRetirement = true
            check(runCatching { restart() }.isFailure && journal.mark != null)
            check(disk.usage == ConsentDecision(Declined) && Usage !in waiting)
            journal.blockRetirement = false
            val recovered = restart()
            check(journal.mark == null && recovered.minor == minor)
            check(recovered.state(Usage) == Declined && disk.minor == minor)
            check((Diagnostics in waiting) == !minor)
            check(disk.diagnostics == if (minor) ConsentDecision(Declined) else grant)
            recovered.grant(Usage, true)
            check(restart().state(Usage) == if (minor) Declined else grant.state)
        }
        println("ConsentTest passed $cases cases")
    }
}
