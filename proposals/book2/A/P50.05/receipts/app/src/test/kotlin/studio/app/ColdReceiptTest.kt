package studio.app

import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Before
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

@RunWith(Parameterized::class)
class ColdReceiptTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.HALF_DOWNLOAD && it.interruption == Interruption.KILL
        }.map { checkNotNull(it.point.episode) }.also { check(it.size in 3..4 && it.distinct() == it) }
    }

    @get:Rule val temp = TemporaryFolder()
    private val root get() = temp.root.toPath()
    private val settled get() = root.resolve("settled")
    private val old = UnitId("sample", "unit", "1", episode)
    private val current = old.copy(version = "2")
    private val extra = current.copy(file = "extra")
    private val path = "packs/e$episode.pack"
    private fun store(id: UnitId) = root.resolve(id.version + id.file)
    private fun tree(id: UnitId, generation: Long) = store(id).resolve(generation.toString())
    private fun bytes(id: UnitId) = byteArrayOf(id.version.toByte(), episode.toByte())
    private fun hash(id: UnitId) = MessageDigest.getInstance("SHA-256").digest(bytes(id)).toHexString()
    private fun file(id: UnitId) = File(id, 2, DeliveredPacks(store(id), root.resolve("kept"),
        Edition(id.title, id.version.toInt(), Origin.Delivered), "s", id.file, mapOf(path to FileStamp(2, hash(id)))))
    private val room = object : Room<UnitId> {
        override fun freeBytes() = 51_000_000L
        override fun unitBytes(unit: UnitId) = 0L
        override fun saveBytes() = 0L
    }
    private lateinit var port: ReceiptHandover
    private val transport get() = port.transport
    private var epoch = 0L
    private var scan: () -> Unit = {}
    private val inspections = mutableListOf<Int>()
    private fun shell() = DeliveryCoordinator(port, FakeConnectivity(Link.Metered), room, AccessPolicy { 0L }, 1..2) {
            chapter, input ->
        val data = input.readBytes()
        check(chapter == episode && data.size == 2 && data[1] == episode.toByte())
        data.first().toInt().also { inspections.add(it) }
    }

    private fun select(id: UnitId, approve: Boolean = false, once: Boolean = false): Request {
        val files = if (id == extra) listOf(file(current), file(extra)) else listOf(file(id))
        return Request(port.client, ++epoch, Trigger.CurrentRequested, episode, id,
            TitleSnapshot(Handover.Next, Pace.Own, null), setOf(id.title to episode - 1),
            files, allowMetered = approve, once = id.takeIf { once }).also { port.request = it }
    }

    private suspend fun half(app: DeliveryCoordinator, id: UnitId) {
        val press = select(id, approve = true)
        check(app.reconcile(press) == Downloading(0f))
        port.state(id).value = DeliveryState.Downloading(1, 2)
        check(app.reconcile(press) == Downloading(.5f))
    }

    private fun write(id: UnitId, generation: Long) {
        val dir = tree(id, generation)
        Files.createDirectories(dir.resolve("packs"))
        Files.write(dir.resolve(path), bytes(id))
        Files.writeString(dir.resolve("manifest.tsv"), "$path\t2\t${hash(id)}\n")
    }

    private fun arrive(id: UnitId) {
        val issued = checkNotNull(transport.active)
        check(issued.id == id && issued.transfer === port.active)
        write(id, 1)
        port.active = null
        check(transport.settle(issued, null, port.now, 1))
        port.physical[id] = 1
        port.state(id).value = DeliveryState.Installed
    }

    @Before fun start() = runBlocking {
        Files.createDirectory(settled)
        port = ReceiptHandover(root, settled) { issued, generation ->
            check(issued === port.starts.first())
            scan()
            Files.notExists(tree(issued.id, generation), NOFOLLOW_LINKS)
        }
        port.receipts.provision()
        check(port.bind())
        half(shell(), old)
        arrive(old)
        port.reopen()
        check(port.bind())
    }

    @Test fun lostPublicationCannotBeRepairedByTheMarkerOrByAStaleGeneration() = runBlocking {
        val first = shell()
        half(first, current)
        val prior = checkNotNull(port.request)
        port.reopen()
        arrive(current)
        val rows = transport.pending()
        check(rows.map { it.attempt } == port.starts && rows.size == 2)
        check(!port.bind(rows.drop(1)) && !port.bind(rows.reversed()) && port.bind(rows))
        val second = shell()
        check(first.reconcile(prior) == null && second.reconcile(prior) == null)
        val writer = port.installationWriter
        port.beforeVerdict = { port.owner = SettledGenerations(settled) }
        check(second.reconcile(select(current)) == null)
        check(writer === transport.authority && !port.installationsCurrent && transport.matchesPending(rows))
        check(file(current).storage.installed(1)?.version == 2 && !port.owner.confirms(current, 1))
        port.reopen()
        check(port.bind())
        val third = shell()
        port.physical.remove(current)
        val spent = select(extra, once = true)
        check(third.reconcile(spent) == null && !port.receipts.consume(spent.epoch))
        check(transport.matchesPending(rows) && !transport.beginForeground(1))
        port.physical[current] = 1
        port.beforeVerdict = { Files.delete(settled) }
        check(third.reconcile(spent) == null)
        port.beforeVerdict = {}
        check(!port.installationsCurrent && transport.matchesPending(rows.take(1)))
        Files.createDirectory(settled)
        port.reopen()
        check(port.bind())
        val fourth = shell()
        val entry = select(extra, once = true)
        check(fourth.reconcile(entry) == null && !port.receipts.consume(entry.epoch))
        check(file(current).storage.installed(1)?.version == 2 && port.generation(current) == null)
        // The trusted fixture independently confirms the original generation after publication loss.
        check(port.owner.attest(current, 1))
        fourth.reconcile(entry)
        check(port.starts.size == 2 && fourth.reconcile(select(current)) == EpisodeAccess.Ready)
        write(current, 2)
        port.physical[current] = 2
        port.reopen()
        check(port.bind())
        val last = shell()
        check(last.reconcile(select(current)) == null && port.generation(current) == null)
        check(inspections == listOf(2) && file(current).storage.installed(2) == null)
        check(port.owner.attest(current, 2))
        check(last.reconcile(select(current)) == EpisodeAccess.Ready)
        check(last.reconcile(select(old)) == EpisodeAccess.Ready && transport.pending().isEmpty())
        check(inspections == listOf(2, 2, 1) && port.starts.size == 2)
        check(last.reconcile(select(extra, once = true)) == Downloading(.5f))
        check(port.starts.map { it.id } == listOf(old, current, extra))
    }

    @Test fun withdrawalSurvivesRebindingAndStopsOnlyTheIssuedReplacement() = runBlocking {
        val app = shell()
        half(app, current)
        val original = port.starts.first()
        val issued = checkNotNull(transport.active)
        val transfer = checkNotNull(port.active)
        check(!port.requestStop(original.client, transfer) && !port.stopping)
        port.now = 40
        check(transport.pinDiscard(original, 1, port.now) && port.bind())
        val event = port.discards.single()
        check(event.attempt === original.transfer && event.at == port.now && event.generation == 1L)
        check(tree(old, 1).toFile().deleteRecursively())
        scan = { check(port.bind()) }
        val withdrawn = select(current)
        check(app.reconcile(withdrawn) == null)
        check(transport.active === issued && port.stopping && transport.pending().single().attempt === original)
        check(!port.recordDiscard(event) && !transport.beginForeground(1))
        scan = {}
        port.reopen()
        check(port.bind())
        val next = shell()
        check(!app.stop(transfer) && app.reconcile(withdrawn) == null && next.reconcile(withdrawn) == null)
        val spent = select(current, once = true)
        check(next.reconcile(spent) == null && transport.pending().isEmpty())
        val send = port.stops.single()
        check(send() === issued && send() == null && !transport.settle(original, null, port.now))
        check(!transport.settle(issued, null, port.now) && transport.active === issued)
        port.active = null
        check(!transport.settle(issued, null, port.now + 1) && !transport.beginForeground(1))
        check(transport.settle(issued, null, port.now))
        port.state(current).value = DeliveryState.NotInstalled(2)
        next.reconcile(spent)
        next.reconcile(select(current))
        check(port.starts.size == 2 && !port.stopping)
        check(next.reconcile(select(current, once = true)) == Downloading(0f))
        val fresh = checkNotNull(transport.active)
        check(fresh.id == issued.id && fresh.number == 2 && fresh.client !== issued.client)
        check(send() == null && !transport.settle(issued, null, port.now) && transport.active === fresh)
        check(port.stops.size == 1 && port.starts.size == 3 && inspections.isEmpty())
    }
}
