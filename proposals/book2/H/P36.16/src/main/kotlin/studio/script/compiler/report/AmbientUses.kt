package studio.script.compiler.report

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.script.compiler.emit.AssetManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

/**
 * Title files explicitly selected by this episode's ambient stages, including beds stored as voice.
 * Supply a checked pack and its validated manifest from the same compilation. Keep this subset
 * alongside the other measured uses so a speech estimate can retain it. No file access or decoding.
 */
public fun EpisodePack.ambientUses(manifest: AssetManifest): Set<MediaBudget.Asset> {
    val names = mutableSetOf<String>()
    for ((key, stage) in direction) {
        if (!key.startsWith("stage.")) continue
        val pc = key.removePrefix("stage.").toIntOrNull()
        require(pc != null && pc in ops.indices && key == "stage.$pc" && ops[pc] !is Op.Enter) {
            "Invalid stage position"
        }
        val name = stage["ambient"]?.text() ?: continue
        if (name != "none") names.add(name)
    }
    val sounds = direction["sounds"]
    val beds = sounds?.get("bed")?.table()
    return buildSet {
        for (name in names) {
            val bed = beds?.get(name)
            if (bed == null && (name == "room-tone" || name == "crowd")) continue
            val file = requireNotNull(bed?.table()?.get("file")) { "Unresolved ambient bed" }.text()
            if (name == "pressure") {
                val tension = sounds["tension"]?.table()?.get("file")?.text()
                require(tension == null || tension == file) { "Conflicting pressure layer" }
            }
            val asset = requireNotNull(manifest.files.singleOrNull { it.path == "assets/$file" }) {
                "Expected one measured ambient path"
            }
            require(asset.kind == "voice" || asset.kind == "cue") { "Expected measured audio" }
            require(AssetId.of(asset.id).getOrNull() != null &&
                manifest.files.none { it.id == asset.id && it.sha256 != asset.sha256 }
            ) { "Unresolved ambient asset ID" }
            add(MediaBudget.Asset(asset.path, asset.kind, asset.size, asset.sha256))
        }
    }
}

private fun JsonElement.table(): JsonObject = requireNotNull(this as? JsonObject) { "Expected sound table" }

private fun JsonElement.text(): String {
    require(this is JsonPrimitive && isString && content.isNotBlank()) { "Expected sound name" }
    return content
}
