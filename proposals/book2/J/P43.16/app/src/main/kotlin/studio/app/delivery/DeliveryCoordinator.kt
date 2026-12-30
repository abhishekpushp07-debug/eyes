package studio.app.delivery

import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import studio.platform.net.Connectivity
import studio.platform.net.Link
import studio.platform.packs.DeliveredPacks
import studio.platform.storage.Room
import studio.services.core.access.*
import studio.services.core.delivery.*
import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Transfer
import studio.services.core.delivery.PrefetchPolicy.Trigger
import studio.services.core.delivery.PrefetchPolicy.Decision.*

/** A trusted writer snapshot. Replace it on every request, selection, consent or catalogue change. */
internal class Request(
    val client: Any,
    val epoch: Long,
    val trigger: Trigger,
    val chapter: Int,
    val selected: UnitId,
    val title: TitleSnapshot,
    val completed: Set<Pair<String, Int>>,
    val files: List<File>,
    val allowMetered: Boolean = false,
    val once: UnitId? = null,
    val owned: Boolean = true,
    val released: Boolean = true,
    val appTooOld: Boolean = false,
) {
    // Pin on first acceptance by the serialized writer. A handover cannot adopt an in-flight press.
    private var dispatch: DispatchReceipts? = null

    fun current(port: DeliveryWriter): Boolean {
        if (client !== port.client || port.request !== this) return false
        val writer = port.receipts
        if (dispatch == null) dispatch = writer
        return dispatch === writer
    }
}

internal class File(val id: UnitId, val bytes: Long, val storage: DeliveredPacks)
internal class Discard(val attempt: Attempt, val generation: Long, val at: Long)
internal class Attempt(val client: Any, val id: UnitId, current: Boolean, val retry: Boolean, val once: Boolean) {
    var current = current
        private set
    fun promote() { current = true }
}

private fun publishReceipt(path: Path, bytes: ByteBuffer) {
    val temp = Files.createTempFile(path.parent, "receipt-", ".tmp")
    try {
        FileChannel.open(temp, WRITE).use { channel ->
            while (bytes.hasRemaining()) channel.write(bytes)
            channel.force(true)
        }
        Files.move(temp, path, ATOMIC_MOVE)
    } finally {
        Files.deleteIfExists(temp)
    }
}

/** Settlement and physical inventory have distinct failure domains on the serialized storage writer. */
internal class SettledGenerations(private val directory: Path) {
    private fun key(id: UnitId): ByteArray = with(id) {
        val value = "$chapter:${title.length}:$title${file.length}:$file${version.length}:$version"
        MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray())
    }

    private fun record(key: ByteArray, generation: Long) =
        ByteBuffer.allocate(48).put(key).putLong(generation).putLong(generation.inv()).flip()

    private inline fun access(id: UnitId, action: (Path, ByteArray) -> Boolean): Boolean = try {
        val key = key(id)
        action(directory.resolve(key.toHexString()), key)
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private val physical = directory.resolveSibling("${directory.fileName}.physical")
    private val sequence = DispatchReceipts(physical)
    val available get() = sequence.committed() != null

    /** Only on a new installation. Loss of an existing sequence requires independent recovery. */
    fun provision() {
        Files.createFile(directory.resolveSibling("${directory.fileName}.provisioned"))
        Files.createDirectory(physical)
        sequence.provision()
    }

    /** An interrupted claim holds the inventory until its owner independently reconciles the sequence. */
    fun register(id: UnitId, generation: Long) = access(id) { path, key ->
        sequence.consume(generation) {
            publishReceipt(physical.resolve(path.fileName), record(key, generation))
        }
    }

    private fun matches(path: Path, key: ByteArray, generation: Long): Boolean {
        val expected = record(key, generation).array()
        return Files.isRegularFile(path, NOFOLLOW_LINKS) && Files.newInputStream(path, NOFOLLOW_LINKS).use {
            it.readNBytes(expected.size + 1).contentEquals(expected)
        }
    }

    fun current(id: UnitId, generation: Long) = generation > 0 && access(id) { path, key ->
        generation <= (sequence.committed() ?: return@access false) &&
            matches(physical.resolve(path.fileName), key, generation)
    }

    fun confirms(id: UnitId, generation: Long) = current(id, generation) && access(id) { path, key ->
        matches(path, key, generation)
    }

    /** Only after exact transport settlement, or independent positive confirmation of a base or settled unit. */
    fun attest(id: UnitId, generation: Long) = current(id, generation) && access(id) { path, key ->
        publishReceipt(path, record(key, generation))
        true
    }

    fun retire(id: UnitId, generation: Long) = current(id, generation) && access(id) { path, _ ->
        // Leave the physical claim retryable if clearing the settlement record fails.
        Files.deleteIfExists(path)
        Files.delete(physical.resolve(path.fileName))
        true
    }

    fun clear(id: UnitId) = access(id) { path, _ ->
        Files.deleteIfExists(path)
        true
    }
}

