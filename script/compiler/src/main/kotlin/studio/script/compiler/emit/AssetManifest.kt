package studio.script.compiler.emit

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.NamedAsset
import studio.script.compiler.bind.SoundsBinding
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.assets
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.read.TomlSource
import studio.script.model.StatusIndicator
import studio.script.model.story.BenchRows
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

public data class AssetFile(
    val path: String,
    val kind: String,
    val size: Long,
    val sha256: String,
    val facts: AssetFacts,
) {
    /** The large size of a film. It is never installed with the game. */
    internal val large: Boolean get() = kind == "clip" && path.endsWith(".large.mp4")

    public val id: String get() = path.substringAfterLast('/').substringBeforeLast('.')

    public fun matches(name: String): Boolean = name == id || name == path || name == path.substringAfterLast('/')

    /** Whoever names a clip or a place also uses the file for large screens and the views from it. */
    internal fun serves(name: String): Boolean =
        matches(name) || (kind == "clip" && id == name + LARGE) || (kind == "view" && id.startsWith("$name-"))
}

public data class AssetManifest(
    val files: List<AssetFile>,
    val missing: Set<String>,
    val problems: List<Problem>,
) {
    /** What goes into the title. The large size of a film does not: no road brings it to a phone. */
    internal val installed: List<AssetFile> get() = files.filterNot { it.isLarge() }

    public val overLimit: Int get() =
        problems
            .filter { it.code == ProblemCode.ASSET_TOO_LARGE }
            .distinctBy { it.ref }
            .size

    public companion object {
        public fun collect(source: TitleSource): AssetManifest = collect(source, StoryTables.all)

        internal fun collect(
            source: TitleSource,
            tables: StoryTables,
        ): AssetManifest {
            val problems = mutableListOf<Problem>()
            val named = named(source, tables)
            val plain = references(source, problems)
            val refs = plain + named.map { it.id }
            val dir = source.titleDir
            val files = collectFiles(dir, problems)
            val missing = plain.filterTo(sortedSetOf()) { name -> files.none { it.matches(name) } }
            named.filter { files.of(it) == null }.mapTo(missing) { it.id }
            val alone = files.filter(AssetFile::isLarge).associateBy { it.id.removeSuffix(LARGE) } - files.map { it.id }
            for (name in missing + alone.keys) problems.add(absent(name, alone[name]))
            val hashes = mutableSetOf<String>()
            for (file in files) {
                val ref = SourceRef(file.path, FIRST)
                if (refs.none(file::serves)) {
                    problems.add(Problem(ProblemCode.ASSET_UNUSED, Severity.WARNING, unused(file), ref))
                }
                if (!hashes.add(file.sha256)) {
                    problems.add(Problem(ProblemCode.ASSET_DUPLICATE, Severity.WARNING, "Duplicate asset", ref))
                }
                fileLimits(file, files, problems)
            }
            problems.addAll(mediaLimits(source, files) + strays(dir))
            return AssetManifest(files, missing, problems)
        }
    }
}

private fun strays(dir: Path): List<Problem> =
    TitleWalker.strays(dir).map { file ->
        val home = homes[file.extension.lowercase()]?.let { "Such a file lies at $it" } ?: "docs/assets.md has the list"
        val message = "Nothing in the game can find this file: its folder, name or ending is wrong. $home"
        val ref = SourceRef(dir.relativize(file).invariantSeparatorsPathString, FIRST)
        Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, message, ref)
    }

private val homes =
    mapOf(
        "webp" to "assets/img/e<N>/<name>.webp",
        "ogg" to "assets/audio/voice/e<N>/<name>.ogg",
        "mp4" to "assets/clip/e<N>/<name>.mp4",
        "glb" to "assets/model/<name>.glb or assets/place/<name>.glb",
        "toml" to "book/<name>.toml",
    )

private const val LARGE = ".large"

private fun AssetFile.isLarge() = kind == "clip" && id.endsWith(LARGE)

/** A film with nothing but its [large] size is missing on every phone. The name of what is missing comes last. */
private fun absent(
    name: String,
    large: AssetFile?,
): Problem {
    val only = if (large == null) "" else "Only the large film is here, and that one is never installed. "
    val ref = large?.let { SourceRef(it.path, FIRST) }
    return Problem(ProblemCode.ASSET_MISSING, Severity.WARNING, "${only}Missing asset: $name", ref)
}

private fun unused(file: AssetFile): String {
    val size = "Unused asset, ${-(-file.size).floorDiv(KB)} KB"
    return if (file.kind == "bench") "$size: no [[bench]] opens this recording" else size
}

private fun collectFiles(
    dir: Path,
    problems: MutableList<Problem>,
): List<AssetFile> {
    val assetDir = dir.resolve("assets")
    val entries =
        TitleWalker.files(dir).filter { it.startsWith(assetDir) && !it.toString().endsWith(Missing.RECORD_FILE) }
    val (sidecars, assets) = entries.partition { it.extension == "json" }
    val pending = sidecars.toMutableSet()
    val files =
        assets.mapNotNull { file ->
            val path = dir.relativize(file).invariantSeparatorsPathString
            val asset = readAsset(file, path, problems) ?: return@mapNotNull null
            val ending = beside[asset.kind] ?: return@mapNotNull asset
            val sidecar = file.resolveSibling(file.nameWithoutExtension + ending)
            if (!pending.remove(sidecar) || asset.kind != "voice") return@mapNotNull asset
            attachWaveform(asset, sidecar, problems)
        }
    for (unused in pending) {
        val ref = SourceRef(dir.relativize(unused).invariantSeparatorsPathString, FIRST)
        val owner = if (ref.file.endsWith(".peaks.json")) "voice clip" else "asset"
        problems.add(Problem(ProblemCode.ASSET_UNUSED, Severity.WARNING, "No matching $owner", ref))
    }
    placeLimits(dir, entries.filter { it.parent == dir.resolve("assets/place") }, problems)
    return files
}

