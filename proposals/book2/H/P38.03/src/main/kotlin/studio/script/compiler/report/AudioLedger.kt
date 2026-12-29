package studio.script.compiler.report

import java.nio.file.Files
import java.nio.file.Path
import studio.script.compiler.assets.AudioProvenance
import studio.script.compiler.assets.AudioProvenance.Asset
import studio.script.compiler.assets.AudioProvenance.Issue

internal object AudioLedger {
    data class Result(val issues: Map<String, Issue>, val packAssets: Map<String, String>?)

    fun writeStaged(
        buildDir: Path,
        stage: Path,
        assets: List<Asset>,
        declarations: Map<String, AudioProvenance.Declaration>,
    ) = write(buildDir, assets) { AudioProvenance.staged(stage, it, declarations[it.id]) }

    /** Build output only. A null projection stops packaging the entire manifest. */
    fun write(buildDir: Path, assets: List<Asset>, sidecar: (Asset) -> Map<String, String>?): Result {
        require(assets.distinctBy { it.id }.size == assets.size) { "Duplicate audio id" }
        val issues = linkedMapOf<String, Issue>()
        val csv = StringBuilder("asset,use,bytes,seconds,source,performer\n")
        for (asset in assets.sortedBy { it.id }) {
            val data = sidecar(asset)?.toMap()
            AudioProvenance.check(asset, data)?.let { issues[asset.id] = it }
            val row = listOf(asset.id, asset.use.name.lowercase(), asset.bytes.toString(),
                data?.get("seconds"), data?.get("source"), data?.get("performer"))
            csv.appendLine(row.joinToString(",") {
                val value = it.orEmpty()
                val prefix = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'" else ""
                "\"$prefix${value.replace("\"", "\"\"")}\""
            })
        }
        Files.createDirectories(buildDir)
        Files.writeString(buildDir.resolve("audio-ledger.csv"), csv)
        return Result(issues, if (issues.isEmpty()) assets.associate { it.id to it.sha256 } else null)
    }
}
