package studio.services.core.consent

enum class Purpose { Usage, Diagnostics }

sealed interface ConsentState {
    data object Unknown : ConsentState
    data object Declined : ConsentState
    data class Granted(val wordsVersion: Int, val day: Int) : ConsentState
}

interface ConsentStore {
    fun state(purpose: Purpose): ConsentState
    fun grant(purpose: Purpose, adult: Boolean)
    fun decline(purpose: Purpose)
}
