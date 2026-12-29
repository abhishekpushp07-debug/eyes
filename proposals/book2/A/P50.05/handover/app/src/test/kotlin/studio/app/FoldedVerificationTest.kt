package studio.app

import java.nio.file.Files
import java.nio.file.Path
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
import studio.services.play.delivery.ForegroundAttempts.Pending

@RunWith(Parameterized::class)
class FoldedVerificationTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.HALF_DOWNLOAD && it.interruption == Interruption.FOLD
        }.map { checkNotNull(it.point.episode) }.also { check(it.size in 3..4 && it.distinct() == it) }
    }

    @get:Rule val temp = TemporaryFolder()

    private inner class Session(val root: Path) {
        val earlier = UnitId("sample", "unit", "1", episode)
        val current = earlier.copy(version = "2")
        val path = "packs/e$episode.pack"
        val data = listOf(earlier, current).associateWith { byteArrayOf(it.version.toByte(), episode.toByte()) }
        val hashes = data.mapValues { MessageDigest.getInstance("SHA-256").digest(it.value).toHexString() }
        val files = data.keys.associateWith { id ->
            val edition = Edition(id.title, id.version.toInt(), Origin.Delivered)
            File(id, 2, DeliveredPacks(root.resolve(id.version), root.resolve("kept"), edition, "s", id.file,
                mapOf(path to FileStamp(2, hashes.getValue(id)))))
        }
        val states = data.keys.associateWith { MutableStateFlow<DeliveryState>(DeliveryState.NotInstalled(2)) }
        val generations = mutableMapOf<UnitId, Long>()
        val starts = mutableListOf<Dispatch>()
        val inspections = mutableListOf<Int>()
        var epoch = 0L
        var owner: Any? = null
        var live: Attempt? = null
        val transport = ForegroundAttempts { live == null }
        val room = object : Room<UnitId> {
            override fun freeBytes() = 51_000_000L
            override fun unitBytes(unit: UnitId) = 0L
            override fun saveBytes() = 0L
        }

        init { DispatchReceipts(root).provision() }

        inner class Writer : DeliveryWriter {
            override val client = Any().also { owner = it }
            override val receipts = DispatchReceipts(root)
            private var selected: Request? = null
            override val request get() = selected.takeIf { owner === client }
            override val active get() = live
            override val reserved get() = transport.active?.transfer as Attempt?
            override val stopping get() = transport.stopping
            override fun state(unit: UnitId) = states.getValue(unit)
            override fun requestStop(attempt: Attempt) = error("unexpected stop")
            override fun promote(attempt: Attempt) = error("unexpected promotion")
            override fun cancel(unit: UnitId) = error("unexpected cancellation")
            override suspend fun remove(unit: UnitId) = error("unexpected removal")
            override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
                check(installationsCurrent && allowMetered && request?.once == unit)
                val transfer = Attempt(client, unit, true, false, true)
                checkNotNull(transport.admit(client, unit, 0, true, transfer) {
                    starts.add(it)
                    live = transfer
                    state(unit).value = DeliveryState.Pending
                    ForegroundAttempts.Start.Accepted
                })
            }

            private var bound: List<Pending>? = null
            private var installed = InstallationReceipts<Dispatch>()
            override val installationsCurrent get() = owner === client && bound?.let(transport::matchesPending) == true
            fun bind(snapshot: List<Pending> = transport.pending()): Boolean {
                if (owner !== client) return false
                val rows = snapshot.toList()
                val fresh = InstallationReceipts<Dispatch>()
                val ok = transport.bindPending(rows) {
                    val d = it.attempt
                    fresh.bind(d.id, d.client, d.transfer, d, it.generation, it.discardedAt)
                }
                if (!ok || owner !== client) return false
                installed = fresh
                bound = rows
                return true
            }

            override val discards get() = installed.discards
            override fun recordDiscard(event: Discard) = false
            override fun generation(id: UnitId) =
                if (installationsCurrent) installed.generation(id, generations[id]) else null

            var detachAtVerdict = false
            override fun recordVerification(id: UnitId, generation: Long, valid: Boolean): Boolean {
                // Lose the host after the marker write, before handing the verdict to the transport.
                if (detachAtVerdict && owner === client) owner = null
                if (!installationsCurrent || state(id).value != DeliveryState.Installed) return false
                val ok = installed.verify(id, generation, generations[id]) {
                    transport.verify(it, generation, valid, 0)
                }
                if (ok) bound = bound?.filterNot { it.attempt.id == id }
                return ok
            }

            val app = DeliveryCoordinator(
                this, FakeConnectivity(Link.Metered), room, AccessPolicy { 0L }, 1..2,
            ) { n, input ->
                val bytes = input.readBytes()
                check(n == episode && data.values.any { it.contentEquals(bytes) })
                bytes.first().toInt().also { inspections.add(it) }
            }

            fun press(id: UnitId, consent: Boolean = true): Request {
                check(owner === client)
                return Request(client, ++epoch, Trigger.CurrentRequested, episode, id,
                    TitleSnapshot(Handover.Next, Pace.Own, null), setOf(id.title to episode - 1),
                    listOf(files.getValue(id)), once = id.takeIf { consent }).also { selected = it }
            }
        }

        private fun arrive(id: UnitId) {
            val dispatch = checkNotNull(transport.active)
            check(dispatch.id == id && dispatch.transfer === live)
            val tree = root.resolve(id.version).resolve("1")
            Files.createDirectories(tree.resolve("packs"))
            Files.write(tree.resolve(path), data.getValue(id))
            Files.writeString(tree.resolve("manifest.tsv"), "$path\t2\t${hashes.getValue(id)}\n")
            live = null
            check(transport.settle(dispatch, null, 0, 1))
            generations[id] = 1
            states.getValue(id).value = DeliveryState.Installed
        }

        private suspend fun replace(initial: Writer, press: Request): Writer {
            val rows = transport.pending()
            check(rows.map { it.attempt } == starts && rows.size == 2)
            val middle = Writer()
            check(initial.app.reconcile(press) == null && middle.app.reconcile(press) == null)
            check(!middle.bind(rows.takeLast(1)) && !middle.bind(rows.reversed()))
            val refused = middle.press(current)
            check(middle.app.reconcile(refused) == null && inspections.isEmpty())
            check(!middle.receipts.consume(refused.epoch) && middle.bind(rows))
            middle.detachAtVerdict = true
            val interrupted = middle.press(current, false)
            check(middle.app.reconcile(interrupted) == null && owner == null)
            val local = files.getValue(current).storage
            check(local.installed(1)?.version == 2)
            check(checkNotNull(local.history(episode)).contentEquals(data[current]))
            check(transport.matchesPending(rows) && !transport.beginForeground(1))
            val next = Writer()
            check(next.bind() && !middle.bind() && middle.generation(current) == null)
            check(!middle.recordVerification(current, 1, false))
            check(!middle.recordVerification(earlier, 1, true))
            check(middle.app.reconcile(interrupted) == null && next.app.reconcile(interrupted) == null)
            check(transport.matchesPending(rows) && next.installationsCurrent)
            return next
        }

        suspend fun play(fold: Boolean): List<List<Byte>> {
            val first = Writer()
            check(first.bind() && first.app.reconcile(first.press(earlier)) == Downloading(0f))
            arrive(earlier)
            check(first.bind())
            val press = first.press(current)
            check(first.app.reconcile(press) == Downloading(0f))
            first.state(current).value = DeliveryState.Downloading(1, 2)
            check(first.app.reconcile(press) == Downloading(.5f))
            if (fold) owner = null
            arrive(current)
            val last = if (fold) replace(first, press) else first.also { check(it.bind()) }
            val resume = last.press(current, false)
            repeat(2) { check(last.app.reconcile(resume) == EpisodeAccess.Ready) }
            check(transport.pending().single().attempt === starts.first() && !transport.beginForeground(1))
            check(files.getValue(earlier).storage.history(episode) == null)
            check(last.app.reconcile(last.press(earlier, false)) == EpisodeAccess.Ready)
            check(transport.pending().isEmpty() && transport.beginForeground(1))
            check(starts.map { it.id } == listOf(earlier, current))
            check(starts.all { it.client === first.client && it.number == 1 })
            check(inspections == listOf(2, 1))
            return files.map { (id, file) ->
                check(file.storage.installed(1)?.version == id.version.toInt())
                checkNotNull(file.storage.history(episode)).also { check(it.contentEquals(data[id])) }.toList()
            }
        }
    }

    @Test fun locallyVerifiedBytesCannotSettleAfterWriterLoss() = runBlocking {
        val control = Session(temp.newFolder().toPath()).play(false)
        check(Session(temp.newFolder().toPath()).play(true) == control)
    }
}
