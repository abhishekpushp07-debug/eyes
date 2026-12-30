package studio.script.compiler

import studio.script.compiler.emit.digest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path

/** The files `soundprint.py` writes for one recording, with real headers and no sound, small enough for a test. */
@Suppress("MagicNumber") // Offsets of the Ogg, Opus and WebP headers.
internal class BenchFixture(
    private val root: Path,
    private val name: String,
    private val lengthMs: Long = 14_000,
    /** From, to and side, as the tool measures them in the voice. */
    private val sides: List<Triple<Int, Int, String>> = emptyList(),
) {
    val sound = path("audio/bench", "$name-layers.ogg")
    val sheet = path("audio/bench", "$name-layers.bench.json")
    val note = path("audio/voice", "$name.ogg")
    private val pictures = LAYERS.keys.associateWith { path("img", "$name-$it.webp") }

    fun picture(layer: String): Path = pictures.getValue(layer)

    fun write(breaks: List<Long> = emptyList()): BenchFixture {
        put(sound, opus(5, lengthMs))
        put(note, opus(1, lengthMs))
        pictures.values.forEachIndexed { index, file -> put(file, webp(2000, rows() * 128, index)) }
        measure(breaks)
        return this
    }

    fun measure(breaks: List<Long> = emptyList()) {
        val layers =
            LAYERS.entries.joinToString(",") { (layer, places) ->
                val kind = layer.uppercase()
                val louder =
                    sides.filter { layer == "voice" }.joinToString(",") { (from, to, side) ->
                        """{"from":$from,"to":$to,"side":"$side"}"""
                    }
                val file = """"picture":"$name-$layer","sum":"${sum(picture(layer))}""""
                """{"kind":"$kind",$places,$file,"sides":[$louder]}"""
            }
        val facts = """"lengthMs":$lengthMs,"channels":5,"sum":"${sum(sound)}","note":"${sum(note)}""""
        put(sheet, """{$facts,"breaks":$breaks,"layers":[$layers]}""".encodeToByteArray())
    }

    private fun rows() = (lengthMs.toInt() + 39_999) / 40_000

    private fun sum(file: Path) = digest(Files.readAllBytes(file))

    private fun path(
        kind: String,
        file: String,
    ) = root.resolve("assets/$kind/e1/$file")

    companion object {
        private val LAYERS =
            mapOf(
                "voice" to """"left":0,"right":1""",
                "room" to """"left":2,"right":2""",
                "behind" to """"left":3,"right":3""",
            )

        fun put(
            file: Path,
            bytes: ByteArray,
        ) {
            Files.createDirectories(file.parent)
            Files.write(file, bytes)
        }

        /** The first page carries the header, the second the length, and between them lie [body] empty bytes. */
        fun opus(
            channels: Int,
            lengthMs: Long,
            body: Int = 0,
        ): ByteArray {
            val head = ByteArray(19).also { "OpusHead".encodeToByteArray().copyInto(it) }
            head[9] = channels.toByte()
            val last = ByteArray(body)
            return page(0, head) +
                last.asIterable().chunked(60_000).fold(ByteArray(0)) { all, part ->
                    all + page(0, part.toByteArray())
                } + page(lengthMs * 48, ByteArray(1))
        }

        private fun page(
            samples: Long,
            body: ByteArray,
        ): ByteArray {
            val lines = List(body.size / 255) { 255 } + body.size % 255
            val head = ByteBuffer.allocate(27 + lines.size).order(ByteOrder.LITTLE_ENDIAN)
            head.put("OggS".encodeToByteArray()).putLong(6, samples).put(26, lines.size.toByte())
            lines.forEachIndexed { index, line -> head.put(27 + index, line.toByte()) }
            return head.array() + body
        }

        fun webp(
            width: Int,
            height: Int,
            shade: Int = 0,
        ): ByteArray =
            ByteBuffer
                .allocate(26)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".encodeToByteArray())
                .putInt(18)
                .put("WEBPVP8L".encodeToByteArray())
                .putInt(6)
                .put(47)
                .putInt((width - 1) or ((height - 1) shl 14) or (1 shl 28))
                .put(shade.toByte())
                .array()
    }
}
