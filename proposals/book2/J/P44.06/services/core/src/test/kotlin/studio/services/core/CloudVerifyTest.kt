package studio.services.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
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
import studio.services.core.cloud.CloudMeta
import studio.services.core.cloud.CloudResult.Success
import studio.services.core.cloud.CloudVerify
import studio.services.core.cloud.CloudVerify.Reason
import studio.services.core.cloud.CloudVerify.Replay
import studio.services.core.cloud.CloudVerify.Report
import studio.services.core.fake.FakeCloud
import studio.services.core.identity.IdentityState.SignedIn
import studio.services.core.identity.IdentityState.SignedOut
import studio.services.core.identity.PlayerRef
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

    private val signed = SignedIn(PlayerRef(), "Sample")
    private val phone = FakeCloud.Phone(signed)
    private val store = FakeCloud.Store(signed.player)
    private val reader = phone.connect(store)
    private val writer = FakeCloud.Phone(signed).connect(store)

    private suspend fun publish(bytes: ByteArray) {
        if (writer.consent(title) == null) check(checkNotNull(writer.firstAnswer(title))(true))
        val meta = CloudMeta(1, 0.5f, 10, 20, "first", bytes.size)
        check(writer.upload(title, bytes, meta) == Success(Unit))
    }

    @Test
    fun noDownloadFromAnAbsentWrongOrRetiredSelection() = runBlocking {
        suspend fun review(expected: TitleId, selected: Boolean): Report {
            val offer = (reader.offer(title) as Success).value
            return CloudVerify.inspectOffer(expected, offer, { selected }, { error("quarantine") }) { Replay.Matches }
        }
        check(review(title, true) == Report.Pending)
        publish(fixture())
        check(review(TitleId("other"), true) == Report.Pending)
        check(review(title, false) == Report.Pending)
        check(reader.downloadedBytes == 0L)
        check(review(title, true) == Report.Matched)
        check(reader.uploadAttempts == 0 && reader.consent(title) == null)
    }

    @Test
    fun changingLocalRevisionDuringDownloadSkipsReplay() = runBlocking {
        publish(fixture())
        val offer = (reader.offer(title) as Success).value
        val revision = Any()
        var selected = revision
        reader.enqueue {
            selected = Any()
            null
        }
        var inspected = false
        val report = CloudVerify.inspectOffer(title, offer, { selected === revision }, { inspected = true }) {
            inspected = true
            Replay.Matches
        }
        check(!inspected && report == Report.Pending && reader.downloadedBytes > 0)
    }

    @Test
    fun interruptedReplayCannotPublishAnOlderMatchOnReturn() = runBlocking {
        withTimeout(10_000) {
            repeat(5) { change ->
                publish(fixture())
                val offer = (reader.offer(title) as Success).value
                var selected = true
                val entered = CompletableDeferred<Unit>()
                val resume = CompletableDeferred<Unit>()
                val review = async {
                    CloudVerify.inspectOffer(title, offer, { selected }, { error("quarantine") }) {
                        entered.complete(Unit)
                        resume.await()
                        Replay.Matches
                    }
                }
                entered.await()
                when (change) {
                    0 -> selected = false
                    1 -> publish(fixture())
                    2 -> {
                        phone.identity.publish(SignedOut)
                        phone.identity.publish(signed)
                    }
                    3 -> {
                        check(checkNotNull(reader.editConsent(title))(true))
                        check(checkNotNull(reader.editConsent(title))(false))
                    }
                    else -> {
                        val fresh = checkNotNull(phone.restart())
                        fresh.identity.publish(signed)
                        check(fresh.connect(store).consent(title) == false)
                    }
                }
                resume.complete(Unit)
                check(review.await() == Report.Pending)
                check(reader.uploadAttempts == 0)
            }
        }
    }

    @Test
    fun quarantineCompletesForOriginalBytesWithoutReportingAgainstAReplacement() = runBlocking {
        withTimeout(10_000) {
            val bad = byteArrayOf(1, 2, 3)
            publish(bad)
            val offer = (reader.offer(title) as Success).value
            val quarantined = CompletableDeferred<ByteArray>()
            val resume = CompletableDeferred<Unit>()
            val review = async {
                CloudVerify.inspectOffer(title, offer, { true }, {
                    quarantined.complete(it)
                    resume.await()
                }) { Replay.Matches }
            }
            check(quarantined.await().contentEquals(bad))
            publish(fixture())
            resume.complete(Unit)
            check(review.await() == Report.Pending)
            check(reader.uploadAttempts == 0)
        }
    }
}
