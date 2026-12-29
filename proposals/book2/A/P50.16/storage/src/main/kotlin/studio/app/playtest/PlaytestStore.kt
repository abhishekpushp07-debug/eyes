package studio.app.playtest

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.ByteBuffer
import java.nio.channels.ClosedByInterruptException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.util.zip.CRC32
import studio.ui.hub.beta.BetaFeedback
import studio.ui.hub.beta.playtestRows

/** One serial writer off the UI thread, in an existing private directory dedicated to this beta profile. */
class PlaytestStore private constructor(
    private val root: Path,
    private val guard: FileChannel,
    private val log: PlaytestLogII
) : Closeable {
    companion object {
        private const val LIMIT = 32 + 36 * BetaFeedback.MAX_ITEMS
        private val active = mutableSetOf<Path>()

        fun open(isBeta: Boolean, directory: File): PlaytestStore? =
            acquire(isBeta, directory) { restore() }

        /** Explicit reset also works after a corrupt file or invalid day. No automatic reset on read failure. */
        fun erase(isBeta: Boolean, directory: File): Boolean = acquire(isBeta, directory) {
            Files.notExists(saved, NOFOLLOW_LINKS) ||
                Files.isRegularFile(saved, NOFOLLOW_LINKS) && Files.deleteIfExists(saved)
        }?.use { true } ?: false

        private fun acquire(
            isBeta: Boolean,
            directory: File,
            prepare: PlaytestStore.() -> Boolean
        ): PlaytestStore? {
            val log = PlaytestLogII.open(isBeta) ?: return null
            return disk(null) {
                if (!Files.isDirectory(directory.toPath(), NOFOLLOW_LINKS)) return@disk null
                val root = directory.toPath().toRealPath()
                if (!synchronized(active) { active.add(root) }) return@disk null
                var guard: FileChannel? = null
                var ready = false
                try {
                    guard = FileChannel.open(root.resolve("playtest.lock"), CREATE, WRITE, NOFOLLOW_LINKS)
                    if (guard.tryLock() == null) return@disk null
                    val store = PlaytestStore(root, guard, log)
                    if (Files.isRegularFile(store.pending, NOFOLLOW_LINKS)) Files.delete(store.pending)
                    if (!Files.notExists(store.pending, NOFOLLOW_LINKS) || !store.prepare()) return@disk null
                    ready = true
                    store
                } finally {
                    if (!ready) disk(Unit) { release(root, guard) }
                }
            }
        }

        private fun release(root: Path, guard: FileChannel?) {
            try {
                guard?.close()
            } finally {
                synchronized(active) { active.remove(root) }
            }
        }

        private inline fun <T> disk(failed: T, action: () -> T): T = try {
            action()
        } catch (failure: InterruptedIOException) {
            throw failure
        } catch (failure: ClosedByInterruptException) {
            throw failure
        } catch (_: OverlappingFileLockException) {
            failed
        } catch (_: IOException) {
            failed
        } catch (_: SecurityException) {
            failed
        }
    }

    private val saved = root.resolve("playtest.bin")
    private val pending = root.resolve("playtest.pending")

    fun opened(arrivedMs: Long, openedMs: Long) = update { opened(arrivedMs, openedMs) }
    fun waited(startedMs: Long, endedMs: Long, endedEarly: Boolean) = update { waited(startedMs, endedMs, endedEarly) }
    fun hinted(step: Int) = update { hinted(step) }
    fun timedOut(clock: Int) = update { timedOut(clock) }
    fun resumed(place: Int, leftMs: Long, returnedMs: Long) = update { resumed(place, leftMs, returnedMs) }
    fun coached(instrument: Int) = update { coached(instrument) }
    fun snapshot() = log.snapshot()
    fun export(directory: File) = log.export(directory)

    override fun close() {
        if (!guard.isOpen) return
        log.retire()
        release(root, guard)
    }

    private inline fun update(add: PlaytestLogII.() -> Boolean): Boolean {
        if (!guard.isOpen) return false
        var committed = false
        try {
            val valid = log.add()
            // A rejected event commits an unreadable marker, so reopening cannot export an incomplete day.
            val body = if (valid) {
                checkNotNull(playtestRows(checkNotNull(snapshot()))).encodeToByteArray()
            } else byteArrayOf()
            val crc = CRC32().apply { update(body) }
            val encoded = ByteBuffer.allocate(8 + body.size).putInt(1).putInt(crc.value.toInt()).put(body)
            val bytes = ByteBuffer.wrap(encoded.array())
            committed = disk(false) {
                FileChannel.open(pending, CREATE_NEW, WRITE).use { file ->
                    while (bytes.hasRemaining()) {
                        if (file.write(bytes) == 0) return@disk false
                    }
                    file.force(true)
                }
                Files.move(pending, saved, ATOMIC_MOVE, REPLACE_EXISTING)
                valid
            }
            return committed
        } finally {
            if (!committed) disk(Unit) { close() }
        }
    }

    private fun restore(): Boolean {
        if (Files.notExists(saved, NOFOLLOW_LINKS)) return true
        if (!Files.isRegularFile(saved, NOFOLLOW_LINKS)) return false
        val size = Files.size(saved)
        if (size !in 9L..LIMIT.toLong()) return false
        val bytes = ByteArray(size.toInt())
        Files.newInputStream(saved, NOFOLLOW_LINKS).buffered().use { stream ->
            java.io.DataInputStream(stream).readFully(bytes)
            if (stream.read() != -1) return false
        }
        val header = ByteBuffer.wrap(bytes)
        val crc = CRC32().apply { update(bytes, 8, bytes.size - 8) }
        if (header.int != 1 || header.int != crc.value.toInt()) return false
        val text = bytes.decodeToString(8)
        if (!text.startsWith("log\n") || !text.endsWith('\n')) return false
        for (row in text.removePrefix("log\n").dropLast(1).lineSequence()) {
            val fields = row.split(' ', limit = 4)
            val value = fields.getOrNull(1) ?: return false
            val extra = fields.getOrNull(2)
            val accepted = when (fields[0]) {
                "1" -> log.opened(0, value.toLongOrNull() ?: return false)
                "2" -> log.waited(0, value.toLongOrNull() ?: return false, extra == "1")
                "3" -> log.hinted(value.toIntOrNull() ?: return false)
                "4" -> log.timedOut(value.toIntOrNull() ?: return false)
                "5" -> log.resumed(value.toIntOrNull() ?: return false, 0, extra?.toLongOrNull() ?: return false)
                "6" -> log.coached(value.toIntOrNull() ?: return false)
                else -> false
            }
            if (!accepted) return false
        }
        return playtestRows(log.snapshot() ?: return false) == text
    }
}
