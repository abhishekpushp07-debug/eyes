package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Test
import studio.kernel.TitleId
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult.Failure
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.fake.FakeCloud

class FakeCloudTest {
    private val store = FakeCloud.Store()
    private val a = FakeCloud(store)
    private val b = FakeCloud(store)
    private val title = TitleId("sample")
    private val meta = CloudMeta(2, 0.25f, 120, 3500, "a", 3)
    private val bytes = byteArrayOf(1, 2, 3)

    @Test
    fun twoPhonesReadDetachedCopiesAndPeekOnlyReadsMetadata() = runBlocking {
        check(a.upload(title, bytes, meta) == Success(Unit))
        bytes[0] = 0
        check(b.peek(title) == Success(meta))
        check(b.downloadedBytes == 0L)
        val copy = (b.download(title) as Success).value
        check(copy.contentEquals(byteArrayOf(1, 2, 3)) && b.downloadedBytes == 3L)
        copy[0] = 0
        check((a.download(title) as Success).value[0] == 1.toByte())
        check(FakeCloud().peek(title) == Success(null))
        check(a.peek(TitleId("other")) == Success(null))
        check(b.delete(title) == Success(Unit))
        check(a.peek(title) == Success(null))
        check(a.download(title) == Failure.Missing)
    }

    @Test
    fun eachScriptedFailureLeavesDataUntouched() = runBlocking {
        check(a.upload(title, bytes, meta) == Success(Unit))
        for (failure in Failure.entries) {
            repeat(4) { b.enqueue { failure } }
            check(b.peek(title) == failure)
            check(b.download(title) == failure)
            check(b.upload(title, byteArrayOf(), meta.copy(bytes = 0)) == failure)
            check(b.delete(title) == failure)
            check((a.download(title) as Success).value.contentEquals(bytes))
        }
        check(b.downloadedBytes == 0L)
    }

    @Test
    fun delayedWriteAndDeleteCannotReplaceAnInterveningSave() = runBlocking {
        for (delete in listOf(false, true)) {
            val resume = CompletableDeferred<Unit>()
            a.enqueue {
                resume.await()
                null
            }
            val pending = async(start = CoroutineStart.UNDISPATCHED) {
                if (delete) a.delete(title) else a.upload(title, bytes, meta)
            }
            check(!pending.isCompleted)
            check(b.upload(title, bytes, meta) == Success(Unit))
            resume.complete(Unit)
            check(pending.await() == Failure.Conflict)
            check(b.peek(title) == Success(meta))
        }
    }

    @Test
    fun aDeleteBlocksAnOlderFirstUploadOnlyForThatTitle() = runBlocking {
        for (target in listOf(title, TitleId("other"))) {
            val resume = CompletableDeferred<Unit>()
            a.enqueue {
                resume.await()
                null
            }
            val pending = async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, bytes, meta) }
            check(!pending.isCompleted)
            check(b.upload(target, bytes, meta) == Success(Unit))
            check(b.delete(target) == Success(Unit))
            resume.complete(Unit)
            if (target == title) {
                check(pending.await() == Failure.Conflict)
                check(b.peek(title) == Success(null))
            } else {
                check(pending.await() == Success(Unit))
                check(b.peek(title) == Success(meta))
                check(b.peek(target) == Success(null))
            }
        }
    }

    @Test
    fun cancellationAndCallerMutationDuringDelay() = runBlocking {
        for (cancel in listOf(true, false)) {
            val resume = CompletableDeferred<Unit>()
            a.enqueue {
                resume.await()
                null
            }
            val source = bytes.copyOf()
            val pending = async(start = CoroutineStart.UNDISPATCHED) { a.upload(title, source, meta) }
            source.fill(0)
            check(b.peek(title) == Success(null))
            if (cancel) {
                pending.cancelAndJoin()
                check(b.peek(title) == Success(null))
            } else {
                resume.complete(Unit)
                check(pending.await() == Success(Unit))
                check((b.download(title) as Success).value.contentEquals(bytes))
            }
        }
    }
}
