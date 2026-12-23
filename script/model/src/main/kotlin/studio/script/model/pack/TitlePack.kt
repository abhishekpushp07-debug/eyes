package studio.script.model.pack

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.Outcome
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest

@Serializable
@Suppress("LongParameterList")
public data class TitlePack(
    val manifest: TitleManifest,
    val cast: Cast,
    val lexicon: Map<String, String>,
    val catalog: CatalogEntry,
    val places: Map<String, String>,
    val assets: Map<String, String>,
    val release: Boolean,
    val contentHash: String = "",
) {
    private fun json(): ByteArray = CanonicalJson.encode(serializer(), this)

    private fun hash(): String = PackEnvelope.hash(copy(contentHash = "").json())

    public fun encode(): ByteArray = PackEnvelope.encode(copy(contentHash = hash()).json())

    public companion object {
        public fun decode(bytes: ByteArray): Outcome<TitlePack> =
            decodeEnvelope(bytes) { json ->
                Json.decodeFromString(serializer(), json.decodeToString(throwOnInvalidSequence = true)).takeIf {
                    it.contentHash ==
                        it.hash()
                }
            }
    }
}