/** Keep with the surviving transport. Only its exact positive response permits local retirement. */
internal class DiscardRetirement {
    var confirmed: Discard? = null
        private set
    val pending get() = confirmed != null

    fun acknowledge(event: Discard, confirm: () -> Boolean): Boolean {
        if (pending || !confirm()) return false
        confirmed = event
        return true
    }

    /** Run without interruption after acknowledgement or a complete rebind. Never retire a replacement. */
    fun finish(
        receipts: InstallationReceipts<*>, reserved: Attempt?, active: Attempt?,
        generation: (UnitId) -> Long?, retired: (Discard) -> Unit,
    ): Boolean {
        val event = confirmed ?: return true
        val id = event.attempt.id
        // A replacement can occupy the slot before it appears in the installed snapshot.
        if (reserved?.id == id || active?.id == id) return false
        val current = generation(id) ?: return false
        val owner = receipts.owner
        val pending = receipts.pendingGeneration(id)
        if (pending != null && (pending != current || pending <= event.generation)) return false
        if (current == event.generation) {
            if (!owner.retire(id, current)) return false
            retired(event)
        } else if (current < event.generation || !owner.current(id, current)) return false
        confirmed = null
        return true
    }
}

/** Bind the complete transport snapshot on the serialized writer. D stays opaque to the shell. */
internal class InstallationReceipts<D : Any>(val owner: SettledGenerations) {
    private class Bound<D>(val dispatch: D, val transfer: Attempt, val generation: Long, val discard: Discard?)
    private val pending = mutableMapOf<UnitId, Bound<D>>()

    fun bind(id: UnitId, client: Any, transfer: Any, dispatch: D, generation: Long, discardedAt: Long?): Boolean {
        if (transfer !is Attempt || transfer.id != id || transfer.client !== client || id in pending ||
            generation <= 0 || discardedAt != null && discardedAt < 0) return false
        pending[id] = Bound(dispatch, transfer, generation, discardedAt?.let { Discard(transfer, generation, it) })
        return true
    }

    fun pendingGeneration(id: UnitId) = pending[id]?.generation
    val discards get() = pending.values.mapNotNull { it.discard }
    /** Only an independent, trusted inventory can identify a base or already settled generation. */
    fun generation(id: UnitId, current: Long?): Long? {
        if (current == null || current <= 0) return null
        val prior = pending[id]
        return current.takeIf {
            if (prior == null) owner.confirms(id, it) else prior.generation == it && owner.current(id, it)
        }
    }

    fun discard(
        event: Discard, current: Long?, now: Long, retirement: DiscardRetirement, confirm: (D) -> Boolean,
    ): Boolean {
        val id = event.attempt.id
        val prior = pending[id] ?: return false
        if (prior.discard !== event || generation(id, current) != prior.generation || now < event.at) return false
        try {
            if (retirement.pending || !confirm(prior.dispatch) || retirement.confirmed !== event) return false
        } catch (_: IOException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
        pending.remove(id)
        return true
    }

    fun verify(
        id: UnitId, expected: Long, current: Long?, valid: Boolean, now: Long, retirement: DiscardRetirement,
        confirm: (D) -> Boolean,
    ): Boolean {
        if (expected != generation(id, current)) return false
        val prior = pending[id] ?: return valid || owner.retire(id, expected)
        if (prior.discard != null || retirement.pending) return false
        val accepted = if (valid) confirm(prior.dispatch)
            else retirement.acknowledge(Discard(prior.transfer, expected, now)) { confirm(prior.dispatch) }
        if (!accepted) return false
        pending.remove(id)
        return !valid || owner.attest(id, expected)
    }
}

/** One trusted private directory per global writer. Provision the initial receipt only on a new install. */
internal class DispatchReceipts(private val directory: Path) {
    private val path = directory.resolve("consumed")
    private var seen = 0L

