package studio.script.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.script.model.Lexicons
import studio.script.model.pack.TitlePack
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPInputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/** Every text of four words or more in a title: its scripts, papers, files, old messages and tables. */
internal fun TitleFolder.lines(): Set<String> =
    buildSet {
        // The studio's own interface texts stand in every app and are no part of the story.
        val studio =
            Lexicons.defaults
                .snapshot()
                .values
                .toSet()
        gather(pack.json())
        EpisodeFile.all(this@lines).forEach { gather(it.pack.json()) }
        removeAll(studio)
    }

private fun MutableSet<String>.gather(node: JsonElement) {
    when (node) {
        is JsonArray -> node.forEach(::gather)
        is JsonObject -> node.values.forEach(::gather)
        is JsonPrimitive -> if (node.isString) node.content.lineSequence().filterTo(this) { it.isLine() }
    }
}

private fun String.isLine() = split(' ', '\u00a0', '\t').count { word -> word.any(Char::isLetterOrDigit) } >= WORDS

/**
 * Looks for lines in clear in a file, and in whatever is packed inside it: each deflated member of an archive and each gzip
 * member, wherever it begins, and again inside those. A stored member lies in the archive as it is and is seen there. A
 * member that breaks off is searched up to its break. A finding is a file and an offset, never the line.
 */
internal class ClearText(
    lines: Collection<String>,
) {
    private val scan = BundleTextScan(lines.asSequence().flatMap { setOf(it, it.escaped()) }, SHORTEST)

    fun search(
        name: String,
        bytes: ByteArray,
        depth: Int = TOP,
    ): List<BundleHit> {
        if (depth > DEEPEST) refuse("$name is packed too many times to be checked")
        val own = scan.firstHit(bytes.inputStream())
        val here = if (own == NO_HIT) emptyList() else listOf(BundleHit(name, own))
        return here + members(bytes).flatMap { (member, body) -> search("$name > ${safe(member)}", body, depth.inc()) }
    }

    /** A name can give a line away as well. */
    fun safe(name: String): String {
        val open = name.any(Char::isISOControl) || scan.firstHit(name.byteInputStream()) != NO_HIT
        return if (open) "a file whose name is a line" else name
    }

    private fun members(bytes: ByteArray): Sequence<Pair<String, ByteArray>> =
        bytes.indices
            .asSequence()
            .mapNotNull { at ->
                when {
                    bytes.has(gzip, at) -> "packed at $at" to { GZIPInputStream(bytes.from(at)) }
                    bytes.has(entry, at) -> deflated(bytes, at)
                    else -> null
                }
            }.map { (name, open) -> name to drain(name, open) }

    /** The head of one archive member: its method, then the lengths of its name and its extra field, then the name. */
    private fun deflated(
        bytes: ByteArray,
        at: Int,
    ): Pair<String, () -> InputStream>? {
        if (at + HEAD > bytes.size) return null
        val head = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val name = head.getShort(at + NAME_LENGTH).toInt() and UNSIGNED
        val body = at + HEAD + name + (head.getShort(at + EXTRA_LENGTH).toInt() and UNSIGNED)
        if (head.getShort(at + METHOD) != DEFLATED || body > bytes.size) return null
        return String(bytes, at + HEAD, name, Charsets.UTF_8) to
            { InflaterInputStream(bytes.from(body), Inflater(true)) }
    }

    /** Not a member after all, or one that breaks off: what came out of it is searched. */
    private fun drain(
        name: String,
        open: () -> InputStream,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        try {
            open().use { it.pour(out) }
        } catch (_: IOException) {
            return out.toByteArray()
        }
        if (out.size() > LARGEST) refuse("${safe(name)} is too large to be checked")
        return out.toByteArray()
    }

    private fun InputStream.pour(out: ByteArrayOutputStream) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (out.size() <= LARGEST) {
            val count = read(buffer)
            if (count < NONE) return
            out.write(buffer, NONE, count)
        }
    }

    private companion object {
        /** Four words of one letter. */
        const val SHORTEST = 7
        const val NONE = 0
        const val TOP = 0
        const val DEEPEST = 6
        const val LARGEST = 512 * 1024 * 1024
        const val UNSIGNED = 0xffff
        const val METHOD = 8
        const val NAME_LENGTH = 26
        const val EXTRA_LENGTH = 28
        const val HEAD = 30
        const val DEFLATED: Short = 8
        val gzip = "1f8b08".hexToByteArray()
        val entry = "504b0304".hexToByteArray()

        fun ByteArray.from(at: Int) = ByteArrayInputStream(this, at, size - at)

        fun ByteArray.has(
            mark: ByteArray,
            at: Int,
        ): Boolean = at + mark.size <= size && mark.indices.all { this[at + it] == mark[it] }

        fun String.escaped() = JsonPrimitive(this).toString().removeSurrounding("\"")
    }
}

/** `studioc seal-check <dir|apk> --title <compiled-title-dir>` */
internal fun sealCheckCommand(call: PanelCall): Int {
    val title = call.options(TITLE)[TITLE]
    val target = call.operands.singleOrNull()
    if (title == null || target == null) {
        call.output.appendLine("Usage: studioc seal-check <dir|apk> $TITLE <compiled-title-dir>")
        return USAGE
    }
    val lines = TitleFolder.read(call.file(title)).lines()
    if (lines.isEmpty()) refuse("This title has no lines to look for")
    val root = call.file(target)
    val files = Files.walk(root).use { paths -> paths.filter(Files::isRegularFile).sorted().toList() }
    if (files.isEmpty()) refuse("There is nothing to check")
    val text = ClearText(lines)
    val hits = files.flatMap { text.search(text.safe(root.nameOf(it)), Files.readAllBytes(it)) }
    hits.forEach { call.output.appendLine("In clear: ${it.file}, byte ${it.byteOffset}") }
    val size = "${files.size} files, ${files.sumOf(Files::size)} bytes, ${lines.size} lines looked for"
    call.output.appendLine(if (hits.isEmpty()) "No line in clear: $size" else "${hits.size} places in clear: $size")
    return if (hits.isEmpty()) SUCCESS else CONTENT_ERROR
}

private fun Path.nameOf(file: Path): String = if (this == file) "${file.fileName}" else "${relativize(file)}"

private const val TITLE = "--title"
private const val WORDS = 4
