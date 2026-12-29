package studio.script.model.pack

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.TitleManifest
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.SeedHistory
import studio.script.model.ir.filled
import studio.script.model.story.DecodedTables

@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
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
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val seeds: SeedHistory? = null,
    @IntroducedAt("1.2")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val files: FileDirectory? = null,
    @IntroducedAt("1.3")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val tables: Map<String, JsonObject> = emptyMap(),
) {
    @Transient
    internal val decoded: DecodedTables = DecodedTables()

    /** Retain the JVM constructor compiled with a directory before seed history was available. */
    @Deprecated("Binary compatibility with the directory-only constructor", level = DeprecationLevel.HIDDEN)
    public constructor(
        manifest: TitleManifest,
        cast: Cast,
        lexicon: Map<String, String>,
        catalog: CatalogEntry,
        places: Map<String, String>,
        assets: Map<String, String>,
        release: Boolean,
        contentHash: String,
        files: FileDirectory? = null,
    ) : this(manifest, cast, lexicon, catalog, places, assets, release, contentHash, null, files)

    @Deprecated("Binary compatibility with directory-only copies", level = DeprecationLevel.HIDDEN)
    public fun copy(
        manifest: TitleManifest = this.manifest,
        cast: Cast = this.cast,
        lexicon: Map<String, String> = this.lexicon,
        catalog: CatalogEntry = this.catalog,
        places: Map<String, String> = this.places,
        assets: Map<String, String> = this.assets,
        release: Boolean = this.release,
        contentHash: String = this.contentHash,
        files: FileDirectory? = this.files,
    ): TitlePack =
        TitlePack(manifest, cast, lexicon, catalog, places, assets, release, contentHash, seeds, files, tables)

    /** Legacy JVM callers destructure the ninth value as a directory. New source sees history here. */
    @Deprecated("Binary compatibility with directory-only destructuring", level = DeprecationLevel.HIDDEN)
    @JvmName("component9")
    public fun directoryComponent(): FileDirectory? = files

    private fun json(): ByteArray = CanonicalJson.encode(serializer(), this)

    private fun hash(): String = PackEnvelope.hash(copy(contentHash = "", tables = tables.filled()).json())

    public fun encode(): ByteArray = PackEnvelope.encode(copy(contentHash = hash(), tables = tables.filled()).json())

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
