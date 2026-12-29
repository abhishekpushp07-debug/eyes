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
    public class Phone(initial: IdentityState = IdentityState.SignedOut) {
        public val identity: FakeIdentity = FakeIdentity(initial)
        private val profiles = mutableMapOf<PlayerRef, Profile>()

        /** Replacing a client retires its outstanding work, even without a sign-out. */
        public fun connect(store: Store): FakeCloud {
            val profile = profiles.getOrPut(store.player, ::Profile)
            return FakeCloud(store, identity, profile)
        }
    }

    private class Profile {
        lateinit var client: Any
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
        upload: TitleId? = null,
        action: () -> CloudResult<T>,
    ): CloudResult<T> {
        currentCoroutineContext().ensureActive()
        refusal()?.let { return it }
        val session = identity.session
        val choice = upload?.let(profile.choices::get)
        if (upload != null) {
            if (choice?.allowed != true) return Failure.ConsentRequired
            uploadAttempts++
        }
        val failure = script.removeFirstOrNull()?.invoke()
        currentCoroutineContext().ensureActive()
        refusal(session)?.let { return it }
        if (upload != null && profile.choices[upload] !== choice) return Failure.ConsentRequired
        return failure ?: action()
    }

    override suspend fun peek(title: TitleId): CloudResult<CloudMeta?> = call {
        Success(store.saves[title]?.save?.first)
    }

    override suspend fun download(title: TitleId): CloudResult<ByteArray> = call {
        val bytes = store.saves[title]?.save?.second ?: return@call Failure.Missing
        downloadedBytes += bytes.size
        Success(bytes.copyOf())
    }

    override suspend fun upload(title: TitleId, bytes: ByteArray, meta: CloudMeta): CloudResult<Unit> {
        refusal()?.let { return it }
        if (profile.choices[title]?.allowed != true) return Failure.ConsentRequired
        val snapshot = bytes.copyOf()
        val previous = store.saves[title]
        return call(title) {
            if (store.saves[title] !== previous) return@call Failure.Conflict
            store.saves[title] = Store.Revision(meta to snapshot)
            Success(Unit)
        }
    }

    override suspend fun delete(title: TitleId): CloudResult<Unit> {
        val previous = store.saves[title]
        return call {
            if (store.saves[title] !== previous) return@call Failure.Conflict
            store.saves[title] = Store.Revision(null)
            Success(Unit)
        }
    }
}
