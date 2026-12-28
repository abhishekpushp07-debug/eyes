package studio.services.core.fake

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.services.core.identity.Identity
import studio.services.core.identity.IdentityState

/** A serialized test driver supplies platform events and the result of the next button press. */
public class FakeIdentity(initial: IdentityState = IdentityState.SignedOut) : Identity {
    private val current = MutableStateFlow(initial)
    internal var session: Any = Any()
        private set
    override val state: StateFlow<IdentityState> = current.asStateFlow()
    public var requests: Int = 0
        private set
    public var nextSignIn: IdentityState? = null

    public fun publish(value: IdentityState) {
        nextSignIn = null
        val previous = (current.value as? IdentityState.SignedIn)?.player
        if (previous !== (value as? IdentityState.SignedIn)?.player) session = Any()
        current.value = value
    }

    override suspend fun signIn(): IdentityState {
        if (current.value == IdentityState.SignedOut) {
            requests++
            publish(nextSignIn ?: IdentityState.SignedOut)
        }
        return current.value
    }
}
