package studio.script.compiler.emit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.script.compiler.assets.FilmReading
import studio.script.compiler.assets.readFilm
import studio.script.model.ir.VoicePeaks
import java.nio.ByteBuffer
import java.nio.ByteOrder

@OptIn(ExperimentalVersionOverloading::class)
@Suppress("LongParameterList")
public data class AssetFacts(
    val width: Int = 0,
    val height: Int = 0,
    val alpha: Boolean = false,
    val durationMs: Long = 0,
    val channels: Int = 0,
    val triangles: Int = 0,
    @IntroducedAt("1.1")
    val waveform: VoicePeaks? = null,
)

@Suppress("MagicNumber") // Offsets, bit masks and clocks from the RIFF, Opus, MP4 and glTF wire formats.
internal object AssetHeaders {
    fun inspect(
        kind: String,
        bytes: ByteArray,
    ): AssetFacts {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return when (kind) {
            "image", "depth", "view" -> webp(buffer)
            "voice", "cue", "bench" -> ogg(buffer)
            "model", "place" -> model(buffer)
            "clip" -> clip(buffer)
            else -> AssetFacts()
        }
    }

    private fun ByteBuffer.tag(
        start: Int,
        size: Int = 4,
    ) = String(array(), start, size, Charsets.US_ASCII)

    private fun ByteBuffer.byte(at: Int) = get(at).toInt() and 255

    private fun ByteBuffer.word(at: Int) = getShort(at).toInt() and 65535

    private fun ByteBuffer.triple(at: Int) = word(at) + (byte(at + 2) shl 16)

    private fun webp(b: ByteBuffer): AssetFacts {
        require(b.tag(0) == "RIFF" && b.tag(8) == "WEBP")
        return when (b.tag(12)) {
            "VP8X" -> {
                AssetFacts(b.triple(24) + 1, b.triple(27) + 1, b.byte(20) and 16 != 0, moves(b))
            }

            "VP8L" -> {
                require(b.byte(20) == 47)
                val bits = b.getInt(21)
                AssetFacts((bits and 16383) + 1, ((bits ushr 14) and 16383) + 1, bits and (1 shl 28) != 0)
            }

            "VP8 " -> {
                require(b.triple(23) == 0x2a019d)
                AssetFacts(b.word(26) and 16383, b.word(28) and 16383)
            }

            else -> {
                throw IllegalArgumentException("Unknown WebP chunk")
            }
        }.also { require(it.width > 0 && it.height > 0) }
    }

    /** How long its frames stand, all together, read as `LoopMetadata` of the chat does it. A photo lasts nothing. */
    private fun moves(b: ByteBuffer): Long {
        var total = 0L
        var animated = false
        var at = 12
        while (at <= b.limit() - 8) {
            val length = b.getInt(at + 4)
            if (length !in 0..b.limit() - at - 8) return 0
            when (b.tag(at)) {
                "ANIM" -> animated = true
                "ANMF" -> if (length >= 16) total += b.triple(at + 20)
            }
            at += 8 + length + (length and 1)
        }
        return if (animated && at == b.limit()) total else 0
    }

    private fun ogg(b: ByteBuffer): AssetFacts {
        var start = 0
        var last = 0L
        val first = 27 + b.byte(26)
        require(b.tag(first, 8) == "OpusHead")
        val skip = b.word(first + 10)
        val channels = b.byte(first + 9)
        while (start < b.limit()) {
            require(b.tag(start) == "OggS")
            last = b.getLong(start + 6)
            val pages = b.byte(start + 26)
            start += 27
            start += pages + (0 until pages).sumOf { b.byte(start + it) }
        }
        require(start == b.limit() && last > skip && channels > 0)
        return AssetFacts(durationMs = (last - skip) / 48, channels = channels)
    }

    /** Walk the outer MP4 boxes. A cut file or one without its index never ships. */
    private fun clip(b: ByteBuffer): AssetFacts {
        b.order(ByteOrder.BIG_ENDIAN)
        require(b.tag(4) == "ftyp")
        val boxes = mutableSetOf<String>()
        var next = 0L
        while (next < b.limit()) {
            val start = next.toInt()
            boxes.add(b.tag(start + 4))
            val size =
                when (val short = b.getInt(start)) {
                    0 -> b.limit() - next
                    1 -> b.getLong(start + 8)
                    else -> short.toUInt().toLong()
                }
            require(size >= 8)
            next += size
        }
        require(next == b.limit().toLong() && boxes.containsAll(setOf("moov", "mdat")))
        val (picture, time, sound) = (readFilm(b.array()) as? FilmReading.Film)?.header ?: return AssetFacts()
        return AssetFacts(picture.width, picture.height, false, (time.seconds * 1000).toLong(), if (sound) 1 else 0)
    }

    private fun model(b: ByteBuffer): AssetFacts {
        require(b.tag(0) == "glTF" && b.getInt(4) == 2 && b.getInt(8) == b.limit() && b.tag(16) == "JSON")
        val root = Json.parseToJsonElement(String(b.array(), 20, b.getInt(12), Charsets.UTF_8)).jsonObject
        val counts =
            root.getValue("accessors").jsonArray.map {
                it.jsonObject
                    .getValue("count")
                    .jsonPrimitive.int
            }
        val meshes = root.getValue("meshes").jsonArray
        return AssetFacts(
            triangles =
                meshes
                    .sumOf { mesh ->
                        mesh.jsonObject
                            .getValue("primitives")
                            .jsonArray
                            .sumOf { triangles(it, counts).toLong() }
                    }.let(Math::toIntExact),
        )
    }

    private fun triangles(
        element: JsonElement,
        counts: List<Int>,
    ): Int {
        val p = element.jsonObject
        val accessor = p["indices"] ?: p.getValue("attributes").jsonObject.getValue("POSITION")
        val vertices = counts[accessor.jsonPrimitive.int]
        require(vertices >= 0)
        return when (p["mode"]?.jsonPrimitive?.int ?: 4) {
            4 -> vertices / 3
            5, 6 -> (vertices - 2).coerceAtLeast(0)
            else -> 0
        }
    }
}
