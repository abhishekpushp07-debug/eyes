package studio.app.delivery

import java.io.InputStream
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
)

internal class File(val id: UnitId, val bytes: Long, val storage: DeliveredPacks)
internal class Attempt(val client: Any, val id: UnitId, val current: Boolean, val retry: Boolean, val once: Boolean)

/** App-side facts from a single globally serialized, synchronous-acceptance test port. */
internal interface DeliveryWriter : PackDelivery {
    val client: Any
    val request: Request?
    val active: Attempt?
    val retired: Attempt?
    var consumed: Long
    fun generation(id: UnitId): Long?
    fun reject(id: UnitId, generation: Long)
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
    private fun UnitId.key() = FileKey(title, chapter, file, version)
    private fun current(r: Request) = client === port.client && r.client === client && port.request === r

    fun stop(attempt: Attempt): Boolean {
        if (client !== port.client || port.active !== attempt) return false
        if (attempt.client !== client && port.retired !== attempt) return false
        port.cancel(attempt.id)
        return true
    }

    private fun checked(file: File): Boolean {
        val id = file.id
        if (port.state(id).value != DeliveryState.Installed) return false
        val generation = port.generation(id) ?: return false
        if (file.storage.installed(generation) != null) return true
        var failure: DeliveryFailure? = null
        val ok = file.storage.install(generation) { path, hash ->
            failure = verifyUnit(path, hash, supported, inspect)
            failure == null
        }
        if (!ok && failure == DeliveryFailure.Integrity) port.reject(id, generation)
        return ok
    }

    suspend fun reconcile(r: Request): EpisodeAccess? {
        if (!current(r)) return null
        val active = port.active
        if (port.retired != null || active != null && active.client !== client) {
            port.consumed = maxOf(r.epoch, port.consumed)
            if (active == null) return null
            stop(active)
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

        val verified = (source + target).distinctBy { it.id }.filter(::checked).map { it.id }.toSet()
        val states = target.associate { it.id to port.state(it.id).value }
        val network = when (connectivity.link.value) {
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
        if (!current(r) || active !== port.active) return null
        if (active != null || r.once != null && (network != Network.Metered || decision !is Fetch)) {
            port.consumed = maxOf(r.epoch, port.consumed)
        }
        when {
            active != null && (!eligible || obsolete || decision is CancelPartial) -> stop(active)
            active != null && decision is Promote -> port.promote(active)
            eligible && active == null && decision is Fetch && r.epoch > port.consumed -> {
                port.consumed = r.epoch
                val next = target.single { it.id.key() == decision.file }
                val state = states.getValue(next.id)
                if (state is DeliveryState.NotInstalled || state is DeliveryState.Failed) {
                    port.fetch(next.id, r.allowMetered || network == Network.Metered && decision.current && next.id == r.once)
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
        return access.access(r.title, id, r.completed, chapter).takeIf { current(r) }
    }
}
