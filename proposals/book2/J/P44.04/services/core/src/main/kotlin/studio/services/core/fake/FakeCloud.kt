package studio.services.core.fake

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.CloudSaves
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.PlayerRef

/** One client per phone and profile. Drive all simulations on one serialized dispatcher. */
public class FakeCloud(
    private val store: Store,
    private val identity: FakeIdentity,
) : CloudSaves {
    public class Store(internal val player: PlayerRef) {
        // A delete leaves a distinct revision so a suspended first upload cannot undo it.
        internal class Revision(val save: Pair<CloudMeta, ByteArray>?)
        internal val saves = mutableMapOf<TitleId, Revision>()
    }

    private class Choice(val allowed: Boolean)

    private val choices = mutableMapOf<TitleId, Choice>()
    private val script = ArrayDeque<suspend () -> Failure?>()
    private val active: Boolean
        get() = (identity.state.value as? SignedIn)?.player === store.player

    public var downloadedBytes: Long = 0
        private set
    public var uploadAttempts: Int = 0
        private set

    /** Null means unanswered or no access. A refusal survives sign-out on this simulated phone. */
    public fun consent(title: TitleId): Boolean? = if (active) choices[title]?.allowed else null

    /** A settings edit applies once to the same profile session, title and previous answer. */
    public fun editConsent(title: TitleId): ((Boolean) -> Boolean)? {
        if (!active) return null
        val session = identity.session
        val previous = choices[title]
        return { allowed ->
            val current = active && session === identity.session && choices[title] === previous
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
        if (!active) return Failure.NotSignedIn
        val session = identity.session
        val choice = upload?.let(choices::get)
        if (upload != null) {
            if (choice?.allowed != true) return Failure.ConsentRequired
            uploadAttempts++
        }
        val failure = script.removeFirstOrNull()?.invoke()
        currentCoroutineContext().ensureActive()
        if (!active || identity.session !== session) return Failure.NotSignedIn
        if (upload != null && choices[upload] !== choice) return Failure.ConsentRequired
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
        if (!active) return Failure.NotSignedIn
        if (consent(title) != true) return Failure.ConsentRequired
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
