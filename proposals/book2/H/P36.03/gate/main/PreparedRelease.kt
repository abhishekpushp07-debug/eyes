package studio.script.compiler.report

import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.PreparedTitle
import studio.script.compiler.read.TitleSource
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack

// Compiler-only V1 preflight. PackEnvelope is internal to model. Keep the public codec's
// independent content and structure checks on the very same frozen wire bytes.
private const val LIMIT = 4 * 1024 * 1024
private const val TRAILER = 8
private val v1 = "STPK".encodeToByteArray() + byteArrayOf(1, 31, -117, 8, 0, 0, 0, 0, 0, 0, -1)

internal fun inspectOriginalV1(bytes: ByteArray, verifyTyped: (ByteArray) -> Unit): Map<String, *> {
    require(bytes.size in (v1.size + TRAILER)..LIMIT)
    val wire = bytes.copyOf()
    require(v1.indices.all { wire[it] == v1[it] })
    val footer = ByteBuffer.wrap(wire, wire.size - TRAILER, TRAILER).order(ByteOrder.LITTLE_ENDIAN)
    val crc = footer.int
    val size = footer.int
    require(size in 1..LIMIT)
    val payload = ByteArray(size)
    val inflater = Inflater(true)
    try {
        inflater.setInput(wire, v1.size, wire.size - v1.size)
        var offset = 0
        while (offset < size) {
            val count = inflater.inflate(payload, offset, size - offset)
            require(count > 0)
            offset += count
        }
        if (!inflater.finished()) require(inflater.inflate(ByteArray(1)) == 0 && inflater.finished())
        require(inflater.remaining == TRAILER)
        require(CRC32().apply { update(payload) }.value.toInt() == crc)
    } catch (e: DataFormatException) {
        throw IllegalArgumentException("Invalid V1 payload", e)
    } finally {
        inflater.end()
    }
    val tree = originalPackTree(payload)
    verifyTyped(wire)
    return tree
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
    // The caller exclusively owns this generated build output for the duration of the check.
    val ledger = buildDir.resolve("assets-ledger.csv")
    return try {
        if (Files.isRegularFile(ledger, LinkOption.NOFOLLOW_LINKS)) Files.delete(ledger)
        if (!Files.notExists(ledger, LinkOption.NOFOLLOW_LINKS)) throw IOException("Invalid ledger target")
        val problems = checkImages(source, buildDir, images, lock, bindings, evidence)
        if (problems.isNotEmpty()) Files.deleteIfExists(ledger)
        problems
    } catch (_: IOException) {
        listOf(Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, "Cannot update release image ledger"))
    }
}

private fun PreparedTitle.checkImages(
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
    val leaks = AssetsLedger.scanPackFields(files, roster, bindings, evidence) { name, bytes ->
        inspectOriginalV1(bytes) { wire ->
            if (name == "title.pack") {
                val decoded = requireNotNull(TitlePack.decode(wire).getOrNull())
                require(decoded.release && decoded.manifest == source.manifest)
                title = decoded
            } else {
                val header = requireNotNull(PackCodec.V1.decode(wire).getOrNull()).header
                require(header.release && header.title == source.manifest.id)
            }
        }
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
