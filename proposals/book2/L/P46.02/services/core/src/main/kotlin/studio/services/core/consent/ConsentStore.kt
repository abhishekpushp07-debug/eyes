package studio.services.core.consent

import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentState.Unknown
import studio.services.core.consent.Purpose.Diagnostics
import studio.services.core.consent.Purpose.Usage

data class ConsentDecision(val state: ConsentState = Unknown, val pendingClear: Boolean = false) {
    init {
        require(!pendingClear || state !is Granted)
    }
}

// One immutable app-scoped setting, including recovery work for both queues.
data class ConsentSnapshot(
    val usage: ConsentDecision = ConsentDecision(),
    val diagnostics: ConsentDecision = ConsentDecision(),
    val minor: Boolean = false
) {
    init {
        require(!minor || (usage.state == Declined && diagnostics.state == Declined))
    }

    internal operator fun get(purpose: Purpose) = when (purpose) {
        Usage -> usage
        Diagnostics -> diagnostics
    }

    internal fun withDecision(purpose: Purpose, decision: ConsentDecision) = when (purpose) {
        Usage -> copy(usage = decision)
        Diagnostics -> copy(diagnostics = decision)
    }
}

// A separate durable setting may only restrict permission. Null means no outstanding withdrawal.
data class Withdrawal(val usage: ConsentState?, val diagnostics: ConsentState?, val minor: Boolean) {
    init {
        require(usage !is Granted && diagnostics !is Granted)
        require(usage != null || diagnostics != null)
        require(!minor || (usage == Declined && diagnostics == Declined))
    }

    internal fun applyTo(saved: ConsentSnapshot): ConsentSnapshot {
        if (saved.minor && !minor) return saved
        return ConsentSnapshot(
            usage?.let { ConsentDecision(it, true) } ?: saved.usage,
            diagnostics?.let { ConsentDecision(it, true) } ?: saved.diagnostics,
            minor
        )
    }
}

// Both writes must be synchronous atomic replacements on one app writer.
class ConsentSettings(
    initial: ConsentSnapshot,
    private val journal: Journal?,
    private val replace: (ConsentSnapshot) -> Unit
) {
    interface Journal {
        fun read(): Withdrawal?
        fun replace(withdrawal: Withdrawal?)
    }

    constructor(initial: ConsentSnapshot, replace: (ConsentSnapshot) -> Unit) : this(initial, null, replace)
    constructor() : this(ConsentSnapshot(), {}) // In-memory fixture.

    private var pending = journal?.read()
    internal var snapshot = pending?.applyTo(initial) ?: initial
        private set

    init {
        // A restored setting may reuse objects from another writer or even across purposes.
        invalidatePendingWork()
    }

    internal fun invalidatePendingWork() {
        fun refresh(decision: ConsentDecision): ConsentDecision {
            val grant = decision.state as? Granted ?: return decision
            return decision.copy(state = grant.copy())
        }
        snapshot = snapshot.copy(usage = refresh(snapshot.usage), diagnostics = refresh(snapshot.diagnostics))
    }

    internal fun commit(next: ConsentSnapshot) {
        replace(next)
        if (pending != null && !next.usage.pendingClear && !next.diagnostics.pendingClear) {
            journal?.replace(null)
            pending = null
        }
        snapshot = next
    }

    internal fun revoke(next: ConsentSnapshot) {
        snapshot = next
        try {
            if (journal != null) {
                // The minor lock covers both purposes even when only one queue needs clearing.
                val mark = Withdrawal(
                    next.usage.takeIf { next.minor || it.pendingClear }?.state,
                    next.diagnostics.takeIf { next.minor || it.pendingClear }?.state,
                    next.minor
                )
                pending = mark
                journal.replace(mark)
            }
        } finally {
            replace(next)
        }
    }
}

// Single writer. Queue operations and final send admission must run on that same writer.
class AppConsentStore(
    private val settings: ConsentSettings,
    private val wordsVersion: (Purpose) -> Int,
    private val day: () -> Int,
    private val clearQueue: (Purpose) -> Unit
) : ConsentStore {
    init {
        recover()
    }

    val minor get() = settings.snapshot.minor

    /** Before profile replacement or deletion, retire captured grants while keeping app-wide choices. */
    fun invalidatePendingWork() = settings.invalidatePendingWork()

    override fun state(purpose: Purpose): ConsentState {
        val current = settings.snapshot[purpose].state
        if (current !is Granted || current.wordsVersion == wordsVersion(purpose)) return current
        revoke(purpose, Unknown)
        return Unknown
    }

    override fun grant(purpose: Purpose, adult: Boolean) {
        if (minor || (purpose == Usage && !adult)) return
        grantSelected(purpose == Usage, purpose == Diagnostics)
    }

    override fun decline(purpose: Purpose) = revoke(purpose, Declined)

    // One fresh two-switch answer. Only withdrawals are ever replayed by recovery.
    fun recordChoices(usage: Boolean, diagnostics: Boolean, adult: Boolean) {
        if (minor) return recover()
        when {
            !usage && !diagnostics -> return declineBoth(minor = false)
            !usage -> decline(Usage)
            !diagnostics -> decline(Diagnostics)
        }
        if (usage && !adult) return
        grantSelected(usage, diagnostics)
    }

    private fun grantSelected(usage: Boolean, diagnostics: Boolean) {
        val addUsage = usage && state(Usage) !is Granted
        val addDiagnostics = diagnostics && state(Diagnostics) !is Granted
        if (!addUsage && !addDiagnostics) return
        recover()
        val today = day()
        fun decision(purpose: Purpose) = ConsentDecision(Granted(wordsVersion(purpose), today))
        val saved = settings.snapshot
        settings.commit(saved.copy(
            usage = if (addUsage) decision(Usage) else saved.usage,
            diagnostics = if (addDiagnostics) decision(Diagnostics) else saved.diagnostics
        ))
    }

    // A missing adult statement is not an explicit under-eighteen answer.
    fun answerMinor() = declineBoth(minor = true)

    private fun declineBoth(minor: Boolean) {
        val blocked = ConsentDecision(Declined, pendingClear = true)
        try {
            settings.revoke(ConsentSnapshot(blocked, blocked, minor))
        } finally {
            recover()
        }
    }

    private fun revoke(purpose: Purpose, next: ConsentState) {
        try {
            settings.revoke(settings.snapshot.withDecision(purpose, ConsentDecision(next, pendingClear = true)))
        } finally {
            purge(purpose)
        }
    }

    private fun recover() {
        try {
            purge(Usage)
        } finally {
            purge(Diagnostics)
        }
    }

    private fun purge(purpose: Purpose) {
        val decision = settings.snapshot[purpose]
        if (!decision.pendingClear) return
        clearQueue(purpose)
        settings.commit(settings.snapshot.withDecision(purpose, decision.copy(pendingClear = false)))
    }
}
