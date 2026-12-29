package studio.app

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.app.delivery.*
import studio.platform.net.CallbackConnectivity
import studio.platform.net.Link
import studio.platform.packs.*
import studio.platform.storage.Room
import studio.services.core.NetworkTransfer
import studio.services.core.access.*
import studio.services.core.delivery.*
import studio.services.core.delivery.PrefetchPolicy.Trigger

@RunWith(Parameterized::class)
class NetworkDeliveryTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.HALF_DOWNLOAD && it.interruption == Interruption.NETWORK_DROP
        }.map { checkNotNull(it.point.episode) }.also { check(it.size in 3..4 && it.distinct() == it) }
    }

    @get:Rule val temp = TemporaryFolder()

    private val first = UnitId("sample", "first", "1", episode)
    private val second = first.copy(file = "second")
    private val edition = Edition(first.title, 1, Origin.Delivered)
    private val path = "packs/e$episode.pack"

    private class Port(root: Path, val wire: NetworkTransfer) : DeliveryWriter, PackDelivery by wire {
        override val client = Any()
        override var request: Request? = null
        override var active: Attempt? = null
        override val reserved get() = active
        override var stopping = false
        override val receipts = DispatchReceipts(root).apply { provision() }
        override val discards = emptyList<Discard>()
        override fun recordDiscard(event: Discard) = error("no installed discard")
        override fun promote(attempt: Attempt) = error("no prefetch")
        val starts = mutableListOf<Pair<UnitId, Boolean>>()
        val generations = mutableMapOf<UnitId, Long>()
        val accepted = mutableMapOf<UnitId, Long>()
        override fun generation(id: UnitId) = generations[id]
        override fun recordVerification(id: UnitId, generation: Long, valid: Boolean): Boolean {
            check(valid && generations[id] == generation)
            return accepted.getOrPut(id) { generation } == generation
        }

        override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
            check(active == null && !stopping)
            wire.fetch(unit, allowMetered)
            active = Attempt(client, unit, true, false, allowMetered)
            starts.add(unit to allowMetered)
        }

        val cancellations = mutableListOf<Attempt>()
        override fun cancel(unit: UnitId) {
            val original = checkNotNull(active)
            check(stopping && original.id == unit)
            cancellations.add(original)
            wire.cancel(unit)
        }

        override fun requestStop(attempt: Attempt): Boolean {
            check(active === attempt)
            if (stopping) return false
            stopping = true
            return true
        }
    }

    private suspend fun play(cut: Boolean): List<List<Byte>> {
        val root = temp.newFolder().toPath()
        val port = Port(root, NetworkTransfer(mapOf(first to 2L, second to 2L)))
        val link = CallbackConnectivity()
        val wifi = link.available()
        link.capabilities(wifi, true, false)
        val room = object : Room<UnitId> {
            override fun freeBytes() = 51_000_000L
            override fun unitBytes(unit: UnitId) = 0L
            override fun saveBytes() = 0L
        }
        val inspections = mutableListOf<Int>()
        val app = DeliveryCoordinator(port, link, room, AccessPolicy { 0L }, 1..2) { chapter, input ->
            val api = input.read()
            check(chapter == episode && input.read() == episode)
            inspections.add(api)
            api
        }
        val data = mapOf(first to byteArrayOf(1, episode.toByte()), second to byteArrayOf(2, episode.toByte()))
        val hashes = data.mapValues { MessageDigest.getInstance("SHA-256").digest(it.value).toHexString() }
        val files = hashes.map { (id, hash) ->
            val storage = DeliveredPacks(root.resolve(id.file), root.resolve("kept"), edition, "s", id.file,
                mapOf(path to FileStamp(2, hash)))
            File(id, 2, storage)
        }
        var epoch = 0L
        fun select(id: UnitId, once: UnitId? = null) = Request(
            port.client, ++epoch, Trigger.CurrentRequested, episode, id, TitleSnapshot(Handover.Next, Pace.Own, null),
            setOf(id.title to episode - 1), files, once = once
        ).also { port.request = it }

        fun arrive(id: UnitId, generation: Long) {
            check(port.active?.id == id && !port.stopping)
            val dir = root.resolve(id.file).resolve(generation.toString())
            Files.createDirectories(dir.resolve("packs"))
            Files.write(dir.resolve(path), data.getValue(id))
            Files.writeString(dir.resolve("manifest.tsv"), "$path\t2\t${hashes.getValue(id)}\n")
            check(port.wire.installed())
            port.active = null
            port.generations[id] = generation
        }

        check(app.reconcile(select(first)) == Downloading(0f))
        check(port.wire.progress(2)())
        arrive(first, 1)
        var request = select(second)
        check(app.reconcile(request) == Downloading(.5f))
        check(port.wire.progress(1)())
        check(app.reconcile(request) == Downloading(.75f))
        check(files.first().storage.installed(1) == edition && port.accepted == mapOf(first to 1L))
        check(!port.wire.installed())
        if (cut) {
            val original = checkNotNull(port.active)
            val late = port.wire.progress(2)
            link.lost(wifi)
            check(app.reconcile(request) == Downloading(.75f))
            check(port.stopping && !late())
            val cell = link.available()
            link.capabilities(cell, true, true)
            link.capabilities(wifi, true, false)
            check(link.link.value == Link.Metered)
            val spent = select(second, second)
            check(app.reconcile(spent) == null)
            check(port.active === original && port.cancellations.single() === original)
            port.wire.drain()
            port.active = null
            port.stopping = false
            check(app.reconcile(spent) == NeedsDownload(2))
            check(app.reconcile(select(second)) == NeedsDownload(2))
            check(files.first().storage.installed(1) == edition && port.accepted == mapOf(first to 1L))
            request = select(second, second)
            check(app.reconcile(request) == Downloading(.5f))
            check(!late() && port.state(second).value == DeliveryState.Pending)
            check(port.wire.progress(1)())
            check(app.reconcile(request) == Downloading(.75f))
        }
        check(port.wire.progress(2)())
        check(app.reconcile(request) == Downloading(1f))
        arrive(second, 2)
        port.generations[second] = 1
        check(app.reconcile(request) == Downloading(1f))
        check(port.accepted == mapOf(first to 1L) && files.last().storage.installed(2) == null)
        port.generations[second] = 2
        repeat(2) { check(app.reconcile(request) == EpisodeAccess.Ready) }
        check(port.accepted == mapOf(first to 1L, second to 2L))
        check(inspections == listOf(1, 2))
        check(port.cancellations.size == if (cut) 1 else 0)
        val starts = listOf(first to false, second to false)
        check(port.starts == if (cut) starts + (second to true) else starts)
        return files.map { file ->
            check(file.storage.installed(port.accepted.getValue(file.id)) == edition)
            checkNotNull(file.storage.history(episode)).also { check(it.contentEquals(data.getValue(file.id))) }.toList()
        }
    }

    @Test fun verifiedSiblingSurvivesNetworkLoss() = runBlocking {
        check(play(false) == play(true))
    }
}
