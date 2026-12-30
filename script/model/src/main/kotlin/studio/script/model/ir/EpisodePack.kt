@file:UseSerializers(
    AssetIdSerializer::class,
    DateSerializer::class,
    PinSerializer::class,
    PlaceSerializer::class,
    SeasonIdSerializer::class,
    TitleIdSerializer::class,
)

package studio.script.model.ir

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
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
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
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
import studio.script.model.story.DecodedTables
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
) {
    // Keep the pre-media JVM descriptors. Version overloading changes the value-class constructor bridge.
    @Deprecated("Binary compatibility for packs built before media metadata", level = DeprecationLevel.HIDDEN)
    public constructor(
        title: TitleId,
        season: SeasonId,
        episode: Int,
        name: String,
        date: StoryDate,
        logline: String,
        formatVersion: Int = PackFormat.CURRENT,
        engineApi: Int = EngineApi.CURRENT,
        contentHash: String = "",
    ) : this(title, season, episode, name, date, logline, formatVersion, engineApi, contentHash, false, emptyList())

    @Deprecated("Binary compatibility for packs built before media metadata", level = DeprecationLevel.HIDDEN)
    public fun copy(
        title: TitleId = this.title,
        season: SeasonId = this.season,
        episode: Int = this.episode,
        name: String = this.name,
        date: StoryDate = this.date,
        logline: String = this.logline,
        formatVersion: Int = this.formatVersion,
        engineApi: Int = this.engineApi,
        contentHash: String = this.contentHash,
    ): PackHeader =
        PackHeader(
            title,
            season,
            episode,
            name,
            date,
            logline,
            formatVersion,
            engineApi,
            contentHash,
            release,
            assetRefs,
            structureHash,
        )
}

@Serializable public data class PinDef(
    val id: PinId,
    val title: String,
    val description: String,
)

private const val OPENING = "episode.opening"
private const val FORMER = "episode.former"
private const val FORMER_HASH = "structure"
private const val FIRST_MINUTE = "minuteOfDay"
private const val MINUTES_PER_DAY = 24 * 60
private const val MIDNIGHT = 0

/** A phase without data here leaves no trace in the pack, its hash or its version, wherever the empty table came from. */
internal fun Map<String, JsonObject>.filled(): Map<String, JsonObject> = filterValues { it.isNotEmpty() }.frozenMap()

@OptIn(ExperimentalVersionOverloading::class, ExperimentalSerializationApi::class)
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
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenListSerializer::class)
    val infoPages: List<InfoPage> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val formatMinor: Int = ORIGINAL_MINOR,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenMapSerializer::class)
    val tables: Map<String, JsonObject> = emptyMap(),
) {
    @Transient
    internal val decoded: DecodedTables = DecodedTables()

    public constructor(
        header: PackHeader,
        ops: Collection<Op>,
        interactions: Collection<InteractionDef> = emptyList(),
        pages: Collection<PageDef> = emptyList(),
        pins: Collection<PinDef> = emptyList(),
        places: Map<PlaceId, String> = emptyMap(),
        assets: Collection<AssetId> = emptyList(),
        @IntroducedAt("1.1")
        direction: Map<String, JsonObject> = emptyMap(),
        @IntroducedAt("1.2")
        infoPages: Collection<InfoPage> = emptyList(),
        @IntroducedAt("1.3")
        tables: Map<String, JsonObject> = emptyMap(),
    ) : this(
        header,
        ops.frozenList(),
        interactions.frozenList(),
        pages.frozenList(),
        pins.frozenList(),
        places.frozenMap(),
        assets.frozenList(),
        direction.frozenMap(),
        infoPages.frozenList(),
        requiredMinor(ops, interactions, tables),
        tables.filled(),
    )

    /** Only an explicitly authored opening minute can appear before the first reveal. */
    public val firstAuthoredTime: StoryInstant?
        get() {
            val field = direction[OPENING]?.get(FIRST_MINUTE) as? JsonPrimitive ?: return null
            val minute = field.intOrNull ?: return null
            if (field.isString || minute !in MIDNIGHT until MINUTES_PER_DAY) return null
            return StoryInstant(header.date, StoryClock(minute))
        }

    /** Use the existing direction envelope so untimed and legacy packs retain their wire format. */
    public fun withFirstAuthoredTime(clock: StoryClock?): EpisodePack {
        if (clock == null && OPENING !in direction) return this
        val updated = direction.toMutableMap()
        if (clock == null) {
            updated.remove(OPENING)
        } else {
            require(clock.minuteOfDay in MIDNIGHT until MINUTES_PER_DAY)
            updated[OPENING] = JsonObject(mapOf(FIRST_MINUTE to JsonPrimitive(clock.minuteOfDay)))
        }
        return copy(header = header.copy(contentHash = ""), direction = updated.frozenMap())
    }

    /**
     * The structure hash as it was when every episode held the pins of the whole season. A save from then is still at its
     * place and takes the present hash when it is written next. Such a save knew no tables, so a pack with tables has none.
     */
    public val formerStructure: String?
        get() = (direction[FORMER]?.get(FORMER_HASH) as? JsonPrimitive)?.content?.takeIf { tables.isEmpty() }

    public fun withFormerStructure(hash: String): EpisodePack =
        copy(
            header = header.copy(contentHash = ""),
            direction = (direction + (FORMER to JsonObject(mapOf(FORMER_HASH to JsonPrimitive(hash))))).frozenMap(),
        )

    public fun withInfoPages(pages: Collection<InfoPage>): EpisodePack =
        copy(header = header.copy(contentHash = ""), infoPages = pages.frozenList())

    /** [pictures] stand with everything that changes only what is seen, outside the hash that protects saved games. */
    public fun withTables(
        tables: Map<String, JsonObject>,
        pictures: Map<String, JsonObject> = emptyMap(),
    ): EpisodePack =
        copy(
            header = header.copy(contentHash = ""),
            formatMinor = requiredMinor(ops, interactions, tables),
            direction = (direction + pictures).frozenMap(),
            tables = tables.filled(),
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
                val pack = Json.decodeFromString(serializer(), bytes.decodeToString(throwOnInvalidSequence = true))
                if (pack.formatMinor != requiredMinor(pack.ops, pack.interactions, pack.tables)) {
                    val newer = pack.formatMinor > STORY_MINOR
                    val code = if (newer) ProblemCode.PACK_FORMAT_TOO_NEW else ProblemCode.PACK_INVARIANT
                    Outcome.Err(listOf(Problem(code, Severity.ERROR, "Invalid argument format")))
                } else {
                    Outcome.Ok(pack)
                }
            } catch (failure: IllegalArgumentException) {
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
