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

/** Replace on every change, even a return to the same save or an empty slot. */
internal sealed interface Publication
internal class EmptySlot(val selection: Selection) : Publication
internal class ActiveSlot(val client: CloudOffers, val local: Local, val commit: Commit) : Publication

/** One trusted private file per install and title. Open again only after the previous writer has stopped. */
internal class ReceiptJournal(
    private val file: File,
    private val title: TitleId,
    private val currentSlot: () -> Publication?,
) {
    private val floors = mutableMapOf<SaveScope, Long>()
    private var healthy = true
    private var loaded: SyncCoordinator.Window? = null

    fun slot(selection: Selection): Publication? {
        if (selection.title != title) return null
        val slot = currentSlot() ?: return null
        val local = selection.local
        if (local == null) return slot.takeIf { it is EmptySlot && it.selection === selection }
        if (slot !is ActiveSlot || slot.client !== selection.client || slot.local !== local) return null
        if (local.scope != slot.commit.scope || local.revision != slot.commit.revision) return null
        return slot.takeIf { it.commit.revision > 0 }
    }

    fun current(slot: Publication): Boolean = currentSlot() === slot

    private var prior: Long? = null

    fun rejected(commit: Commit) {
        val previous = prior
        if (previous == null) floors.remove(commit.scope) else floors[commit.scope] = previous
    }

    fun permits(commit: Commit, deleted: Boolean): Boolean {
        val floor = floors[commit.scope] ?: return !deleted
        return commit.revision > floor
    }

    fun restore(window: SyncCoordinator.Window, now: Long): Boolean {
        if (window.title != title || !healthy || now < 0) return false
        if (loaded === window) return true
        loaded = window
        floors.clear()
        healthy = false
        try {
            if (file.length() !in 1..65536) return false
            val bytes = file.readBytes()
            if (bytes.size < 8) return false
            val input = DataInputStream(bytes.inputStream())
            if (input.readInt() != 1 || input.readUTF() != title.value) return false
            val attempt = input.readLong()
            val failure = input.readLong()
            val pending = input.readBoolean()
            val count = input.readInt()
            if (attempt < -1 || failure < -1 || count !in 0..1024) return false
            repeat(count) {
                val scope = SaveScope(UUID(input.readLong(), input.readLong()), UUID(input.readLong(), input.readLong()))
                val revision = input.readLong()
                if (revision <= 0 || floors.put(scope, revision) != null) return false
            }
            val sum = CRC32().apply { update(bytes, 0, bytes.size - 8) }.value
            if (input.readLong() != sum || input.available() != 0) return false
            window.lastAttempt = if (pending || attempt > now) now else attempt.takeIf { it >= 0 }
            window.failedAt = failure.coerceAtMost(now).takeIf { it >= 0 }
            healthy = true
            return true
        } catch (_: IOException) {
            return false
        }
    }

    /** Publish before transport. A lost receipt must leave the original revision protected. */
    fun save(window: SyncCoordinator.Window, commit: Commit? = null, pending: Boolean = false): Boolean {
        if (!healthy || window.title != title) return false
        healthy = false
        if (pending && commit != null) prior = floors[commit.scope]
        if (commit != null) floors[commit.scope] = maxOf(floors[commit.scope] ?: 0L, commit.revision)
        if (floors.size > 1024) return false
        try {
            val bytes = ByteArrayOutputStream()
            val output = DataOutputStream(bytes)
            output.writeInt(1)
            output.writeUTF(title.value)
            output.writeLong(window.lastAttempt ?: -1)
            output.writeLong(window.failedAt ?: -1)
            output.writeBoolean(pending)
            output.writeInt(floors.size)
            for ((scope, revision) in floors) {
                for (alias in listOf(scope.profile, scope.client)) {
                    output.writeLong(alias.mostSignificantBits)
                    output.writeLong(alias.leastSignificantBits)
                }
                output.writeLong(revision)
            }
            output.writeLong(CRC32().apply { update(bytes.toByteArray()) }.value)
            val temp = File.createTempFile("sync-", ".tmp", file.absoluteFile.parentFile)
            try {
                temp.outputStream().use {
                    bytes.writeTo(it)
                    it.fd.sync()
                }
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING)
            } finally {
                temp.delete()
            }
            healthy = true
            return true
        } catch (_: IOException) {
            return false
        }
    }

    /** Explicit provisioning only, never call on recovery of a missing file. */
    fun initialize(): Boolean = file.createNewFile() && save(SyncCoordinator.Window(title))
}