/** What only the compiler reads beside a file of each kind. It never enters the pack. */
private val beside = mapOf("voice" to ".peaks.json", "bench" to ".bench.json", "place" to ".json")

internal fun references(
    source: TitleSource,
    problems: MutableList<Problem>,
    bindings: List<Path> = source.bindings,
    opens: (FileEntry) -> Boolean = { true },
): Set<String> =
    buildSet {
        val title = source.manifest
        val phone = title.phone
        listOfNotNull(
            title.cover,
            title.banner,
            phone.wallpaper,
            phone.lockWallpaper,
            phone.soundSet,
            phone.hapticSet,
        ).mapTo(this) {
            it.value
        }
        source.cast.contacts.mapNotNullTo(this) { it.avatar?.value }
        phone.indicators.filterNot { it.icon == StatusIndicator.microphone }.mapTo(this) { it.icon.value }
        title.apps.mapNotNullTo(this) { it.icon?.value }
        val directory = source.fileDeclarations()
        problems.addAll(directory.problemsOrEmpty())
        for (file in directory.getOrNull()?.files.orEmpty()) {
            if (file.link.key == "image" && opens(file)) add(file.link.value)
        }
        val stages = mutableListOf<BindingBlock>()
        for (path in bindings) {
            val result = BindingFile.read(path)
            problems.addAll(result.problemsOrEmpty())
            val file = result.getOrNull() ?: continue
            file.blocks("art").forEach {
                addAll(it.strings("assets"))
                it["depth"]?.let(::add)
            }
            file.blocks("model").forEach { model ->
                model["asset"]?.let(::add)
                model.children("stills").mapNotNullTo(this) { it["asset"] }
            }
            file.blocks("pin").forEach { addAll(listOfNotNull(it["card"], it["model"])) }
            stages.addAll(file.blocks("stage"))
        }
        addAll(SoundsBinding.titleFiles(source.titleDir, stages, problems))
    }

/** What the story tables name, in the episodes and in the files of the whole title. Their faults are reported where they are read. */
internal fun named(
    source: TitleSource,
    tables: StoryTables,
    bindings: List<Path> = source.bindings,
): List<NamedAsset> {
    val episodes =
        bindings
            .mapNotNull {
                BindingFile
                    .read(
                        it,
                        tables,
                    ).getOrNull()
            }.flatMap { it.assets() }
    val books =
        tables.title.flatMap { table ->
            val path = source.book[table.table.name]
            val toml = path?.let { TomlSource.read(it).getOrNull() }
            toml?.let { table.assets(path.name, it) }.orEmpty()
        }
    val benches = BenchFiles(source.titleDir)
    // Another table may play the plain note. Only a [[bench]] opens its layers.
    val behind =
        episodes.filter { it.table == BenchRows.TABLE.name && it.kind == "voice" }.flatMap { note ->
            val files =
                AssetId
                    .of(note.id)
                    .getOrNull()
                    ?.let(benches::behind)
                    .orEmpty()
            files.map { (id, kind) -> NamedAsset(id.value, kind, note.ref, note.table) }
        }
    return episodes + books + behind
}

/** The file that was asked for. A picture of the same name is none, but an answer that counts frames may mean a recording. */
internal fun List<AssetFile>.of(named: NamedAsset): AssetFile? {
    val files = filter { it.matches(named.id) }
    return files.find { it.kind == named.kind } ?: files.find { named.answer && it.kind == "voice" }
}

/** Folder, ending and kind. The first line that fits wins. Each road of TitleWalker below assets/ has its line. */
private val kinds =
    listOf(
        Triple("img", ".depth.webp", "depth"),
        Triple("img", ".webp", "image"),
        Triple("audio/voice", ".ogg", "voice"),
        Triple("audio/cue", ".ogg", "cue"),
        Triple("audio/bench", ".ogg", "bench"),
        Triple("model", ".glb", "model"),
        Triple("doc", ".toml", "document"),
        Triple("clip", ".mp4", "clip"),
        Triple("place", ".glb", "place"),
        Triple("place", ".webp", "view"),
    )

private fun assetKind(path: String): String =
    kinds.first { (folder, ending) -> path.startsWith("assets/$folder/") && path.endsWith(ending) }.third

private fun readAsset(
    file: Path,
    path: String,
    problems: MutableList<Problem>,
): AssetFile? {
    val kind = assetKind(path)
    val ref = SourceRef(path, FIRST)
    return try {
        val size = Files.size(file)
        val limit = byteLimit(kind, path)
        if (size > limit) problems.add(tooLarge(ref, size, limit, "bytes"))
        if (size > MAX_ASSET_BYTES) return null
        val bytes = Files.readAllBytes(file)
        AssetFile(path, kind, size, digest(bytes), AssetHeaders.inspect(kind, bytes))
    } catch (_: IOException) {
        problems.add(invalidMedia(ref))
        null
    } catch (_: RuntimeException) {
        problems.add(invalidMedia(ref))
        null
    }
}

internal fun digest(bytes: ByteArray): String =
    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

private const val FIRST = 1
private const val KB = 1024L
