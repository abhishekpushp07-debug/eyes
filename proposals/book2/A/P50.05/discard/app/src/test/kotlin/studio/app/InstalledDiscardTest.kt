package studio.app

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.app.delivery.*
import studio.platform.net.FakeConnectivity
import studio.platform.net.Link
import studio.platform.packs.*
import studio.platform.storage.Room
import studio.services.core.access.*
import studio.services.core.delivery.*
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.play.delivery.ForegroundAttempts
import studio.services.play.delivery.ForegroundAttempts.Dispatch

@RunWith(Parameterized::class)
class InstalledDiscardTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.HALF_DOWNLOAD && it.interruption == Interruption.KILL
        }.map { checkNotNull(it.point.episode) }.also { check(it.size in 3..4 && it.distinct() == it) }
    }

    @get:Rule val temp = TemporaryFolder()

    private suspend fun play(replace: Boolean): List<List<Byte>> {
        val root = temp.newFolder().toPath()
        DispatchReceipts(root).provision()
        val first = UnitId("sample", "first", "1", episode)
        val second = first.copy(file = "second")
        val edition = Edition(first.title, 1, Origin.Delivered)
        val path = "packs/e$episode.pack"
        val data = mapOf(first to byteArrayOf(1), second to byteArrayOf(2, episode.toByte(), 0))
        val hashes = data.mapValues { MessageDigest.getInstance("SHA-256").digest(it.value).toHexString() }
        val files = data.map { (id, bytes) ->
            val length = bytes.size.toLong()
            File(id, length, DeliveredPacks(root.resolve(id.file), root.resolve("kept"), edition, "s", id.file,
                mapOf(path to FileStamp(length, hashes.getValue(id)))))
        }
        val states = files.associate { it.id to MutableStateFlow<DeliveryState>(DeliveryState.NotInstalled(it.bytes)) }
        val generations = mutableMapOf<UnitId, Long>()
        val link = FakeConnectivity(Link.Metered)
        val room = object : Room<UnitId> {
            override fun freeBytes() = 51_000_000L
            override fun unitBytes(unit: UnitId) = 0L
            override fun saveBytes() = 0L
        }
        val inspected = mutableListOf<Int>()
        val starts = mutableListOf<Pair<UnitId, Int>>()
        var now = 0L
        var epoch = 0L
        var scans = 0
        var live: Attempt? = null
        val transport = ForegroundAttempts { live == null }
        fun tree(id: UnitId, generation: Long) = root.resolve(id.file).resolve(generation.toString())

        class Writer : DeliveryWriter {
            override val client = Any()
            override val receipts = DispatchReceipts(root)
            override var request: Request? = null
            override val active get() = live
            override val reserved get() = transport.active?.transfer as Attempt?
            override val stopping get() = transport.stopping
            override fun state(unit: UnitId) = states.getValue(unit)
            override fun requestStop(attempt: Attempt) = error("unexpected stop")
            override fun promote(attempt: Attempt) = error("unexpected promotion")
            override fun cancel(unit: UnitId) = error("unexpected cancellation")
            override suspend fun remove(unit: UnitId) = error("never remove by name")
            override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
                check(allowMetered && request?.once == unit)
                val attempt = Attempt(client, unit, true, request?.trigger == Trigger.Retry, true)
                transport.admit(client, unit, now, true, attempt) {
                    live = attempt
                    starts.add(unit to it.number)
                    state(unit).value = DeliveryState.Pending
                    ForegroundAttempts.Start.Accepted
                }
            }

            private var bound = emptyList<ForegroundAttempts.Pending>()
            private var installed = InstallationReceipts<Dispatch>()
            fun bind(snapshot: List<ForegroundAttempts.Pending> = transport.pending()): Boolean {
                if (!transport.matchesPending(snapshot)) return false
                val fresh = InstallationReceipts<Dispatch>()
                for (item in snapshot) {
                    val d = item.attempt
                    if (!fresh.bind(d.id, d.client, d.transfer, d, item.generation, item.discardedAt)) return false
                }
                installed = fresh
                bound = snapshot.toList()
                return true
            }
            override val discards get() = installed.discards
            override fun generation(id: UnitId) =
                if (transport.matchesPending(bound)) installed.generation(id, generations[id]) else null
            override fun recordVerification(id: UnitId, generation: Long, valid: Boolean): Boolean {
                if (!transport.matchesPending(bound) || state(id).value != DeliveryState.Installed) return false
                check(valid)
                val ok = installed.verify(id, generation, generations[id]) {
                    transport.verify(it, generation, valid, now)
                }
                if (ok) bound = bound.filterNot { it.attempt.id == id }
                return ok
            }
            override fun recordDiscard(event: Discard): Boolean {
                if (!transport.matchesPending(bound)) return false
                val id = event.attempt.id
                val ok = installed.discard(event, generations[id], now) { d ->
                    transport.discard(d, event.generation, event.at) { original, generation ->
                        check(original === d && original.transfer === event.attempt)
                        if (++scans == 1) throw IOException("scan interrupted")
                        Files.notExists(tree(id, generation), NOFOLLOW_LINKS)
                    }
                }
                if (!ok) return false
                bound = bound.filterNot { it.attempt.id == id }
                generations.remove(id)
                state(id).value = DeliveryState.Failed(DeliveryFailure.Integrity)
                return true
            }

            val app = DeliveryCoordinator(this, link, room, AccessPolicy { 0L }, 1..2) { chapter, input ->
                check(chapter == episode)
                val bytes = input.readBytes()
                check(data.values.any { it.contentEquals(bytes) })
                bytes.first().toInt().also { inspected.add(it) }
            }
            fun press(id: UnitId, trigger: Trigger = Trigger.CurrentRequested, approve: Boolean = true) =
                Request(client, ++epoch, trigger, episode, id, TitleSnapshot(Handover.Next, Pace.Own, null),
                    setOf(id.title to episode - 1), files, once = id.takeIf { approve }).also { request = it }
        }

        fun arrive(id: UnitId, generation: Long): Dispatch {
            val issued = checkNotNull(transport.active)
            check(issued.id == id && issued.transfer === live)
            val dir = tree(id, generation)
            val bytes = data.getValue(id)
            Files.createDirectories(dir.resolve("packs"))
            Files.write(dir.resolve(path), bytes)
            Files.writeString(dir.resolve("manifest.tsv"), "$path\t${bytes.size}\t${hashes.getValue(id)}\n")
            live = null
            check(transport.settle(issued, null, now, generation))
            generations[id] = generation
            states.getValue(id).value = DeliveryState.Installed
            return issued
        }

        val initial = Writer()
        check(initial.bind() && initial.app.reconcile(initial.press(first)) == Downloading(0f))
        arrive(first, 1)
        check(initial.bind())
        val before = initial.press(second)
        check(initial.app.reconcile(before) == Downloading(.25f))
        initial.state(second).value = DeliveryState.Downloading(1, 3)
        check(initial.app.reconcile(before) == Downloading(.5f))
        check(files.first().storage.installed(1) == edition && inspected == listOf(1))
        if (replace) initial.request = null

        val original = arrive(second, 2)
        val stale = transport.pending()
        now = 50
        check(transport.pinDiscard(original, 2, now))
        val middle = if (replace) Writer() else initial
        check(!middle.bind(stale) && middle.bind())
        val terminal = middle.discards.single()
        check(terminal.attempt === original.transfer && terminal.at == now && terminal.generation == 2L)
        if (replace) check(initial.app.reconcile(before) == null && middle.app.reconcile(before) == null)
        val spent = middle.press(second, Trigger.Retry)
        check(middle.app.reconcile(spent) == Downloading(1f))
        check(scans == 1 && !transport.beginForeground(1))
        check(!middle.recordVerification(second, 2, true) && files.last().storage.history(episode) == null)
        if (replace) middle.request = null

        val current = if (replace) Writer() else middle
        if (replace) {
            check(current.bind())
            val restored = current.discards.single()
            check(restored !== terminal && restored.attempt === terminal.attempt && restored.at == terminal.at)
            check(restored.attempt.client === initial.client && current.client !== initial.client)
            check(!current.recordDiscard(terminal) && current.app.reconcile(spent) == null)
        }
        val held = current.press(second, Trigger.Retry)
        check(current.app.reconcile(held) == Downloading(1f) && scans == 2)
        check(inspected == listOf(1) && files.last().storage.installed(2) == null)
        check(tree(second, 2).toFile().deleteRecursively())
        now = 1_049
        check(current.app.reconcile(held) == NeedsDownload(3) && scans == 3)
        check(transport.pending().isEmpty() && files.first().storage.installed(1) == edition)
        val early = current.press(second, Trigger.Retry)
        check(current.app.reconcile(early) == NeedsDownload(3))
        now++
        check(current.app.reconcile(early) == NeedsDownload(3))
        check(current.app.reconcile(current.press(second, Trigger.Retry, false)) == NeedsDownload(3))
        check(starts == listOf(first to 1, second to 1))
        val retry = current.press(second, Trigger.Retry)
        check(current.app.reconcile(retry) == Downloading(.25f))
        check(starts == listOf(first to 1, second to 1, second to 2))
        val replacement = arrive(second, 3)
        check(replacement !== original && !transport.pinDiscard(original, 2, now))
        check(current.bind() && !current.recordDiscard(terminal))
        repeat(2) { check(current.app.reconcile(retry) == EpisodeAccess.Ready) }
        check(inspected == listOf(1, 2) && scans == 3 && transport.beginForeground(1))
        return files.map {
            check(it.storage.installed(generations.getValue(it.id)) == edition)
            checkNotNull(it.storage.history(episode)).also { bytes -> check(bytes.contentEquals(data[it.id])) }.toList()
        }
    }

    @Test fun installedDiscardSurvivesTwoShellReplacements() = runBlocking {
        check(play(false) == play(true))
    }
}
