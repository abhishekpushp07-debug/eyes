package studio.script.compiler.report

import java.io.IOException
import java.nio.file.Path
import java.util.zip.GZIPInputStream
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.TitleSource
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack

// The public V1 codecs must validate the single bounded member first. Read the original payload again
// because the typed object loses unknown fields and duplicate names. Never use the re-encoded object.
private fun originalV1(bytes: ByteArray): Map<String, *> {
    val prefix = 5
    val limit = 4 * 1024 * 1024
    val payload = GZIPInputStream(bytes.inputStream(prefix, bytes.size - prefix)).use { it.readNBytes(limit + 1) }
    require(payload.size <= limit)
    return originalPackTree(payload)
}

/** Check the exact prepared output before writing. Supply binding evidence from lowering on the same input. */
internal fun PreparedTitle.releaseImageProblems(
    source: TitleSource,
    buildDir: Path,
    images: List<AssetsLedger.Image>,
    lock: String,
    bindings: Map<String, Map<Int, FileGrant>>,
    evidence: Map<String, EpisodeEvidence>,
): List<Problem> {
    val errors = compilation.problems.filter { it.severity == Severity.ERROR }
    if (errors.isNotEmpty()) return errors
    val roster = episodeRoster(source.manifest.seasons.flatMap { s -> s.episodes.map { s.id.value to it.number } })
    var title: TitlePack? = null
    val leaks = try {
        AssetsLedger.scanPackFields(files, roster, bindings, evidence) { name, bytes ->
            if (name == "title.pack") {
                val decoded = requireNotNull(TitlePack.decode(bytes).getOrNull())
                require(decoded.release && decoded.manifest == source.manifest)
                title = decoded
            } else {
                val header = requireNotNull(PackCodec.V1.decode(bytes).getOrNull()).header
                require(header.release && header.title == source.manifest.id)
            }
            originalV1(bytes)
        }
    } catch (_: IOException) {
        return listOf(Problem(ProblemCode.PACK_PRIVATE_TEXT, Severity.ERROR, "Cannot inspect release packs"))
    }
    if (leaks.isNotEmpty()) return leaks
    val packed = checkNotNull(title).assets
    val problems = mutableListOf<Problem>()
    val ok = AssetsLedger.verifyManifestRelease(
        buildDir, source.titleDir, images, assets, packed, sequenceOf(packed), lock, problems::add,
    )
    if (!ok && problems.isEmpty()) {
        problems.add(Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Cannot verify release image manifest"))
    }
    return problems
}
