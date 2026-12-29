package studio.services.core.fake

import java.util.UUID
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.kernel.TitleId
import studio.services.core.cloud.Absence
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudOffer
import studio.services.core.cloud.CloudOffers
import studio.services.core.cloud.CloudResult
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.ConsentPrompts
import studio.services.core.cloud.UploadDispatch
import studio.services.core.identity.IdentityState
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.PlayerRef

/** Drive all simulated phones and stores on one serialized dispatcher. */
public class FakeCloud private constructor(
    private val store: Store,
    private val identity: FakeIdentity,
    private val profile: Profile,
) : CloudOffers, ConsentPrompts {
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
        internal class Revision(val save: Pair<CloudMeta, ByteArray>?, val deletionId: UUID? = null) {
            // Retaining an old offer must not keep the old save bytes alive.
            val token = Any()
        }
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

    override fun firstAnswer(title: TitleId): ((Boolean) -> Boolean)? =
        if (title in profile.choices) null else editConsent(title)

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

    private fun observe(title: TitleId): Observation =
        Observation(title, if (refusal() == null) store.saves[title] else null)

    private enum class Operation { Read, Upload, Delete, GuardedDelete }

    private inner class Observation(
        override val title: TitleId,
        observed: Store.Revision?,
    ) : CloudOffer {
        override val meta = observed?.save?.first
        override val absence = when {
            observed == null -> Absence.NeverWritten
            meta == null -> Absence.Deleted
            else -> Absence.Unknown
        }
        override val deletionId = if (meta == null) observed?.deletionId else UUID.randomUUID()
        private val revision = observed?.token
        private val session = identity.session
        private val choice = profile.choices[title]

        override fun isCurrent(): Boolean = invalid(Operation.Read) == null

        private fun invalid(operation: Operation): Failure? {
            refusal(session)?.let { return it }
            val changed = choice !== profile.choices[title]
            if (operation == Operation.Upload && (choice?.allowed != true || changed)) {
                return Failure.ConsentRequired
            }
            if (operation != Operation.Delete && changed) return Failure.Conflict
            if (store.saves[title]?.token !== revision) return Failure.Conflict
            return null
        }

        suspend fun <T> dispatch(
            operation: Operation = Operation.Read,
            gate: UploadDispatch? = null,
            action: () -> CloudResult<T>,
        ): CloudResult<T> {
            currentCoroutineContext().ensureActive()
            invalid(operation)?.let { return it }
            if (operation == Operation.Upload) uploadAttempts++
            val failure = script.removeFirstOrNull()?.invoke()
            currentCoroutineContext().ensureActive()
            invalid(operation)?.let { return it }
            if (gate == null) return failure ?: action()
            var pending = true
            try {
                return gate.submit {
                    if (!pending) return@submit Failure.Conflict
                    pending = false
                    invalid(operation) ?: failure ?: action()
                } ?: Failure.ConsentRequired
            } finally {
                pending = false
            }
        }

        suspend fun <T> read(admit: () -> Boolean, action: () -> CloudResult<T>): CloudResult<T> {
            val context = currentCoroutineContext()
            return dispatch {
                if (!admit()) return@dispatch Failure.ConsentRequired
                context.ensureActive()
                invalid(Operation.Read) ?: action()
            }
        }

        override suspend fun download(): CloudResult<ByteArray> = download { true }

        override suspend fun download(admit: () -> Boolean): CloudResult<ByteArray> = read(admit) {
            val bytes = store.saves[title]?.save?.second ?: return@read Failure.Missing
            downloadedBytes += bytes.size
            Success(bytes.copyOf())
        }

        override suspend fun upload(bytes: ByteArray, meta: CloudMeta): CloudResult<Unit> =
            transfer(bytes, meta, null)

        override suspend fun upload(bytes: ByteArray, meta: CloudMeta, dispatch: UploadDispatch): CloudResult<Unit> =
            transfer(bytes, meta, dispatch)

        private suspend fun transfer(bytes: ByteArray, meta: CloudMeta, gate: UploadDispatch?): CloudResult<Unit> {
            invalid(Operation.Upload)?.let { return it }
            val snapshot = bytes.copyOf()
            return dispatch(Operation.Upload, gate) {
                store.saves[title] = Store.Revision(meta to snapshot)
                Success(Unit)
            }
        }

        override suspend fun delete(): CloudResult<Unit> = remove(Operation.Delete) { true }

        override suspend fun delete(admit: () -> Boolean): CloudResult<Unit> =
            remove(Operation.GuardedDelete) { meta != null && admit() }

        private suspend fun remove(operation: Operation, admit: () -> Boolean): CloudResult<Unit> = dispatch(operation) {
            if (!admit()) return@dispatch Failure.Conflict
            invalid(operation)?.let { return@dispatch it }
            val id = if (meta == null) UUID.randomUUID() else checkNotNull(deletionId)
            store.saves[title] = Store.Revision(null, id)
            Success(Unit)
        }
    }

    override suspend fun offer(title: TitleId): CloudResult<CloudOffer> = offer(title) { true }

    override suspend fun offer(title: TitleId, admit: () -> Boolean): CloudResult<CloudOffer> =
        observe(title).run { read(admit) { Success(this) } }

    override suspend fun peek(title: TitleId): CloudResult<CloudMeta?> =
        observe(title).run { dispatch { Success(meta) } }

    override suspend fun download(title: TitleId): CloudResult<ByteArray> = observe(title).download()

    override suspend fun upload(title: TitleId, bytes: ByteArray, meta: CloudMeta): CloudResult<Unit> =
        observe(title).upload(bytes, meta)

    override suspend fun delete(title: TitleId): CloudResult<Unit> = observe(title).delete()
}
