package studio.services.core

import studio.services.core.consent.AppConsentStore
import studio.services.core.consent.ConsentSettings
import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentState.Unknown
import studio.services.core.consent.Purpose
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
        println("ConsentTest passed $cases cases")
    }
}
