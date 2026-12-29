package studio.surfaces

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.zip.CRC32
import studio.engine.vm.Input
import studio.script.model.ir.Nothing
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.SessionStack.Send

/** Private draft envelope. The session writer installs and reopens one image, never a second receipt file. */
internal class StackSave private constructor(val send: Send, val accepted: Boolean) {
    /** One actor operation on the serial save worker. Newer snapshots may replace its first offer. */
    class Writer private constructor(
        private val run: Int,
        private var latest: Long,
        private val send: Send,
        private val position: Int,
        private val option: Int,
        private var prefix: List<Input>,
    ) {
        private var pending: ByteArray? = null

        fun retire() {
            latest = Long.MAX_VALUE
            pending = null
        }

        internal fun image() = pending?.clone()

        /** Actor revisions advance even on view-only changes. A new run or a rewritten prefix cannot inherit proof. */
        fun offer(
            owner: Int,
            revision: Long,
            checkpoint: ByteArray,
            decode: (ByteArray) -> List<Input>?,
        ): Boolean {
            if (owner != run || revision <= latest || checkpoint.isEmpty()) return false
            val saved = checkpoint.clone()
            val journal = decode(saved)?.toList() ?: return false
            if (revision <= latest) return false
            if (journal.size < prefix.size || journal.subList(0, prefix.size) != prefix) return false
            pending = envelope(send, position, option, journal.size, saved) ?: return false
            prefix = journal
            latest = revision
            return true
        }

        /** Only the current offer may replace the slot. On I/O failure retain it for a writer retry. */
        fun install(revision: Long, slot: Path): Boolean {
            val image = pending ?: return false
            if (revision != latest) return false
            return stage(slot, image) { temp ->
                Files.move(temp, slot, ATOMIC_MOVE, REPLACE_EXISTING)
                retire()
                true
            }
        }

        /** Immutable capture used by the autosave worker. A retry may prepare the same image again. */
        fun encode(inputs: List<Input>, bytes: ByteArray, decode: (ByteArray) -> List<Input>?): ByteArray? {
            if (inputs.size < prefix.size || inputs.subList(0, prefix.size) != prefix) return null
            val copy = bytes.clone()
            if (copy.isEmpty() || decode(copy) != inputs) return null
            return envelope(send, position, option, inputs.size, copy)
        }

        companion object {
            /** Capture before conflation, while the actor still owns both sides of this exact Submit. */
            fun capture(
                run: Int,
                revision: Long,
                send: Send,
                submitted: Input,
                accepted: Boolean,
                before: List<Input>,
                after: List<Input>,
            ): Writer? {
                if (revision < 0 || submitted !== send.input) return null
                val option = if (accepted) {
                    if (after.size != before.size + 1 || after.subList(0, before.size) != before) return null
                    val choice = after.last() as? Input.Choose ?: return null
                    if (choice.interaction != send.input.interaction || choice.option < 0) return null
                    choice.option
                } else {
                    if (before != after) return null
                    -1
                }
                return Writer(run, revision - 1, send, before.size, option, after.toList())
            }
        }
    }

    companion object {
        /** The owner checks its fence immediately before the atomic rename, after all slow work. */
        fun stage(slot: Path, image: ByteArray, publish: (Path) -> Boolean): Boolean {
            val temp = Files.createTempFile(slot.toAbsolutePath().parent, "stack", ".tmp")
            try {
                FileOutputStream(temp.toFile()).use {
                    it.write(image)
                    it.fd.sync()
                }
                return publish(temp)
            } finally {
                Files.deleteIfExists(temp)
            }
        }

        // Match the original typed selection even when two answers resolve to the same choice.
        private fun key(send: Send): ByteArray? {
            val input = send.input
            if (input != Input.Submit(input.interaction, input.target)) return null
            val keys = when (val target = input.target) {
                Nothing -> emptyList()
                is SetOf -> target.items.map {
                    when (it) {
                        is Target.Pin -> "pin:${it.id}"
                        is Target.File -> "file:${it.id}"
                        else -> return null
                    }
                }.sorted().ifEmpty { return null }
                else -> return null
            }
            val bytes = ByteArrayOutputStream()
            with(DataOutputStream(bytes)) {
                writeUTF("stack-2")
                writeUTF(send.id.attempt)
                writeLong(send.id.number)
                writeInt(input.interaction)
                writeInt(keys.size)
                keys.forEach(::writeUTF)
            }
            return bytes.toByteArray()
        }

        /** Only the actor's original Submit may bind its lowered P26.05 reference to this operation. */
        fun image(
            send: Send,
            submitted: Input,
            accepted: Boolean,
            before: List<Input>,
            after: List<Input>,
            checkpoint: ByteArray,
            decode: (ByteArray) -> List<Input>?,
        ): ByteArray? {
            val writer = Writer.capture(0, 0, send, submitted, accepted, before, after) ?: return null
            if (!writer.offer(0, 0, checkpoint) { decode(it)?.takeIf { inputs -> inputs == after } }) return null
            return writer.image()
        }

        private fun envelope(send: Send, position: Int, option: Int, count: Int, saved: ByteArray): ByteArray? {
            val bytes = ByteArrayOutputStream()
            with(DataOutputStream(bytes)) {
                write(key(send) ?: return null)
                writeInt(position)
                writeInt(option)
                writeInt(count)
                write(saved)
                writeInt(checksum(bytes.toByteArray()))
            }
            return bytes.toByteArray()
        }

        /** Supply only the committed slot, including after a restart. Missing or invalid proof never means refusal. */
        fun read(send: Send, slot: Path, decode: (ByteArray) -> List<Input>?): StackSave? {
            val image = try {
                Files.readAllBytes(slot)
            } catch (_: IOException) {
                return null
            }
            val key = key(send) ?: return null
            if (image.size <= key.size + 4 * Int.SIZE_BYTES) return null
            val input = DataInputStream(ByteArrayInputStream(image))
            if (!ByteArray(key.size).also(input::readFully).contentEquals(key)) return null
            val position = input.readInt()
            val option = input.readInt()
            val count = input.readInt()
            if (position < 0 || option < -1) return null
            val checkpoint = ByteArray(input.available() - Int.SIZE_BYTES).also(input::readFully)
            if (input.readInt() != checksum(image, image.size - Int.SIZE_BYTES)) return null
            val after = decode(checkpoint) ?: return null
            if (after.size != count) return null
            if (option == -1) {
                if (after.size < position) return null
            } else if (after.getOrNull(position) != Input.Choose(send.input.interaction, option)) {
                return null
            }
            return StackSave(send, option != -1)
        }

        private fun checksum(bytes: ByteArray, length: Int = bytes.size): Int =
            CRC32().apply { update(bytes, 0, length) }.value.toInt()
    }
}
