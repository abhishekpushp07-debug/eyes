package studio.services.core.games

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import studio.services.core.identity.Identity
import studio.services.core.identity.IdentityState
import studio.services.core.identity.PlayerRef

/** Check allowed immediately before submission. Only a platform confirmation returns true. */
public fun interface Achievements {
    public suspend fun unlock(platformId: String, allowed: () -> Boolean): Boolean
}

/** One serialized owner per title version and client. Local saves remain the source of earned ids. */
public class AchievementReport(
    private val identity: Identity,
    private val session: () -> Any,
    private val service: Achievements,
) {
    public enum class Surface { TitlePage, Hub, Phone, Other }

    private var current: Visit? = null
    private var confirmedSession: Any? = null
    private var confirmedPlayer: PlayerRef? = null
    private val confirmed = mutableSetOf<String>()

    /** Call on each transition, including departures. Retire the former owner before replacement. */
    public fun enter(surface: Surface): Visit? {
        current = null
        if (surface != Surface.TitlePage) return null
        val player = (identity.state.value as? IdentityState.SignedIn)?.player ?: return null
        val generation = session()
        if (confirmedSession !== generation || confirmedPlayer !== player) {
            confirmed.clear()
            confirmedSession = generation
            confirmedPlayer = player
        }
        return Visit {
            session() === generation && (identity.state.value as? IdentityState.SignedIn)?.player === player
        }.also { current = it }
    }

    public inner class Visit internal constructor(private val signedIn: () -> Boolean) {
        private var started = false

        /** Flush once per visit. An unconfirmed id remains eligible on the next visit. */
        public suspend fun report(earnedPlatformIds: Set<String>) {
            if (started || current !== this || !signedIn()) return
            started = true
            val context = currentCoroutineContext()
            for (id in earnedPlatformIds.toHashSet().sorted()) {
                if (!context.isActive || current !== this || !signedIn()) return
                if (id.isBlank() || id in confirmed) continue
                var active = true
                val success = try {
                    service.unlock(id) { active && context.isActive && current === this && signedIn() }
                } finally {
                    active = false
                }
                if (success && context.isActive && current === this && signedIn()) confirmed.add(id)
            }
        }
    }
}
