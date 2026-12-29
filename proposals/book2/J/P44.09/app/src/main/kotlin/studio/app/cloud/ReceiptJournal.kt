package studio.app.cloud

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.zip.CRC32
import studio.app.cloud.SyncCoordinator.Local
import studio.app.cloud.SyncCoordinator.Selection
import studio.kernel.TitleId
import studio.services.core.cloud.CloudOffers

/** Stable private aliases, never platform IDs. The active slot supplies a monotone commit number. */
internal data class SaveScope(val profile: UUID, val client: UUID)
internal class Commit(val scope: SaveScope, val revision: Long)
internal data class Tombstone(val id: UUID, val edition: String)

/** Replace on every change, even a return to the same save or an empty slot. */
internal sealed interface Publication
/** The writer can separately attest the highest revision ever allocated, zero only before first use. */
internal class EmptySlot(val selection: Selection, val through: Commit? = null) : Publication
internal class ActiveSlot(
    val client: CloudOffers,
    val local: Local,
    val commit: Commit,
    val through: Commit? = null,
) : Publication

/** One trusted private file per install and title. Open again only after the previous writer has stopped. */
internal class ReceiptJournal(
    private val file: File,
    private val title: TitleId,
    private val currentSlot: () -> Publication?,
) {
    private class Floor(val revision: Long, val deletion: Tombstone?)
    private val floors = mutableMapOf<SaveScope, Floor>()
    private var healthy = true
    private var loaded: SyncCoordinator.Window? = null

    private var expected: ByteArray? = null

    /** Never reconstruct or replace a missing or changed record from a live writer's cache. */
    fun intact(): Boolean {
        val prior = expected ?: return false
        if (!healthy) return false
        healthy = try {
            file.length() == prior.size.toLong() && file.readBytes().contentEquals(prior)
        } catch (_: IOException) {
            false
        }
        return healthy
    }

    fun slot(selection: Selection): Publication? {
        if (selection.title != title) return null
        val slot = currentSlot() ?: return null
        val local = selection.local
        if (local == null) {
            if (slot !is EmptySlot || slot.selection !== selection) return null
            val through = slot.through ?: return slot
            return slot.takeIf { through.scope == selection.scope && coversReceipts(through) }
        }
        if (slot !is ActiveSlot || slot.client !== selection.client || slot.local !== local) return null
        if (selection.scope != slot.commit.scope) return null
        if (local.scope != slot.commit.scope || local.revision != slot.commit.revision) return null
        slot.through?.let {
            if (it.scope != slot.commit.scope || it.revision < slot.commit.revision || !coversReceipts(it)) return null
        }
        return slot.takeIf { it.commit.revision > 0 }
    }

    fun current(slot: Publication): Boolean = currentSlot() === slot

    private var prior: Floor? = null

    fun rejected(commit: Commit) {
        val previous = prior
        if (previous == null) floors.remove(commit.scope) else floors[commit.scope] = previous
    }

    /** The first sighting protects every local commit through this observation, including offline play. */
    fun observed(window: SyncCoordinator.Window, commit: Commit, deletion: Tombstone): Boolean {
        val floor = floors[commit.scope] ?: return false
        if (floor.deletion == deletion) return true
        save(window, commit, deletion = deletion)
        return false
    }

    fun coversReceipts(through: Commit): Boolean = through.revision >= (floors[through.scope]?.revision ?: 0L)

    fun permits(commit: Commit): Boolean = commit.revision > (floors[commit.scope]?.revision ?: 0L)

    private fun DataInputStream.flag(): Boolean = when (readUnsignedByte()) {
        0 -> false
        1 -> true
        else -> throw IOException("Invalid receipt flag")
    }

    fun restore(window: SyncCoordinator.Window, now: Long): Boolean {
        if (window.title != title || !healthy || now < 0) return false
        if (expected != null && !intact()) return false
        if (loaded === window) return true
        loaded = window
        floors.clear()
        healthy = false
        try {
            if (file.length() !in 1..65536) return false
            val bytes = file.readBytes()
            if (bytes.size < 8) return false
            val input = DataInputStream(bytes.inputStream())
            val version = input.readInt()
            if (version !in 1..3 || input.readUTF() != title.value) return false
            val attempt = input.readLong()
            val failure = input.readLong()
            val pending = input.flag()
            val count = input.readInt()
            if (attempt < -1 || failure < -1 || count !in 0..1024) return false
            if (pending && (attempt < 0 || count == 0)) return false
            repeat(count) {
                val scope = SaveScope(UUID(input.readLong(), input.readLong()), UUID(input.readLong(), input.readLong()))
                val revision = input.readLong()
                val deletion = if (version >= 2 && input.flag()) {
                    val id = UUID(input.readLong(), input.readLong())
                    val edition = input.readUTF()
                    if (edition.isBlank()) return false
                    Tombstone(id, edition)
                } else null
                if (revision < 0 || revision == 0L && (version < 3 || deletion == null)) return false
                if (floors.put(scope, Floor(revision, deletion)) != null) return false
            }
            if (pending && floors.values.none { it.revision > 0 }) return false
            val sum = CRC32().apply { update(bytes, 0, bytes.size - 8) }.value
            if (input.readLong() != sum || input.available() != 0) return false
            expected = bytes
            window.lastAttempt = if (pending || attempt > now) now else attempt.takeIf { it >= 0 }
            window.failedAt = failure.coerceAtMost(now).takeIf { it >= 0 }
            healthy = true
            return true
        } catch (_: IOException) {
            return false
        }
    }

    /** Publish before transport. A lost receipt must leave the original revision protected. */
    fun save(
        window: SyncCoordinator.Window,
        commit: Commit? = null,
        pending: Boolean = false,
        deletion: Tombstone? = null,
    ): Boolean {
        if (window.title != title || !intact()) return false
        if (pending && (commit == null || commit.revision <= 0 || window.lastAttempt == null)) return false
        if (commit != null && (commit.revision < 0 || commit.revision == 0L && deletion == null)) return false
        healthy = false
        if (pending && commit != null) prior = floors[commit.scope]
        if (commit != null) {
            val highest = maxOf(floors[commit.scope]?.revision ?: 0L, commit.revision)
            floors[commit.scope] = Floor(highest, deletion)
        }
        if (floors.size > 1024) return false
        try {
            val bytes = ByteArrayOutputStream()
            val output = DataOutputStream(bytes)
            output.writeInt(3)
            output.writeUTF(title.value)
            output.writeLong(window.lastAttempt ?: -1)
            output.writeLong(window.failedAt ?: -1)
            output.writeBoolean(pending)
            output.writeInt(floors.size)
            for ((scope, floor) in floors) {
                for (alias in listOf(scope.profile, scope.client)) {
                    output.writeLong(alias.mostSignificantBits)
                    output.writeLong(alias.leastSignificantBits)
                }
                output.writeLong(floor.revision)
                output.writeBoolean(floor.deletion != null)
                floor.deletion?.let {
                    output.writeLong(it.id.mostSignificantBits)
                    output.writeLong(it.id.leastSignificantBits)
                    output.writeUTF(it.edition)
                }
                if (bytes.size() > 65536 - Long.SIZE_BYTES) return false
            }
            output.writeLong(CRC32().apply { update(bytes.toByteArray()) }.value)
            val record = bytes.toByteArray()
            val temp = File.createTempFile("sync-", ".tmp", file.absoluteFile.parentFile)
            try {
                temp.outputStream().use {
                    it.write(record)
                    it.fd.sync()
                }
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING)
            } finally {
                temp.delete()
            }
            expected = record
            healthy = true
            return true
        } catch (_: IOException) {
            return false
        }
    }

    /** Explicit provisioning only, never call on recovery of a missing file. */
    fun initialize(): Boolean {
        if (!healthy || expected != null || !file.createNewFile()) return false
        expected = byteArrayOf()
        return save(SyncCoordinator.Window(title))
    }
}

