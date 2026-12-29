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

// Share one instance per app. replace must durably commit the whole setting or throw.
class ConsentSettings(initial: ConsentSnapshot, private val replace: (ConsentSnapshot) -> Unit) {
    constructor() : this(ConsentSnapshot(), {}) // In-memory fixture.

    internal var snapshot = initial
        private set

    internal fun commit(next: ConsentSnapshot) {
        replace(next)
        snapshot = next
    }

    internal fun revoke(next: ConsentSnapshot) {
        snapshot = next // Refuse new sends even if the first write fails.
        replace(next)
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

    override fun state(purpose: Purpose): ConsentState {
        val current = settings.snapshot[purpose].state
        if (current !is Granted || current.wordsVersion == wordsVersion(purpose)) return current
        revoke(purpose, Unknown)
        return Unknown
    }

    override fun grant(purpose: Purpose, adult: Boolean) {
        if (minor || (purpose == Usage && !adult)) return
        if (state(purpose) is Granted) return
        purge(purpose)
        val grant = ConsentDecision(Granted(wordsVersion(purpose), day()))
        settings.commit(settings.snapshot.withDecision(purpose, grant))
    }

    override fun decline(purpose: Purpose) = revoke(purpose, Declined)

    // A missing adult statement is not an explicit under-eighteen answer.
    fun answerMinor() {
        val blocked = ConsentDecision(Declined, pendingClear = true)
        try {
            settings.revoke(ConsentSnapshot(blocked, blocked, minor = true))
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
