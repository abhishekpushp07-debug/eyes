package studio.ui.testkit.sheet

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Inflater

internal data class JourneyFrame(
    val module: String,
    val caption: String,
    val light: Path,
    val dark: Path? = null,
    val placement: Placement = Placement(),
)

/** Root is the checkout containing each module's test snapshots. The caller supplies story order. */
internal object ContactSheet {
    private const val SCREENS = 60
    private const val PAIRS = 6
    private const val MAX_HTML = 128 * 1024 * 1024
    private const val MINIMUM = 0
    private val moduleName = Regex(""":?[A-Za-z0-9_-]+(?::[A-Za-z0-9_-]+)*""")

    fun render(
        root: Path,
        frames: List<JourneyFrame>,
        census: Map<String, Int>,
    ): String {
        verify(frames, census)
        val images = Snapshots(root.toRealPath())
        return buildString {
            introduction(frames)
            for ((index, frame) in frames.withIndex()) {
                val chapter = frame.placement.chapter
                if (chapter != frames.getOrNull(index.dec())?.placement?.chapter) {
                    append("<h2 id=\"${chapter.name}\">${chapter.label}</h2>")
                }
                val mode = if (frame.placement.night) "night" else "notnight"
                val placement = frame.placement
                val first = images.read(frame.module, frame.light, mode, placement.episode, placement.captureHash)
                val pair = frame.dark
                val layout = if (pair == null) "single" else "pair"
                append("<figure class=\"$layout\">")
                val source = if (frame.placement.episode) "Episode 1" else frame.module.substringAfterLast(':')
                append("<figcaption><small>${index.inc()} · $source</small>${escape(frame.caption)}</figcaption>")
                append(first.image(if (frame.placement.night) "Dark" else "Light"))
                if (pair != null) {
                    val dark = images.read(frame.module, pair, "night")
                    require(first.profile == dark.profile)
                    append(dark.image("Dark"))
                }
                append("</figure>")
                require(length <= MAX_HTML)
            }
            totals(census)
        }
    }

    private fun verify(
        frames: List<JourneyFrame>,
        census: Map<String, Int>,
    ) {
        require(frames.size >= SCREENS && frames.count { it.dark != null } >= PAIRS)
        require(frames.all { it.module in census && validCaption(it.caption) })
        for ((module, count) in census) {
            require(moduleName.matches(module) && count >= MINIMUM)
            val selected = frames.filter { it.module == module && !it.placement.episode }
            require(count >= selected.sumOf { listOfNotNull(it.light, it.dark).size })
        }
    }

    private fun validCaption(text: String): Boolean =
        text.isNotBlank() && text.none { it.isISOControl() || it == '\u2028' || it == '\u2029' }

