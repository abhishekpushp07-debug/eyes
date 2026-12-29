package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.SoundsBinding
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.model.StatusIndicator
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.io.path.invariantSeparatorsPathString

public data class AssetFile(
    val path: String,
    val kind: String,
    val size: Long,
    val sha256: String,
    val facts: AssetFacts,
) {
    public val id: String get() = path.substringAfterLast('/').substringBeforeLast('.')

    public fun matches(name: String): Boolean = name == id || name == path || name == path.substringAfterLast('/')
}

public data class AssetManifest(
    val files: List<AssetFile>,
    val missing: Set<String>,
    val problems: List<Problem>,
) {
    public val overLimit: Int get() =
        problems
            .filter { it.code == ProblemCode.ASSET_TOO_LARGE }
            .distinctBy { it.ref }
            .size

    public companion object {
        public fun collect(source: TitleSource): AssetManifest {
            val problems = mutableListOf<Problem>()
            val refs = references(source, problems)
            val dir = source.titleDir
            val files = collectFiles(dir, problems)
            val missing = refs.filterTo(sortedSetOf()) { name -> files.none { it.matches(name) } }
            missing.forEach { problems.add(Problem(ProblemCode.ASSET_MISSING, Severity.WARNING, "Missing asset: $it")) }
            val hashes = mutableSetOf<String>()
            for (file in files) {
                val ref = SourceRef(file.path, FIRST)
                if (refs.none(file::matches)) {
                    problems.add(Problem(ProblemCode.ASSET_UNUSED, Severity.WARNING, "Unused asset", ref))
                }
                if (!hashes.add(file.sha256)) {
                    problems.add(Problem(ProblemCode.ASSET_DUPLICATE, Severity.WARNING, "Duplicate asset", ref))
                }
                limits(file, files, problems)
            }
            val budget = AVERAGE * source.manifest.seasons.sumOf { it.episodes.size }
            if (budget > ZERO &&
                files.sumOf { it.size } > budget
            ) {
                problems.add(
                    Problem(
                        ProblemCode.ASSET_TOO_LARGE,
                        Severity.ERROR,
                        "Media ${files.sumOf { it.size }} bytes exceeds $budget bytes",
                    ),
                )
            }
            return AssetManifest(files, missing, problems)
        }
    }
}

private fun collectFiles(
    dir: Path,
    problems: MutableList<Problem>,
): List<AssetFile> {
    val entries = TitleWalker.files(dir).filter { it.startsWith(dir.resolve("assets")) }
    val (sidecars, assets) = entries.partition { it.fileName.toString().endsWith(".peaks.json") }
    val pending = sidecars.toMutableSet()
    val files =
        assets.mapNotNull { file ->
            val path = dir.relativize(file).invariantSeparatorsPathString
            val asset = readAsset(file, path, problems) ?: return@mapNotNull null
            if (asset.kind != "voice") return@mapNotNull asset
            val sidecar = file.resolveSibling(file.fileName.toString().removeSuffix(".ogg") + ".peaks.json")
            if (!pending.remove(sidecar)) return@mapNotNull asset
            attachWaveform(asset, sidecar, problems)
        }
    for (unused in pending) {
        val ref = SourceRef(dir.relativize(unused).invariantSeparatorsPathString, FIRST)
        problems.add(Problem(ProblemCode.ASSET_UNUSED, Severity.WARNING, "No matching voice clip", ref))
    }
    return files
}

private fun references(
    source: TitleSource,
    problems: MutableList<Problem>,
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
            if (file.link.key == "image") add(file.link.value)
        }
        val stages = mutableListOf<BindingBlock>()
        for (path in source.bindings) {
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

private fun assetKind(path: String): String =
    when {
        path.endsWith(".depth.webp") -> "depth"
        path.endsWith(".webp") -> "image"
        path.endsWith(".mp4") -> "clip"
        path.startsWith("assets/place/") -> "place"
        path.startsWith("assets/bench/") -> "bench"
        path.endsWith(".glb") -> "model"
        path.endsWith(".toml") -> "document"
        path.contains("/cue/") -> "cue"
        else -> "voice"
    }

private fun byteLimit(
    kind: String,
    path: String,
): Long =
    when (kind) {
        "image" -> PHOTO_BYTES
        "cue" -> CUE_BYTES
        "model" -> MODEL_BYTES
        "place" -> PLACE_BYTES
        "clip" -> if (path.endsWith(".large.mp4")) LARGE_CLIP_BYTES else CLIP_BYTES
        else -> MAX_BYTES
    }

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
        if (size > MAX_BYTES) return null
        val bytes = Files.readAllBytes(file)
        AssetFile(path, kind, size, digest(bytes), AssetHeaders.inspect(kind, bytes))
    } catch (_: IOException) {
        problems.add(invalid(ref))
        null
    } catch (_: RuntimeException) {
        problems.add(invalid(ref))
        null
    }
}

private fun invalid(ref: SourceRef) =
    Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Unreadable asset or invalid media header", ref)

private fun limits(
    file: AssetFile,
    files: List<AssetFile>,
    problems: MutableList<Problem>,
) {
    val f = file.facts
    val ref = SourceRef(file.path, FIRST)
    val side = maxOf(f.width, f.height).toLong()
    if (side > SIDE) problems.add(tooLarge(ref, side, SIDE, "pixels"))
    if (file.kind == "model" && f.triangles > TRIANGLES) {
        problems.add(tooLarge(ref, f.triangles.toLong(), TRIANGLES, "triangles"))
    }
    if (file.kind == "voice" || file.kind == "bench") soundProblem(file, ref)?.let(problems::add)
    if (file.kind == "depth") {
        val image = files.find { it.path == file.path.removeSuffix(".depth.webp") + ".webp" }?.facts
        if (image?.width != f.width * HALF || image.height != f.height * HALF) problems.add(invalid(ref))
    }
}

/** A voice is mono. A bench may keep its layers in step as channels of one file, so its rate counts per channel. */
private fun soundProblem(
    file: AssetFile,
    ref: SourceRef,
): Problem? {
    val f = file.facts
    val limit = RATE * f.channels
    return when {
        f.durationMs <= ZERO || (file.kind == "voice" && f.channels != MONO) -> invalid(ref)
        file.size * BITS > f.durationMs * limit -> tooLarge(ref, file.size * BITS / f.durationMs, limit, "kbps")
        else -> null
    }
}

private fun tooLarge(
    ref: SourceRef,
    n: Long,
    limit: Long,
    unit: String,
) = Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, "$n $unit exceeds $limit $unit", ref)

internal fun digest(bytes: ByteArray): String =
    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

private const val ZERO = 0
private const val FIRST = 1
private const val MONO = 1
private const val BITS = 8
private const val HALF = 2
private const val RATE = 48L
private const val SIDE = 2048L
private const val TRIANGLES = 20_000L
private const val PHOTO_BYTES = 450L * 1024
private const val CUE_BYTES = 120L * 1024
private const val MODEL_BYTES = 1024L * 1024
private const val PLACE_BYTES = 3 * MODEL_BYTES
private const val CLIP_BYTES = 8 * MODEL_BYTES
private const val LARGE_CLIP_BYTES = 24 * MODEL_BYTES
private const val AVERAGE = 8 * MODEL_BYTES
private const val MAX_BYTES = 64 * MODEL_BYTES
