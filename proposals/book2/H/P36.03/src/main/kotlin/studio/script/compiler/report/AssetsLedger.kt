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

    fun writeFromIntake(
        buildDir: Path,
        stage: Path,
        images: List<Image>,
        release: Boolean,
        expectedLock: String? = null,
    ) =
        write(buildDir, images, release, expectedLock) { path -> Provenance.read(stage, path) }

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