    private fun escape(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}

private data class Profile(
    val width: Int,
    val height: Int,
    val scale: String,
)

private data class Screenshot(
    val profile: Profile,
    val bytes: ByteArray,
) {
    fun image(theme: String): String {
        val data = Base64.getEncoder().encodeToString(bytes)
        val image = """<img loading="lazy" alt="$theme theme" src="data:image/png;base64,$data">"""
        return """<div class="phone">$image<span>$theme</span></div>"""
    }
}

private class Snapshots(
    private val root: Path,
) {
    private val paths = mutableSetOf<Path>()
    private val seen = mutableSetOf<List<Byte>>()

    fun read(
        module: String,
        file: Path,
        theme: String,
        episode: Boolean = false,
        captureHash: String? = null,
    ): Screenshot {
        val directory =
            if (episode) {
                require(module == ":app")
                root.resolve(EPISODE_FOLDER)
            } else {
                root.resolve(module.removePrefix(":").replace(':', '/')).resolve("src/test/snapshots")
            }
        val path = root.resolve(file)
        require(path.parent == directory && paths.add(path))
        require(Files.isRegularFile(path, NOFOLLOW_LINKS) && path.toRealPath() == path)
        val name = requireNotNull(NAME.matchEntire(path.fileName.toString()))
        val (width, height, mode, scale) = name.destructured
        require(mode == theme)
        val profile = Profile(width.toInt(), height.toInt(), scale)
        val size = Files.size(path)
        require(size in MIN_BYTES..MAX_BYTES)
        val bytes = ByteArray(size.toInt())
        DataInputStream(Files.newInputStream(path, NOFOLLOW_LINKS)).use { input ->
            input.readFully(bytes)
            require(input.read() == EOF)
        }
        if (episode) {
            require(MessageDigest.getInstance("SHA-256").digest(bytes).toHexString() == captureHash) {
                "Episode capture does not match the passing run"
            }
        }
        val png = SnapshotPng(profile, bytes)
        val image = png.validate()
        require(seen.add(png.digest())) { "Repeated snapshot content" }
        return Screenshot(profile, image)
    }

    private companion object {
        const val MIN_BYTES = 45L
        const val MAX_BYTES = 8_388_608L
        const val EOF = -1
        val NAME =
            Regex(
                """[A-Za-z0-9][A-Za-z0-9._-]*-w([1-9]\d{0,3})dp-h([1-9]\d{0,3})dp-(notnight|night)-(1\.\d+)\.png""",
            )
    }
}

/** The screenshot writer produces non-interlaced, 8-bit RGB or RGBA. Do not embed incidental metadata. */
private class SnapshotPng(
    private val profile: Profile,
    private val bytes: ByteArray,
) {
    private val input = ByteBuffer.wrap(bytes)
    private val clean = ByteArrayOutputStream()
    private val compressed = ByteArrayOutputStream()
    private val hash = MessageDigest.getInstance("SHA-256")
    private var stride = ZERO
    private var dataEnded = false

    fun digest(): List<Byte> = hash.digest().toList()

    fun validate(): ByteArray {
        require(input.long == SIGNATURE)
        clean.write(bytes, ZERO, SIGNATURE_SIZE)
        while (input.remaining() >= CHUNK_OVERHEAD) {
            val start = input.position()
            val length = input.int
            require(length in ZERO..(input.remaining() - TYPE_AND_CRC))
            val kind = String(bytes, input.position(), TYPE_SIZE, Charsets.US_ASCII)
            val offset = input.position() + TYPE_SIZE
            val crc = CRC32().apply { update(bytes, input.position(), length + TYPE_SIZE) }
            input.position(offset + length)
            require(crc.value.toInt() == input.int)
            if (critical(kind, offset, length)) clean.write(bytes, start, length + CHUNK_OVERHEAD)
            if (kind == "IEND") {
                require(!input.hasRemaining())
                validateRows()
                return clean.toByteArray()
            }
        }
        throw IllegalArgumentException("Missing PNG end")
    }

    private fun critical(
        kind: String,
        offset: Int,
        length: Int,
    ): Boolean {
        require(stride != ZERO || kind == "IHDR")
        when (kind) {
            "IHDR" -> {
                header(offset, length)
            }

            "IDAT" -> {
                require(!dataEnded)
                compressed.write(bytes, offset, length)
            }

            "IEND" -> {
                require(length == ZERO && compressed.size() > ZERO)
            }

            else -> {
                require(kind in METADATA)
                dataEnded = compressed.size() > ZERO
                return false
            }
        }
        return true
    }

    private fun header(
        offset: Int,
        length: Int,
    ) {
        require(stride == ZERO && length == HEADER_BYTES)
        val header = ByteBuffer.wrap(bytes, offset, length)
        require(header.int == profile.width && header.int == profile.height)
        require(profile.width.toLong() * profile.height <= MAX_PIXELS)
        require(header.get().toInt() == SAMPLE_BITS)
        val channels =
            when (header.get().toInt()) {
                RGB -> THREE
                RGBA -> FOUR
                else -> throw IllegalArgumentException("Unsupported screenshot colour type")
            }
        while (header.hasRemaining()) require(header.get().toInt() == ZERO)
        stride = (channels * profile.width).inc()
        hash.update(bytes, offset, length)
    }

    private fun validateRows() {
        val inflater = Inflater()
        try {
            inflater.setInput(compressed.toByteArray())
            val row = ByteArray(stride)
            repeat(profile.height) {
                var cursor = ZERO
                while (cursor < stride) {
                    val count = inflater.inflate(row, cursor, stride - cursor)
                    require(count > ZERO)
                    cursor += count
                }
                require(row.first().toInt() in ZERO..MAX_FILTER)
                hash.update(row)
            }
            require(inflater.inflate(row) == ZERO && inflater.finished() && inflater.remaining == ZERO)
        } catch (bad: DataFormatException) {
            throw IllegalArgumentException("Invalid PNG data", bad)
        } finally {
            inflater.end()
        }
    }

    private companion object {
        const val SIGNATURE = -8552249625308161526L
        const val SIGNATURE_SIZE = 8
        const val TYPE_SIZE = 4
        const val TYPE_AND_CRC = 8
        const val CHUNK_OVERHEAD = 12
        const val HEADER_BYTES = 13
        const val MAX_PIXELS = 4_194_304L
        const val SAMPLE_BITS = 8
        const val MAX_FILTER = 4
        const val RGB = 2
        const val RGBA = 6
        const val THREE = 3
        const val FOUR = 4
        const val ZERO = 0
        val METADATA = setOf("sRGB", "pHYs", "gAMA", "cHRM", "iCCP", "tEXt", "iTXt", "zTXt", "tIME", "eXIf")
    }
}
