package studio.services.core.fake

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.CloudSaves

/** Phones sharing a profile share one store. Run all phones on the same serialized test dispatcher. */
public class FakeCloud(private val store: Store = Store()) : CloudSaves {
    public class Store {
        // A delete leaves a distinct revision so a suspended first upload cannot undo it.
        internal class Revision(val save: Pair<CloudMeta, ByteArray>?)
        internal val saves = mutableMapOf<TitleId, Revision>()
    }

    private val script = ArrayDeque<suspend () -> Failure?>()
    public var downloadedBytes: Long = 0
        private set

    /** Each step may suspend, then return a failure or null to proceed. */
    public fun enqueue(step: suspend () -> Failure?) {
        script.addLast(step)
    }

    private suspend fun <T> call(action: () -> CloudResult<T>): CloudResult<T> {
        currentCoroutineContext().ensureActive()
        val failure = script.removeFirstOrNull()?.invoke()
        currentCoroutineContext().ensureActive()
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
        val snapshot = bytes.copyOf()
        val previous = store.saves[title]
        return call {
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
