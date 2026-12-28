package studio.services.core.identity

import kotlinx.coroutines.flow.StateFlow

/** The adapter reuses this opaque handle for one profile. No platform ID crosses the port. */
public class PlayerRef {
    override fun toString(): String = "PlayerRef"
}

public sealed interface IdentityState {
    public data object Unavailable : IdentityState

    public data object SignedOut : IdentityState

    public data class SignedIn(
        val player: PlayerRef,
        val displayName: String,
    ) : IdentityState {
        override fun toString(): String = "SignedIn"
    }
}

public interface Identity {
    public val state: StateFlow<IdentityState>

    /** Only a player pressing the sign-in button initiates this request. */
    public suspend fun signIn(): IdentityState
}
