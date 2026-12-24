package studio.media

import android.content.Context
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ContentHash
import studio.kernel.EngineApi
import studio.kernel.Hash
import studio.kernel.TitleId
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.pack.TitlePack
import java.io.File

/** A generated title index and one content-addressed asset. No generated packs are committed. */
internal class InstalledMedia(
    private val app: Context,
    private val id: TitleId,
    private val asset: AssetId,
) {
    fun install(
        version: Int,
        data: ByteArray,
    ): ContentHash {
        val hash = Hash.sha256(data)
        val manifest = TitleManifest(id, "Media", version, EngineApi.CURRENT, seasons = emptyList())
        val catalog = CatalogEntry.from(manifest)
        val cast = Cast(listOf(Contact(ContactId("player"), "Player", kind = ContactKind.ME)))
        val title = TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), mapOf(asset.value to hash.hex), true)
        val encoded = title.encode()
        val root = File(app.filesDir, "titles/${id.value}")
        File(root, "assets").mkdirs()
        val path = "assets/${hash.hex}"
        File(root, path).writeBytes(data)
        File(root, "title.pack").writeBytes(encoded)
        val index =
            buildJsonObject {
                put("title", id.value)
                put("version", version)
                put("engineApi", EngineApi.CURRENT)
                put(
                    "files",
                    buildJsonArray {
                        add(entry("title.pack", encoded))
                        add(entry(path, data))
                    },
                )
            }
        File(root, "index.json").writeBytes(CanonicalJson.encode(JsonObject.serializer(), index))
        return hash
    }

    private fun entry(
        path: String,
        bytes: ByteArray,
    ) = buildJsonObject {
        put("path", path)
        put("size", bytes.size)
        put("sha256", Hash.sha256(bytes).hex)
    }
}