/** Exact installed settings, with independent alias continuity and the verified active revision or attested vacancy. */
internal class WriterSettings(val selection: Selection, val scope: SaveScope, val committed: Long?)

/** An authenticated slot writer snapshot. Retire it on any change, even if the aliases later match again. */
internal class WriterHead(
    private val selection: Selection,
    private val title: TitleId,
    private val player: studio.services.core.identity.PlayerRef,
    private val client: CloudOffers,
    val through: Commit,
    private val settings: () -> WriterSettings?,
    private val current: () -> WriterHead?,
) {
    private val binding = settings()
    private var retired = false
    private val slot: Publication? = when (val local = selection.local) {
        null -> EmptySlot(selection, through)
        else -> local.revision?.takeIf { it in 1..through.revision }?.let {
            ActiveSlot(selection.client, local, Commit(through.scope, it), through)
        }
    }

    fun publication(selected: Selection): Publication? {
        if (retired || binding == null) return null
        if (current() !== this || settings() !== binding) {
            retired = true
            return null
        }
        if (selected !== selection || selected !== binding.selection || through.scope != selected.scope) return null
        if (binding.scope != through.scope || binding.committed != selected.local?.revision) return null
        if (selected.title != title || selected.player !== player || selected.client !== client) return null
        if (through.revision < 0 || selected.edition.isBlank()) return null
        selected.local?.let {
            if (!it.valid || it.player !== player || it.title != title || it.edition != selected.edition) return null
            if (it.scope != through.scope) return null
        }
        return slot
    }

    /** Atomically replace this exact authenticated head before returning a number to the slot writer. */
    fun reserve(
        selected: Selection,
        window: SyncCoordinator.Window,
        now: Long,
        replace: (WriterHead, WriterHead) -> Boolean,
    ): Commit? {
        val journal = window.journal ?: return null
        if (window.title != selected.title || window.busy || publication(selected) == null) return null
        if (!journal.restore(window, now) || !journal.coversReceipts(through)) return null
        if (through.revision == Long.MAX_VALUE || journal.slot(selected) !== slot) return null
        val next = Commit(through.scope, through.revision + 1)
        // Neither side can publish during a settings or allocation swap. Uncertainty needs a fresh head.
        retired = true
        val replacement = WriterHead(selection, title, player, client, next, settings, current)
        replacement.retired = true
        if (replacement.binding !== binding || !replace(this, replacement)) return null
        if (current() !== replacement || settings() !== binding || !journal.intact()) return null
        replacement.retired = false
        if (journal.slot(selected) === replacement.slot) return next
        replacement.retired = true
        return null
    }
}
