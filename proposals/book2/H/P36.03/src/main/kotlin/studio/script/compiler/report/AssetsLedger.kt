package studio.script.compiler.report

import studio.script.compiler.assets.Provenance
import java.nio.file.Files
import java.nio.file.Path

internal object AssetsLedger {
    data class Image(
        val path: String,
        val usage: String,
        val size: Long,
        val width: Int,
        val height: Int,
        val sha256: String,
        val alt: Boolean,
        val regions: Boolean,
        val depth: Boolean,
    )

    data class DepthHeader(val width: Int, val height: Int, val sha256: String)

    // JsonObject and JsonArray expose Map and List. Walk the decoded tree without recursing on pack depth.
    internal fun decodedKeys(roots: Sequence<Map<String, *>>) = sequence {
        val stack = ArrayDeque<Iterator<*>>()
        stack.addLast(roots.iterator())
        while (stack.isNotEmpty()) {
            val cursor = stack.last()
            if (!cursor.hasNext()) {
                stack.removeLast()
                continue
            }
            when (val item = cursor.next()) {
                is Map<*, *> -> {
                    for (key in item.keys) yield(requireNotNull(key as? String))
                    stack.addLast(item.values.iterator())
                }
                is List<*> -> stack.addLast(item.iterator())
            }
        }
    }

    // At the release boundary, join by path before the pack collapses matching asset IDs.
    fun verifyRelease(
        buildDir: Path,
        stage: Path,
        images: List<Image>,
        manifest: Map<String, String>,
        assets: Map<String, String>,
        decodedImages: Sequence<Map<String, *>>,
        expectedLock: String? = null,
        depthHeaders: Map<String, DepthHeader> = emptyMap(),
        report: (String, Provenance.Finding) -> Unit = { _, _ -> },
    ): Boolean {
        // Match intake and the preview column before accepting or reporting an impossible image.
        if (images.any { it.size !in 1L..450_000L || it.width !in 1..2048 || it.height !in 1..2048 }) return false
        if (images.any { !Provenance.isImagePath(it.path) }) return false
        val keys = decodedKeys(decodedImages).iterator()
        if (images.isNotEmpty() && !keys.hasNext()) return false
        if (Provenance.forbiddenKey(keys.asSequence())) return false
        val findings = try {
            writeFromIntake(buildDir, stage, images, true, expectedLock)
        } catch (_: java.nio.file.NoSuchFileException) {
            return false
        }
        findings.forEach { (path, finding) -> report(path, finding) }
        if (findings.isNotEmpty()) return false
        // Classify by format before checking the canonical intake directory and episode.
        val indexed = manifest.filterKeys { it.endsWith(".webp", ignoreCase = true) }
        if (indexed.size != images.size + depthHeaders.size) return false
        if (images.count { it.depth } != depthHeaders.size) return false
        for (image in images) {
            if (indexed[image.path] != image.sha256) return false
            if (!image.depth) continue
            val path = image.path.removeSuffix(".webp") + ".depth.webp"
            val header = depthHeaders[path] ?: return false
            if (header.width * 2L != image.width.toLong() || header.height * 2L != image.height.toLong()) return false
            if (header.sha256 != indexed[path] || !Provenance.depthMatches(stage, path, header.sha256)) return false
        }
        return Provenance.matchesPack(manifest.asSequence().map { it.toPair() }, assets)
    }

    fun writeFromIntake(
        buildDir: Path,
        stage: Path,
        images: List<Image>,
        release: Boolean,
        expectedLock: String? = null,
    ): Map<String, Provenance.Finding> {
        val changed = mutableMapOf<String, Provenance.Finding>()
        val measured = images.map { image ->
            val (size, digest) = Provenance.measure(stage, image.path)
            if (size != image.size || !digest.equals(image.sha256, ignoreCase = true)) {
                changed[image.path] = Provenance.Finding(Provenance.Issue.ASSET_CHECKSUM_MISMATCH, true)
            }
            image.copy(size = size, sha256 = digest)
        }
        val findings = write(buildDir, measured, release, expectedLock) { path -> Provenance.read(stage, path) }
        return findings + changed
    }

    fun write(
        buildDir: Path,
        images: List<Image>,
        release: Boolean,
        expectedLock: String? = null,
        readSidecar: (String) -> Map<String, String>?,
    ): Map<String, Provenance.Finding> {
        val findings = mutableMapOf<String, Provenance.Finding>()
        val rows = images.sortedBy { it.path }
        require(rows.distinctBy { it.path }.size == rows.size)
        val csv = buildString {
            appendLine("asset,used_at,bytes,width,height,source,maker,licence,alt,regions,depth,input_sha256,output_sha256")
            for (image in rows) {
                val fields = readSidecar(image.path)?.toMap()
                val issue = Provenance.check(image.sha256, fields, release, expectedLock)
                if (issue != null) findings[image.path] = issue
                val cells = listOf(
                    image.path, image.usage, image.size, image.width, image.height,
                    fields?.get("source"), fields?.get("maker"), fields?.get("licence"),
                    image.alt, image.regions, image.depth, fields?.get("input_sha256"), image.sha256,
                )
                appendLine(cells.joinToString(",") { value ->
                    val text = value?.toString().orEmpty()
                    val guard = if (text.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'" else ""
                    "\"$guard${text.replace("\"", "\"\"")}\""
                })
            }
        }
        Files.createDirectories(buildDir)
        Files.writeString(buildDir.resolve("assets-ledger.csv"), csv)
        return findings
    }
}
