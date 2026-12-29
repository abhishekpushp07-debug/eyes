package studio.script.compiler.assets

import java.nio.ByteBuffer

private const val NAME_BYTES = 4
private const val LONG_SIZE = 1L
private const val TO_THE_END = 0L
private const val ONE = 1

/** An MP4 file is boxes inside boxes. Nobody can read past the end of [body]. */
internal class Mp4Box(
    val name: String,
    val body: ByteBuffer,
)

/** The boxes from here to the end. Each is held inside its parent, and each is longer than nothing, so this ends. */
internal fun ByteBuffer.boxes(): Sequence<Mp4Box> {
    val parent = slice()
    return generateSequence { if (parent.hasRemaining()) parent.box() else null }
}

/** Null when there is none. Two of a kind are refused, because players would not agree which one counts. */
internal fun ByteBuffer.find(name: String): ByteBuffer? {
    val found = boxes().filter { it.name == name }.toList()
    require(found.size <= ONE) { "It has a second $name box" }
    return found.firstOrNull()?.body
}

internal fun ByteBuffer.only(name: String): ByteBuffer = requireNotNull(find(name)) { "It has no $name box" }

/** Numbers in a film have no sign. */
internal fun ByteBuffer.count(): Long = int.toUInt().toLong()

private fun ByteBuffer.box(): Mp4Box {
    val start = position()
    val short = count()
    val name = ByteArray(NAME_BYTES).also(::get).toString(Charsets.ISO_8859_1)
    val room = (limit() - start).toLong()
    val size =
        when (short) {
            LONG_SIZE -> long
            TO_THE_END -> room
            else -> short
        }
    val head = position() - start
    require(size in head..room) { "A box is larger than what holds it" }
    val body = slice(position(), size.toInt() - head)
    position(start + size.toInt())
    return Mp4Box(name, body)
}
