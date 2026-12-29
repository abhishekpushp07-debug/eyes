package studio.ui.hub.dev

/** Local-only rehearsal policy. No transport, account, product or consent store is accepted. */
public class RehearsalBuild(private val episodeCount: Int) {
    init {
        require(episodeCount > 0)
    }

    public val banner: String = "REHEARSAL BUILD · Offline · All episodes open"

    public fun granted(episode: Int): Boolean = episode in 1..episodeCount

    public fun skipWait(skippable: Boolean): Boolean = skippable

    public enum class Purpose { Usage, Diagnostics }
    public enum class Consent { Declined }
    public enum class Outbound { CloudSync, Purchase, Usage, Diagnostics, Achievement, SignIn }
    public enum class Result { Disconnected }

    public fun state(purpose: Purpose): Consent = when (purpose) {
        Purpose.Usage, Purpose.Diagnostics -> Consent.Declined
    }

    public fun grant(purpose: Purpose, adult: Boolean): Consent = state(purpose)

    public fun decline(purpose: Purpose): Consent = state(purpose)

    public fun request(operation: Outbound): Result = when (operation) {
        Outbound.CloudSync, Outbound.Purchase, Outbound.Usage, Outbound.Diagnostics,
        Outbound.Achievement, Outbound.SignIn -> Result.Disconnected
    }
}
