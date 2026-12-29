package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import studio.engine.save.fixture
import studio.engine.save.fixtureInput
import studio.kernel.SaveFormat
import studio.kernel.TitleId
import studio.services.core.cloud.CloudVerify
import studio.services.core.cloud.CloudVerify.Reason
import studio.services.core.cloud.CloudVerify.Replay
import studio.services.core.cloud.CloudVerify.Report
import java.io.IOException
import java.nio.file.Files

class CloudVerifyTest {
    private val title = TitleId("sample")
    private val cap = 256 * 1024

    @Test
    fun twentyBadDownloadsPreserveLocalAndQuarantineTheOriginal() = runBlocking {
        val good = fixture()
        fun flipped(position: Int) = good.copyOf().apply { this[position] = (this[position].toInt() xor 1).toByte() }
        val corrupt = listOf(
            byteArrayOf(), good.copyOf(1), good.copyOf(4), good.copyOf(9), good.copyOf(good.size - 1),
            flipped(0), flipped(4), flipped(5), flipped(good.lastIndex), ByteArray(73) { (it * 137).toByte() },
            fixture(""), fixture("sample|"), fixture("bad slug|1"), ByteArray(cap - 1),
        )
        val cases = corrupt.map { it to Reason.Corrupt } + listOf(
            fixture("other|1") to Reason.WrongTitle,
            fixture(version = SaveFormat.CURRENT + 1) to Reason.UpdateRequired,
            fixture(version = 255) to Reason.UpdateRequired,
            ByteArray(cap) to Reason.TooLarge,
            ByteArray(cap + 1) to Reason.TooLarge,
            fixture("sample|2") to Reason.ReplayMismatch,
        )
        check(cases.size == 20)
        val dir = Files.createTempDirectory("download")
        val local = dir.resolve("local")
        val quarantine = dir.resolve("bad")
        val before = fixture("sample|17")
        Files.write(local, before)
        var replays = 0
        try {
            for ((bytes, reason) in cases) {
                val original = bytes.copyOf()
                val report = CloudVerify.inspect(title, bytes, { Files.write(quarantine, it) }) {
                    replays++
                    if (fixtureInput(it) == 1) Replay.Matches else Replay.Mismatch
                }
                check(report == Report.Refused(reason, true)) { "$reason vs $report" }
                check(Files.readAllBytes(local).contentEquals(before))
                check(Files.readAllBytes(quarantine).contentEquals(original))
                Files.delete(quarantine)
            }
            check(replays == 1)
        } finally {
            Files.deleteIfExists(quarantine)
            Files.deleteIfExists(local)
            Files.deleteIfExists(dir)
        }
        Unit
    }

    @Test
    fun replayRunsOffTheCallerAndMissingEvidenceNeverBecomesAMatch() = runBlocking {
        val caller = Thread.currentThread()
        var quarantines = 0
        for (result in listOf(Replay.Unavailable, Replay.Matches, null)) {
            val report = CloudVerify.inspect(title, fixture(), { quarantines++ }) {
                if (Thread.currentThread() === caller) throw AssertionError("caller thread")
                result ?: throw IOException()
            }
            check(report == if (result == Replay.Matches) Report.Matched else Report.Pending)
        }
        check(quarantines == 0)
    }

    @Test
    fun quarantineFailureStillRefuses() = runBlocking {
        val report = CloudVerify.inspect(title, byteArrayOf(), { throw IOException() }) { Replay.Matches }
        check(report == Report.Refused(Reason.Corrupt, false))
    }

    @Test
    fun cancellationStopsBothExternalStages() = runBlocking {
        withTimeout(5000) {
            for (valid in listOf(true, false)) {
                val entered = CompletableDeferred<Unit>()
                val task = launch {
                    CloudVerify.inspect(title, if (valid) fixture() else byteArrayOf(), {
                        check(!valid)
                        entered.complete(Unit)
                        awaitCancellation()
                    }) {
                        check(valid)
                        entered.complete(Unit)
                        awaitCancellation()
                    }
                    error("cancelled operation returned")
                }
                entered.await()
                task.cancelAndJoin()
                check(task.isCancelled)
            }
        }
    }
}
