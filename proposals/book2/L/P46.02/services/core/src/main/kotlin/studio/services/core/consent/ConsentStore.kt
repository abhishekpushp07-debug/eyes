package studio.services.core.consent

import studio.services.core.consent.ConsentState.Declined
import studio.services.core.consent.ConsentState.Granted
import studio.services.core.consent.ConsentState.Unknown

// In-memory stand-in for one app-scoped settings entry, shared across screen and store recreation.
class ConsentSettings {
    internal var minor = false
    internal val states = mutableMapOf<Purpose, ConsentState>()
    internal val pendingClear = mutableSetOf<Purpose>()
}

// Single writer. Queue operations and final send admission must run on that same writer.
class AppConsentStore(
    private val settings: ConsentSettings,
    private val wordsVersion: (Purpose) -> Int,
    private val day: () -> Int,
    private val clearQueue: (Purpose) -> Unit
) : ConsentStore {
    init {
        settings.pendingClear.toList().forEach(::purge)
    }

    val minor get() = settings.minor

    override fun state(purpose: Purpose): ConsentState {
        if (minor) return Declined
        val current = settings.states[purpose] ?: Unknown
        if (current !is Granted || current.wordsVersion == wordsVersion(purpose)) return current
        revoke(purpose, Unknown)
        return Unknown
    }

    override fun grant(purpose: Purpose, adult: Boolean) {
        if (minor || (purpose == Purpose.Usage && !adult)) return
        if (state(purpose) is Granted) return
        if (purpose in settings.pendingClear) purge(purpose)
        settings.states[purpose] = Granted(wordsVersion(purpose), day())
    }

    override fun decline(purpose: Purpose) = revoke(purpose, Declined)

    // A missing adult statement is not an explicit under-eighteen answer.
    fun answerMinor() {
        settings.minor = true
        settings.pendingClear.addAll(Purpose.entries)
        try {
            decline(Purpose.Usage)
        } finally {
            decline(Purpose.Diagnostics)
        }
    }

    private fun revoke(purpose: Purpose, next: ConsentState) {
        settings.states[purpose] = next
        settings.pendingClear.add(purpose)
        purge(purpose)
    }

    private fun purge(purpose: Purpose) {
        clearQueue(purpose)
        settings.pendingClear.remove(purpose)
    }
}
