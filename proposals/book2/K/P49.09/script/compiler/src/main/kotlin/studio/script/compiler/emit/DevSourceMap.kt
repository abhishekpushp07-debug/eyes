package studio.script.compiler.emit

import studio.script.compiler.incremental.InputHashes
import java.nio.ByteBuffer

/** Private side file. Instruction and application indices are zero based, lines and UTF-16 columns one based. */
internal class DevSourceMap private constructor(
    private val revision: Revision,
    private var selected: (() -> Revision?)?,
    private val lines: List<Int>,
    private val anchors: List<Anchor>,
) {
    val script = revision.script
    val bindings = script.substringBeforeLast('.') + ".bind.toml"
    fun line(instruction: Int) = if (live()) lines.getOrNull(instruction) else null
    fun anchor(application: Int) = if (live()) anchors.getOrNull(application) else null

    // A lost selection or failed read permanently retires both lookups.
    private fun live(): Boolean {
        val current = selected ?: return false
        selected = null
        if (current() !== revision) return false
        selected = current
        return true
    }

    // A span in the original binding file identifies even a text anchor without copying its contents.
    data class Anchor(val instruction: Int, val line: Int, val column: Int, val length: Int)
    data class Revision(
        val script: String,
        val generation: String,
        val packDigest: String,
        val scriptLines: Int,
        val bindingWidths: List<Int>,
        val instructions: Int,
        val applications: Int,
    )
    data class Trace(val revision: Revision, val lines: List<Int>, val anchors: List<Anchor>)

    companion object {
        const val SUFFIX = ".devmap"
        private const val MAGIC = "STUDIO-DEVMAP-"
        private const val DIGEST_SIZE = 32
        private val path = Regex("""seasons/([a-z0-9]+(?:-[a-z0-9]+)*)/e0*[1-9][0-9]*\.(?:txt|story)""")
        private val digest = Regex("[a-f0-9]{64}")

        private fun Revision.header(): ByteArray? {
            val season = path.matchEntire(script)?.groupValues?.get(1) ?: return null
            if (season == "builders" || !digest.matches(generation) || !digest.matches(packDigest)) return null
            if (scriptLines < 0 || instructions < 0 || applications < 0 || bindingWidths.any { it < 0 }) return null
            val layout = InputHashes.sha256(bindingWidths.joinToString(",").encodeToByteArray()).toHexString()
            return "${MAGIC}2\n$script\n$generation\n$packDigest\n$scriptLines\n$layout\n$instructions\n$applications\n"
                .encodeToByteArray()
        }

        private fun Revision.valid(lines: List<Int>, anchors: List<Anchor>): Boolean =
            lines.size == instructions && lines.all { it in 1..scriptLines } &&
                anchors.size == applications && anchors.all {
                    val width = bindingWidths.getOrNull(it.line - 1) ?: return@all false
                    it.instruction in lines.indices && it.column > 0 && it.length > 0 &&
                        it.column.toLong() - 1 + it.length <= width
                }

        private fun Revision.size(header: ByteArray) =
            header.size + instructions * 4L + applications * 16L + DIGEST_SIZE

        fun emit(release: Boolean, requested: Boolean = false, capture: () -> Trace): ByteArray? {
            if (release || !requested) return null
            val (revision, lines, anchors) = capture()
            val header = revision.header() ?: return null
            val size = revision.size(header)
            if (!revision.valid(lines, anchors) || size > Int.MAX_VALUE) return null
            val out = ByteBuffer.allocate(size.toInt()).put(header)
            lines.forEach(out::putInt)
            for (a in anchors) out.putInt(a.instruction).putInt(a.line).putInt(a.column).putInt(a.length)
            out.put(InputHashes.sha256(out.array().copyOf(out.position())))
            return out.array()
        }

        /** One-shot read within an already pinned, immutable revision. */
        fun read(bytes: ByteArray, expected: Revision): DevSourceMap? = read(bytes) { expected }

        /** For retained lookups, select the same immutable instance for the lifetime of one occurrence. */
        fun read(bytes: ByteArray, selected: () -> Revision?): DevSourceMap? {
            val expected = selected() ?: return null
            val header = expected.header() ?: return null
            if (bytes.size.toLong() != expected.size(header) || !bytes.copyOf(header.size).contentEquals(header)) {
                return null
            }
            val end = bytes.size - DIGEST_SIZE
            if (!InputHashes.sha256(bytes.copyOf(end)).contentEquals(bytes.copyOfRange(end, bytes.size))) return null
            val input = ByteBuffer.wrap(bytes, header.size, end - header.size)
            val lines = List(expected.instructions) { input.int }
            val anchors = List(expected.applications) { Anchor(input.int, input.int, input.int, input.int) }
            if (!expected.valid(lines, anchors)) return null
            return DevSourceMap(expected, selected, lines, anchors).takeIf { it.live() }
        }

        /** Apply to every unpacked release entry, also catching a renamed side file. */
        fun leaksIntoRelease(name: String, bytes: ByteArray): Boolean =
            name.endsWith(SUFFIX, ignoreCase = true) ||
                bytes.copyOf(MAGIC.length).contentEquals(MAGIC.encodeToByteArray())
    }
}
