@file:UseSerializers(
    AssetIdSerializer::class,
    DateSerializer::class,
    PinSerializer::class,
    PlaceSerializer::class,
    SeasonIdSerializer::class,
    TitleIdSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId
import studio.kernel.EngineApi
import studio.kernel.Outcome
import studio.kernel.PackFormat
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AssetIdSerializer
import studio.script.model.CanonicalJson
import studio.script.model.FrozenListSerializer
import studio.script.model.FrozenMapSerializer
import studio.script.model.SeasonIdSerializer
import studio.script.model.TitleIdSerializer
import studio.script.model.frozenList
import studio.script.model.frozenMap
import studio.script.model.pack.PackEnvelope
import studio.script.model.pack.StructureHash
import java.nio.charset.CharacterCodingException

@Serializable
@Suppress("LongParameterList")
public data class PackHeader(
    val title: TitleId,
    val season: SeasonId,
    val episode: Int,
    val name: String,
    val date: StoryDate,
    val logline: String,
    val formatVersion: Int = PackFormat.CURRENT,
    val engineApi: Int = EngineApi.CURRENT,
    val contentHash: String = "",
    val release: Boolean = false,
    @Serializable(with = FrozenListSerializer::class)
    val assetRefs: List<AssetRef> = emptyList(),
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val structureHash: String = "",
)

@Serializable public data class PinDef(
    val id: PinId,
    val title: String,
    val description: String,
)

@Serializable
@Suppress("LongParameterList")
@ConsistentCopyVisibility
public data class EpisodePack private constructor(
    val header: PackHeader,
    @Serializable(with = FrozenListSerializer::class)
    val ops: List<Op>,
    @Serializable(with = FrozenListSerializer::class)
    val interactions: List<InteractionDef> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val pages: List<PageDef> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val pins: List<PinDef> = emptyList(),
    @Serializable(with = FrozenMapSerializer::class)
    val places: Map<PlaceId, String> = emptyMap(),
    @Serializable(with = FrozenListSerializer::class)
    val assets: List<AssetId> = emptyList(),
    @Serializable(with = FrozenMapSerializer::class)
    val direction: Map<String, JsonObject> = emptyMap(),
) {
    public constructor(
        header: PackHeader,
        ops: Collection<Op>,
        interactions: Collection<InteractionDef> = emptyList(),
        pages: Collection<PageDef> = emptyList(),
        pins: Collection<PinDef> = emptyList(),
        places: Map<PlaceId, String> = emptyMap(),
        assets: Collection<AssetId> = emptyList(),
        direction: Map<String, JsonObject> = emptyMap(),
    ) : this(
        header,
        ops.frozenList(),
        interactions.frozenList(),
        pages.frozenList(),
        pins.frozenList(),
        places.frozenMap(),
        assets.frozenList(),
        direction.frozenMap(),
    )

    public fun withAssets(
        release: Boolean,
        refs: List<AssetRef>,
    ): EpisodePack = copy(header = header.copy(release = release, assetRefs = refs.frozenList(), contentHash = ""))

    public fun withContentHash(hash: String): EpisodePack = copy(header = header.copy(contentHash = hash))

    /** Compute both values from the IR even when the caller supplied a stale header. */
    public fun withHashes(): EpisodePack {
        val current = copy(header = header.copy(contentHash = "", structureHash = StructureHash.of(this)))
        return current.withContentHash(PackEnvelope.hash(current.encode()))
    }

    public fun encode(): ByteArray = CanonicalJson.encode(serializer(), this)

    public companion object {
        public fun decode(bytes: ByteArray): Outcome<EpisodePack> =
            try {
                Outcome.Ok(Json.decodeFromString(serializer(), bytes.decodeToString(throwOnInvalidSequence = true)))
            } catch (failure: SerializationException) {
                val message = failure.message.orEmpty()
                val code =
                    if ("does not contain element with name" in
                        message
                    ) {
                        ProblemCode.PACK_UNKNOWN_ENUM
                    } else {
                        ProblemCode.PARSE_VALUE_INVALID
                    }
                Outcome.Err(listOf(Problem(code, Severity.ERROR, "Invalid episode pack value")))
            } catch (_: CharacterCodingException) {
                Outcome.Err(
                    listOf(Problem(ProblemCode.PARSE_VALUE_INVALID, Severity.ERROR, "Invalid episode pack UTF-8")),
                )
            }
    }
}
