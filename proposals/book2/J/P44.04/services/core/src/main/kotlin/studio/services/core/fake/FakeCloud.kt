package studio.services.core.fake

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.CloudSaves
import studio.services.core.identity.IdentityState
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.PlayerRef

/** Drive all simulated phones and stores on one serialized dispatcher. */
public class FakeCloud private constructor(
    private val store: Store,
    private val identity: FakeIdentity,
    private val profile: Profile,
) : CloudSaves {
    public class Phone private constructor(
        initial: IdentityState,
        private var profiles: MutableMap<PlayerRef, Profile>?,
    ) {
        public constructor(initial: IdentityState = IdentityState.SignedOut) : this(initial, mutableMapOf())

        public val identity: FakeIdentity = FakeIdentity(initial)

        /** Move this install's settings once. A new host starts without a live sign-in or client. */
        public fun restart(): Phone? {
            val retained = profiles ?: return null
            profiles = null
            retained.values.forEach { it.client = null }
            return Phone(IdentityState.SignedOut, retained)
        }

        /** Replacing a client retires its outstanding work, even without a sign-out. */
        public fun connect(store: Store): FakeCloud {
            val profile = checkNotNull(profiles) { "Retired phone" }.getOrPut(store.player, ::Profile)
            return FakeCloud(store, identity, profile)
        }
    }

    private class Profile {
        var client: Any? = null
        val choices = mutableMapOf<TitleId, Choice>()
    }

    public class Store(internal val player: PlayerRef) {
        // A delete leaves a distinct revision so a suspended first upload cannot undo it.
        internal class Revision(val save: Pair<CloudMeta, ByteArray>?)
        internal val saves = mutableMapOf<TitleId, Revision>()
    }

    private class Choice(val allowed: Boolean)

    private val client = Any().also { profile.client = it }
    private val script = ArrayDeque<suspend () -> Failure?>()

    private fun refusal(session: Any = identity.session): Failure? =
        when {
            profile.client !== client -> Failure.Conflict
            identity.session !== session || (identity.state.value as? SignedIn)?.player !== store.player ->
                Failure.NotSignedIn
            else -> null
        }

    public var downloadedBytes: Long = 0
        private set
    public var uploadAttempts: Int = 0
        private set

    /** Null means unanswered or no access. A refusal survives sign-out on this simulated phone. */
    public fun consent(title: TitleId): Boolean? = if (refusal() == null) profile.choices[title]?.allowed else null

    /** A settings edit applies once to the same profile session, title and previous answer. */
    public fun editConsent(title: TitleId): ((Boolean) -> Boolean)? {
        if (refusal() != null) return null
        val choices = profile.choices
        val session = identity.session
        val previous = choices[title]
        return { allowed ->
            val current = refusal(session) == null && choices[title] === previous
            if (current) choices[title] = Choice(allowed)
            current
        }
    }

    /** Each step may suspend before dispatch, then return a failure or null to proceed. */
    public fun enqueue(step: suspend () -> Failure?) {
        script.addLast(step)
    }

    private suspend fun <T> call(
        title: TitleId,
        upload: Boolean = false,
        action: (Store.Revision?) -> CloudResult<T>,
    ): CloudResult<T> {
        currentCoroutineContext().ensureActive()
        refusal()?.let { return it }
        val session = identity.session
        val previous = store.saves[title]
        val choice = profile.choices[title]
        if (upload) {
            if (choice?.allowed != true) return Failure.ConsentRequired
            uploadAttempts++
        }
        val failure = script.removeFirstOrNull()?.invoke()
        currentCoroutineContext().ensureActive()
        refusal(session)?.let { return it }
        if (upload && profile.choices[title] !== choice) return Failure.ConsentRequired
        if (failure != null) return failure
        if (store.saves[title] !== previous) return Failure.Conflict
        return action(previous)
    }

    override suspend fun peek(title: TitleId): CloudResult<CloudMeta?> = call(title) {
        Success(it?.save?.first)
    }

    override suspend fun download(title: TitleId): CloudResult<ByteArray> = call(title) {
        val bytes = it?.save?.second ?: return@call Failure.Missing
        downloadedBytes += bytes.size
        Success(bytes.copyOf())
    }

    override suspend fun upload(title: TitleId, bytes: ByteArray, meta: CloudMeta): CloudResult<Unit> {
        refusal()?.let { return it }
        if (profile.choices[title]?.allowed != true) return Failure.ConsentRequired
        val snapshot = bytes.copyOf()
        return call(title, upload = true) {
            store.saves[title] = Store.Revision(meta to snapshot)
            Success(Unit)
        }
    }

    override suspend fun delete(title: TitleId): CloudResult<Unit> = call(title) {
        store.saves[title] = Store.Revision(null)
        Success(Unit)
    }
}
