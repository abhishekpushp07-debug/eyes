package studio.script.cli

import studio.engine.query.InteractionView
import studio.engine.query.OptionView
import studio.engine.query.Selectors
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import java.io.PrintStream
import java.io.UncheckedIOException
import java.lang.reflect.Modifier
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** A file name is also an input. Never print a matching name, a search term or a parser exception. */
internal fun scanBundle(
    arguments: List<String>,
    root: Path,
    output: PrintStream,
): Int {
    val name = arguments.drop(COMMAND_WORDS).singleOrNull()
    if (name.isNullOrBlank() || name.startsWith("--")) {
        output.appendLine("Usage: studioc scan-bundle <file>")
        return USAGE
    }
    return try {
        inspectArchive(name, root, output)
    } catch (_: IllegalArgumentException) {
        output.appendLine("Cannot verify private inputs or archive")
        CONTENT_ERROR
    } catch (_: UncheckedIOException) {
        output.appendLine("Cannot read private scan sources")
        CONTENT_ERROR
    }
}

private fun inspectArchive(
    name: String,
    root: Path,
    output: PrintStream,
): Int {
    val file = root.resolve(name).toFile()
    val scan = BundleTextScan(privateLines(root))
    val raw = scan.inspect(file)
    raw.forEach { output.appendLine("Entry ${it.file} byte ${it.byteOffset}") }
    val packs = ZipFile(file).use { scan.payloads(it) }
    packs.forEach { output.appendLine("Pack ${it.file} decoded byte ${it.byteOffset}") }
    val safe = selectorBoundary()
    if (!safe) output.appendLine("Option selector exposes private answer metadata")
    return if (raw.isEmpty() && packs.isEmpty() && safe) {
        output.appendLine("Bundle passed private text and option checks")
        SUCCESS
    } else {
        CONTENT_ERROR
    }
}

/** Decode the actual STPK envelope, including a pack stored without the conventional suffix. */
private fun BundleTextScan.payloads(zip: ZipFile): List<BundleHit> =
    buildList {
        require(zip.size() > NONE)
        zip.entries().asSequence().forEachIndexed { index, entry ->
            if (entry.isDirectory) return@forEachIndexed
            val bytes = zip.readPack(entry) ?: return@forEachIndexed
            val offset = firstHit(bytes.inputStream())
            if (offset != NO_HIT) {
                val path = entry.name
                val safe =
                    if (path.any { it.isISOControl() } ||
                        firstHit(path.byteInputStream()) != NO_HIT
                    ) {
                        "entry-$index"
                    } else {
                        path
                    }
                add(BundleHit(safe, offset))
            }
        }
    }

private fun ZipFile.readPack(entry: ZipEntry): ByteArray? =
    getInputStream(entry).use { stream ->
        val prefix = stream.readNBytes(MAGIC.size)
        if (!prefix.contentEquals(MAGIC) && !entry.name.endsWith(".pack")) return null
        require(entry.size in MAGIC.size..PACK_LIMIT)
        val bytes = prefix + stream.readNBytes(PACK_LIMIT + ONE - prefix.size)
        require(bytes.size <= PACK_LIMIT)
        val title = TitlePack.decode(bytes).getOrNull()
        if (title != null) return CanonicalJson.encode(TitlePack.serializer(), title)
        val episode = requireNotNull(PackCodec.V1.decode(bytes).getOrNull())
        CanonicalJson.encode(EpisodePack.serializer(), episode)
    }

/** Results are encoded for the VM. Only the projected label, ordinal and prior attempts reach a player. */
internal fun selectorBoundary(option: Class<*> = OptionView::class.java): Boolean {
    val properties =
        option.declaredFields
            .filterNot { Modifier.isStatic(it.modifiers) }
            .map { it.name }
            .toSet()
    if (properties != setOf("index", "label", "tried")) return false
    val published =
        listOf(option, InteractionView::class.java, Selectors::class.java, Selectors.ProofChoice::class.java)
    return published.none { type ->
        type.declaredMethods.filter { Modifier.isPublic(it.modifiers) }.any {
            sensitive.containsMatchIn(it.genericReturnType.typeName) || resultGetter.matches(it.name)
        }
    }
}

private val sensitive = Regex("""\b(?:ChoiceResult|OptionDef|InteractionDef|EpisodePack)\b""")
private val resultGetter = Regex("""(?:get|is)(?:Right|Correct|Winner|Answer|Result|Solution)""")
private val MAGIC = "STPK".encodeToByteArray()
private const val PACK_LIMIT = 4 * 1024 * 1024
private const val NONE = 0
private const val ONE = 1
private const val COMMAND_WORDS = 1
