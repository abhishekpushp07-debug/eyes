package studio.script.compiler.report

import studio.script.compiler.emit.AssetFile
import java.nio.file.Path

/** Supply the complete list from one successful AssetManifest.collect before collapsing pack IDs. */
internal fun AssetsLedger.verifyManifestRelease(
    buildDir: Path,
    stage: Path,
    images: List<AssetsLedger.Image>,
    files: List<AssetFile>,
    assets: Map<String, String>,
    decodedImages: Sequence<Map<String, *>>,
    expectedLock: String? = null,
): Boolean {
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
    )
}
