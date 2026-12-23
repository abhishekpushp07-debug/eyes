package studio.script.model.pack

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import studio.kernel.Outcome
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.ir.FileDirectory

@OptIn(ExperimentalSerializationApi::class)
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
    val contentHash: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val files: FileDirectory? = null,
) {
    /** Keep the earlier source and JVM constructor, including its default content hash. */
    public constructor(
        manifest: TitleManifest,
        cast: Cast,
        lexicon: Map<String, String>,
        catalog: CatalogEntry,
        places: Map<String, String>,
        assets: Map<String, String>,
        release: Boolean,
        contentHash: String = "",
    ) : this(manifest, cast, lexicon, catalog, places, assets, release, contentHash, null)

    /** Binary bridge for callers compiled against the original data class, including copy with defaults. */
    public fun copy(
        manifest: TitleManifest = this.manifest,
        cast: Cast = this.cast,
        lexicon: Map<String, String> = this.lexicon,
        catalog: CatalogEntry = this.catalog,
        places: Map<String, String> = this.places,
        assets: Map<String, String> = this.assets,
        release: Boolean = this.release,
        contentHash: String = this.contentHash,
    ): TitlePack = TitlePack(manifest, cast, lexicon, catalog, places, assets, release, contentHash, files)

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
