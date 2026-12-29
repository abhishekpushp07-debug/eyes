package studio.surfaces

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.CRC32
import studio.engine.vm.Input
import studio.script.model.ir.Nothing
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.SessionStack.Send

/** Private draft envelope. The session writer installs and reopens one image, never a second receipt file. */
internal class StackSave private constructor(val send: Send, val accepted: Boolean) {
    companion object {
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
                writeUTF("stack-1")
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
            if (submitted !== send.input || checkpoint.isEmpty()) return null
            val saved = checkpoint.clone()
            if (decode(saved) != after) return null
            val option = if (accepted) {
                if (after.size != before.size + 1 || after.subList(0, before.size) != before) return null
                val choice = after.last() as? Input.Choose ?: return null
                if (choice.interaction != send.input.interaction || choice.option < 0) return null
                choice.option
            } else {
                if (before != after) return null
                -1
            }
            val bytes = ByteArrayOutputStream()
            with(DataOutputStream(bytes)) {
                write(key(send) ?: return null)
                writeInt(before.size)
                writeInt(option)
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
            if (image.size <= key.size + 3 * Int.SIZE_BYTES) return null
            val input = DataInputStream(ByteArrayInputStream(image))
            if (!ByteArray(key.size).also(input::readFully).contentEquals(key)) return null
            val position = input.readInt()
            val option = input.readInt()
            if (position < 0 || option < -1) return null
            val checkpoint = ByteArray(input.available() - Int.SIZE_BYTES).also(input::readFully)
            if (input.readInt() != checksum(image, image.size - Int.SIZE_BYTES)) return null
            val after = decode(checkpoint) ?: return null
            if (option == -1) {
                if (after.size != position) return null
            } else if (after.size != position + 1 || after.last() != Input.Choose(send.input.interaction, option)) {
                return null
            }
            return StackSave(send, option != -1)
        }

        private fun checksum(bytes: ByteArray, length: Int = bytes.size): Int =
            CRC32().apply { update(bytes, 0, length) }.value.toInt()
    }
}