    fun provision() {
        Files.createFile(path)
        publish(0)
    }

    /** Negative values reserve a physical generation across both sides of its per-file rename. */
    fun committed(): Long? = try {
        val bytes = if (Files.isRegularFile(path, NOFOLLOW_LINKS))
            Files.newInputStream(path, NOFOLLOW_LINKS).use { it.readNBytes(17) } else null
        if (bytes?.size != 16) null else {
            val data = ByteBuffer.wrap(bytes)
            data.long.takeIf { it >= 0 && data.long == it.inv() }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    /** Retire even a refused press in this writer. Recovery requires a fresh request. */
    fun consume(epoch: Long, publishClaim: (() -> Unit)? = null): Boolean {
        if (epoch <= seen) return false
        seen = epoch
        return try {
            if (epoch <= (committed() ?: return false)) return false
            if (publishClaim != null) {
                publish(-epoch)
                publishClaim()
            }
            publish(epoch)
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun publish(epoch: Long) =
        publishReceipt(path, ByteBuffer.allocate(16).putLong(epoch).putLong(epoch.inv()).flip())
}

/** The transport owns the reservation even when a start has no definitive reply. */
internal interface DeliveryWriter : PackDelivery {
    val client: Any
    val request: Request?
    val active: Attempt?
    val reserved: Attempt?
    val stopping: Boolean
    /** Check the calling shell and enqueue cancellation of the original dispatch in one writer turn. */
    fun requestStop(caller: Any, attempt: Attempt): Boolean
    /** After any wait, call admit exactly once immediately before uninterrupted transport admission. */
    suspend fun fetch(unit: UnitId, allowMetered: Boolean, admit: () -> Boolean): Boolean
    val receipts: DispatchReceipts
    /** Check the exact owner, its available sequence and the complete, current transport binding. */
    val installationsCurrent: Boolean
    val installationWriter: Any
    fun generation(id: UnitId): Long?
    /** Retain exact transport terminals across shells until the same installation rescans removed. */
    val discards: List<Discard>
    /** Keep the original caller and press through lookup, removal scan and terminal acknowledgement. */
    fun recordDiscard(request: Request, writer: Any, event: Discard, caller: CoroutineContext): Boolean {
        var open = true
        fun current() = open && request.current(this) && writer === installationWriter && installationsCurrent &&
            discards.any { it === event } && event.generation > 0 && generation(event.attempt.id) == event.generation &&
            caller.isActive
        if (!current()) return false
        return try {
            scanDiscard(writer, event, ::current)
        } finally {
            open = false
        }
    }

    /** Check stillCurrent on entry and again after scanning, immediately before uninterrupted confirmation. */
    fun scanDiscard(writer: Any, event: Discard, stillCurrent: () -> Boolean): Boolean
    fun canVerify(r: Request, writer: Any, id: UnitId, generation: Long) =
        r.current(this) && writer === installationWriter && installationsCurrent && generation(id) == generation &&
            state(id).value == DeliveryState.Installed && discards.none { it.attempt.id == id }

    /** Keep the original caller through any delay. Commit without suspension on the serialized writer. */
    fun recordVerification(
        request: Request, writer: Any, id: UnitId, generation: Long, valid: Boolean, caller: CoroutineContext,
    ) = canVerify(request, writer, id, generation) && caller.isActive &&
        recordVerification(writer, id, generation, valid)

    /** Uninterrupted effect. Match the original installation receipt before settling either verdict. */
    fun recordVerification(writer: Any, id: UnitId, generation: Long, valid: Boolean): Boolean
    fun promote(attempt: Attempt)
}

/** Only the shell IO writer calls this, outside input handling. No work survives in this object. */
internal class DeliveryCoordinator(
    private val port: DeliveryWriter,
    private val connectivity: Connectivity,
    private val room: Room<UnitId>,
    private val access: AccessPolicy,
    private val supported: IntRange,
    private val inspect: (Int, InputStream) -> Int?,
) {
    private val client = port.client
    // A cold shell can reuse the same client handle. Inventory rebinds keep this writer.
    private val receipts = port.receipts
    private fun UnitId.key() = FileKey(title, chapter, file, version)
    private fun current(r: Request) = receipts === port.receipts && r.client === client && r.current(port)

    fun stop(attempt: Attempt): Boolean {
        if (receipts !== port.receipts || client !== port.client || port.active !== attempt) return false
        if (port.reserved !== attempt) return false
        return port.stopping || port.requestStop(client, attempt)
    }

    private fun checked(r: Request, writer: Any, file: File, caller: CoroutineContext): Long? {
        fun ownsBinding() = current(r) && writer === port.installationWriter && port.installationsCurrent
        if (!caller.isActive || !ownsBinding()) return null
        val id = file.id
        if (port.state(id).value != DeliveryState.Installed || port.discards.any { it.attempt.id == id }) return null
        val generation = port.generation(id) ?: return null
        fun live() = port.canVerify(r, writer, id, generation)
        var failure: DeliveryFailure? = null
        val ok = file.storage.installed(generation) != null || file.storage.install(generation) { path, hash ->
            failure = verifyUnit(path, hash, supported, inspect)
            failure == null && live() && caller.isActive
        }
        if (!ok && failure != DeliveryFailure.Integrity) return null
        return generation.takeIf { port.recordVerification(r, writer, id, generation, ok, caller) && ok }
    }

    suspend fun reconcile(r: Request): EpisodeAccess? {
        val caller = currentCoroutineContext()
        if (!caller.isActive || !current(r) || r.epoch <= 0) return null
        val writer = port.installationWriter
        val bound = port.installationsCurrent
        // Drain retired versions too. A press predating disposal cannot authorize the replacement.
        for (event in if (bound) port.discards else emptyList()) {
            if (!current(r)) return null
            if (!caller.isActive || writer !== port.installationWriter || !port.installationsCurrent) break
            val id = event.attempt.id
            val sameChapter = id.title == r.selected.title && id.version == r.selected.version &&
                id.chapter == r.selected.chapter
            if (sameChapter || id == r.once) receipts.consume(r.epoch)
            port.recordDiscard(r, writer, event, caller)
        }
        // A rebind invalidates new work, but the same client can still withdraw consent for its live transfer.
        if (!current(r)) return null
        val active = port.active
        val receipt = port.reserved
        if (active !== receipt || port.stopping || active != null && active.client !== client) {
            receipts.consume(r.epoch)
            if (active != null && active === receipt) stop(active)
            return null
        }
        val id = r.selected
        val foreground = r.trigger == Trigger.CurrentRequested || r.trigger == Trigger.Retry
        val n = if (foreground) r.chapter else r.chapter + 1
        val source = r.files.filter { it.id.chapter == r.chapter }
        val target = r.files.filter { it.id.chapter == n }
        val valid = id.chapter == n && id in target.map { it.id } && r.files.distinctBy { it.id }.size == r.files.size &&
            r.files.all { it.id.title == id.title && it.id.version == id.version && it.bytes in 1..60_000_000 }
        if (!valid) {
            if (active != null) stop(active)
            return EpisodeAccess.Unavailable(AccessBlock.InvalidManifest)
        }

        val relevant = (source + target).distinctBy { it.id }
        val inventory = if (!bound || r.appTooOld) emptyMap() else
            relevant.mapNotNull { file ->
                checked(r, writer, file, caller)?.let { file.id to it }
            }.toMap()
        val verified = inventory.keys
        fun stillVerified(): Boolean {
            val discarded = port.discards
            if (!bound || writer !== port.installationWriter || !port.installationsCurrent) return false
            if (relevant.any { port.state(it.id).value == DeliveryState.Installed && port.generation(it.id) == null }) {
                return false
            }
            return inventory.all { (unit, generation) ->
                port.generation(unit) == generation && port.state(unit).value == DeliveryState.Installed &&
                    discarded.none { it.attempt.id == unit }
            }
        }
        val states = target.associate { it.id to port.state(it.id).value }
        val link = connectivity.link.value
        val network = when (link) {
            Link.None -> Network.Offline
            Link.Metered -> Network.Metered
            Link.Unmetered -> Network.Unmetered
        }
        val files = r.files.groupBy { it.id.chapter }.mapValues { (_, group) ->
            group.map { file ->
                val state = states[file.id]
                val status = when {
                    file.id in verified -> Status.Verified
                    state == DeliveryState.Installed -> Status.Staged
                    state == DeliveryState.Failed(DeliveryFailure.Integrity) -> Status.IntegrityFailure
                    file.id == active?.id && active.retry -> Status.IntegrityFailure
                    else -> Status.Missing
                }
                Asset(file.id.key(), status, room.fits(file.bytes))
            }
        }
        val facts = Facts(r.trigger, id.title, r.chapter, r.epoch, files, r.completed, network, r.allowMetered)
        val transfer = active?.let {
            Transfer(it.id.key(), it.current, r.files.any { f -> f.id == it.id && room.fits(f.bytes) }, it.retry)
        }
        val once = if (active != null) active.id.key().takeIf { active.once } else r.once?.key()
        val eligible = r.owned && r.released && !r.appTooOld && r.title.handover == Handover.Next
        val decision = PrefetchPolicy.decide(facts, transfer, once)
        val desired = PrefetchPolicy.decide(facts, once = once)
        val obsolete = active != null && !active.current &&
            (desired !is Fetch || desired.file != active.id.key())
        if (!current(r) || active !== port.active || receipt !== port.reserved) return null
        val cancel = !eligible || obsolete || decision is CancelPartial
        if (!caller.isActive) {
            receipts.consume(r.epoch)
            // A partial inspection cannot disqualify an existing transfer. Independent withdrawals still apply.
            val withdrawn = network == Network.Offline ||
                network == Network.Metered && !r.allowMetered && once == null
            if (active != null && (!eligible || transfer?.fits == false || withdrawn)) stop(active)
            return null
        }
        if (!stillVerified()) {
            receipts.consume(r.epoch)
            if (active != null && (!active.current || cancel)) stop(active)
            return null
        }
        if (active != null || r.once != null && (network != Network.Metered || decision !is Fetch)) {
            receipts.consume(r.epoch)
        }
        when {
            active != null && cancel -> stop(active)
            active != null && decision is Promote -> port.promote(active)
            eligible && active == null && decision is Fetch && receipts.consume(r.epoch) &&
                (r.trigger != Trigger.Retry || decision.file == id.key()) -> {
                val next = target.single { it.id.key() == decision.file }
                val state = states.getValue(next.id)
                if (state is DeliveryState.NotInstalled || state is DeliveryState.Failed) {
                    val metered = r.allowMetered || network == Network.Metered && decision.current && next.id == r.once
                    // The press is already spent. Never substitute a newer selection when this handoff resumes.
                    var pending = true
                    try {
                        val admitted = port.fetch(next.id, metered) {
                            if (!pending) return@fetch false
                            pending = false
                            room.fits(next.bytes) && connectivity.link.value == link &&
                                current(r) && receipts.committed() == r.epoch &&
                                stillVerified() && states.all { (unit, prior) -> port.state(unit).value == prior } &&
                                port.active == null && port.reserved == null && !port.stopping && caller.isActive
                        }
                        if (!admitted || pending || !caller.isActive) return null
                    } finally {
                        pending = false
                    }
                }
            }
        }
        if (!current(r)) return null
        val needed = target.firstOrNull { it.id !in verified }?.bytes ?: 0L
        val short = if (needed == 0L || room.fits(needed)) 0L else
            (needed + 50_000_000L - room.freeBytes().coerceAtLeast(0L)).coerceAtLeast(0L)
        val chapter = ChapterDelivery(id, target.map { RequiredFile(it.id, it.bytes) },
            target.associate { it.id to port.state(it.id).value }, verified,
            r.appTooOld, r.released, r.owned, short)
        return access.access(r.title, id, r.completed, chapter).takeIf { stillVerified() && current(r) && caller.isActive }
    }
}
