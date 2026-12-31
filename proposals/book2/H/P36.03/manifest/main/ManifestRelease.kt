package studio.script.compiler.report

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.emit.AssetManifest
import java.nio.file.Path

/** Pass the original AssetManifest.collect result before collapsing pack IDs. */
internal fun AssetsLedger.verifyManifestRelease(
    buildDir: Path,
    stage: Path,
    images: List<AssetsLedger.Image>,
    manifest: AssetManifest,
    assets: Map<String, String>,
    decodedImages: Sequence<Map<String, *>>,
    expectedLock: String? = null,
    report: (Problem) -> Unit = {},
): Boolean {
    // Invalid files may already have been omitted from the measured list.
    if (manifest.problems.any { it.severity == Severity.ERROR }) return false
    val files = manifest.files
    val byPath = files.associateBy { it.path }
    if (byPath.size != files.size || images.distinctBy { it.path }.size != images.size) return false
    val depth = mutableMapOf<String, AssetsLedger.DepthHeader>()
    for (image in images) {
        val file = byPath[image.path] ?: return false
        if (file.kind != "image" || file.size != image.size || file.sha256 != image.sha256 ||
            file.facts.width != image.width || file.facts.height != image.height
        ) return false
        if (!image.depth) continue
        val companion = byPath[image.path.removeSuffix(".webp") + ".depth.webp"] ?: return false
        if (companion.kind != "depth") return false
        depth[companion.path] = AssetsLedger.DepthHeader(
            companion.facts.width, companion.facts.height, companion.sha256,
        )
    }
    return verifyRelease(
        buildDir, stage, images, byPath.mapValues { it.value.sha256 }, assets, decodedImages, expectedLock, depth,
    ) { path, finding ->
        report(Problem(ProblemCode.ASSET_INVALID, Severity.ERROR, finding.issue.name, SourceRef(path, 1)))
    }
}
