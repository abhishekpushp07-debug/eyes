package studio.app

import java.nio.file.Files
import java.nio.file.StandardOpenOption.APPEND
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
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
import studio.services.core.access.*
import studio.services.core.delivery.*
import studio.services.core.delivery.PrefetchPolicy.Trigger

@RunWith(Parameterized::class)
class DispatchInterruptionTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.HALF_DOWNLOAD && it.interruption == Interruption.NETWORK_DROP
        }.map { checkNotNull(it.point.episode) }.also { check(it == listOf(2, 4, 5)) }
    }

    @get:Rule val temp = TemporaryFolder()

    @Test fun meteredRestartRequiresANewPressAndOneVerifiedArrival() = runBlocking {
        check(run(false) == run(true))
    }

    private suspend fun run(drop: Boolean): List<Byte> {
        val root = temp.newFolder().toPath()
        val id = UnitId("sample", "part", "1", episode)
        val edition = Edition(id.title, 1, Origin.Delivered)
        val path = "packs/e$episode.pack"
        val bytes = byteArrayOf(1, episode.toByte())
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
        fun storage() = DeliveredPacks(root, root.resolve("retained"), edition, "s", id.file,
            mapOf(path to FileStamp(2, hash)))
        val room = object : Room<UnitId> {
            override fun freeBytes() = 51_000_000L
            override fun unitBytes(unit: UnitId) = 0L
            override fun saveBytes() = 0L
        }
        val network = CallbackConnectivity()
        val original = network.available()
        network.capabilities(original, true, true)
        val state = MutableStateFlow<DeliveryState>(DeliveryState.NotInstalled(2))
        val starts = mutableListOf<Long>()
        var stops = 0
        var checks = 0
        val port = object : DeliveryWriter {
            override var client = Any()
            override var request: Request? = null
            override var active: Attempt? = null
            override val transport = TransportReceipts()
            override var receipts = DispatchReceipts(root).also { it.provision() }
            override fun generation(id: UnitId) = 1L
            override fun state(unit: UnitId) = state.also { check(unit == id) }
            override fun reject(id: UnitId, generation: Long) = error("invalid arrival")
            override fun promote(attempt: Attempt) = error("foreground only")
            override suspend fun remove(unit: UnitId) = error("unexpected removal")
            override suspend fun fetch(unit: UnitId, allowMetered: Boolean) {
                check(unit == id && active == null && allowMetered)
                starts.add(checkNotNull(request).epoch)
                active = Attempt(client, unit, true, false, true).also(transport::accept)
                state.value = DeliveryState.Pending
            }
            override fun cancel(unit: UnitId) {
                check(unit == id && transport.stopping)
                stops++
            }
        }
        fun shell() = DeliveryCoordinator(port, network, room, AccessPolicy { 0L }, 1..1) { n, stream ->
            checks++
            stream.read().takeIf { n == episode && stream.read() == n }
        }
        fun press(epoch: Long, approved: Boolean = false) = Request(
            port.client, epoch, Trigger.CurrentRequested, episode, id, TitleSnapshot(Handover.Next, Pace.Own, null),
            setOf(id.title to episode - 1), listOf(File(id, 2, storage())), once = id.takeIf { approved }
        ).also { port.request = it }

        var app = shell()
        val first = press(1, true)
        check(app.reconcile(first) == Downloading(0f))
        val retired = checkNotNull(port.active)
        val folder = root.resolve("1")
        Files.createDirectories(folder.resolve("packs"))
        val partial = Files.write(folder.resolve(path), bytes.copyOf(1))
        state.value = DeliveryState.Downloading(Files.size(partial), 2)
        check(app.reconcile(first) == Downloading(.5f))
        check(storage().installed(1) == null && checks == 0)
        if (drop) {
            network.lost(original)
            check(app.reconcile(press(2)) == Downloading(.5f))
            check(stops == 1 && port.transport.stopping)
            network.capabilities(network.available(), true, true)
            network.capabilities(original, true, false)
            check(network.link.value == Link.Metered)
            val blocked = press(3, true)
            check(app.reconcile(blocked) == null && starts == listOf(1L))
            check(!port.transport.terminal(retired, port.active))
            Files.delete(partial)
            state.value = DeliveryState.NotInstalled(2)
            port.active = null
            check(port.transport.terminal(retired, port.active))

            val old = app
            port.client = Any()
            port.receipts = DispatchReceipts(root)
            app = shell()
            check(old.reconcile(blocked) == null && app.reconcile(blocked) == null)
            check(app.reconcile(press(3, true)) == NeedsDownload(2))
            check(app.reconcile(press(4)) == NeedsDownload(2))
            val stale = press(5, true)
            val fresh = press(6, true)
            check(app.reconcile(stale) == null && port.active == null)
            check(app.reconcile(fresh) == Downloading(0f))
            check(!app.stop(retired) && !port.transport.terminal(retired, null))
            Files.write(partial, bytes.copyOf(1))
        }
        val current = checkNotNull(port.active)
        Files.write(partial, bytes.copyOfRange(1, 2), APPEND)
        Files.writeString(folder.resolve("manifest.tsv"), "$path\t2\t$hash\n")
        state.value = DeliveryState.Downloading(Files.size(partial), 2)
        check(app.reconcile(checkNotNull(port.request)) == Downloading(1f))
        check(checks == 0 && storage().installed(1) == null)
        port.active = null
        check(port.transport.terminal(current, port.active))
        state.value = DeliveryState.Installed
        check(app.reconcile(press(7)) == EpisodeAccess.Ready)
        check(shell().reconcile(press(8)) == EpisodeAccess.Ready)
        check(checks == 1 && storage().installed(1) == edition)
        check(starts == if (drop) listOf(1L, 6L) else listOf(1L))
        check(stops == if (drop) 1 else 0)
        return checkNotNull(storage().history(episode)).toList().also { check(it == bytes.toList()) }
    }
}
