@file:UseSerializers(
    TitleIdSerializer::class,
    SeasonIdSerializer::class,
    EpisodeIdSerializer::class,
    AssetIdSerializer::class,
)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.EpisodeId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.kernel.TitleId
import studio.kernel.ValidationScope
import studio.kernel.validate

@Serializable
@ConsistentCopyVisibility
@OptIn(ExperimentalVersionOverloading::class)
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class TitleManifest private constructor(
    val id: TitleId,
    val name: String,
    val version: Int,
    val engineApi: Int,
    val locale: String = "en",
    @Serializable(with = FrozenListSerializer::class)
    val seasons: List<SeasonDef>,
    val vocab: Vocab = Vocab(),
    @Serializable(with = FrozenListSerializer::class)
    val apps: List<AppDef> = AppDef.defaults,
    @Serializable(with = FrozenListSerializer::class)
    val meters: List<MeterDef> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val cardSeries: List<CardSeriesDef> = emptyList(),
    @Serializable(with = FrozenListSerializer::class)
    val eventPatterns: List<EventPatternDef> = emptyList(),
    val proof: ProofRules = ProofRules(),
    val phone: PhoneProfile = PhoneProfile(),
    val pacing: PacingProfile = PacingProfile(),
    val attention: AttentionMode = AttentionMode.FOLLOW,
    val blurb: String = "",
    val cover: AssetId? = null,
    val banner: AssetId? = null,
    val contentNote: String? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val showActions: Boolean = true,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val toolMiss: ToolMisses = ToolMisses(),
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val showPatience: Boolean = true,
) {
    public constructor(
        id: TitleId,
        name: String,
        version: Int,
        engineApi: Int,
        locale: String = "en",
        seasons: Collection<SeasonDef>,
        vocab: Vocab = Vocab(),
        apps: Collection<AppDef> = AppDef.defaults,
        meters: Collection<MeterDef> = emptyList(),
        cardSeries: Collection<CardSeriesDef> = emptyList(),
        eventPatterns: Collection<EventPatternDef> = emptyList(),
        proof: ProofRules = ProofRules(),
        phone: PhoneProfile = PhoneProfile(),
        pacing: PacingProfile = PacingProfile(),
        attention: AttentionMode = AttentionMode.FOLLOW,
        blurb: String = "",
        cover: AssetId? = null,
        banner: AssetId? = null,
        contentNote: String? = null,
        showActions: Boolean = true,
        @IntroducedAt("1.1")
        toolMiss: ToolMisses = ToolMisses(),
        @IntroducedAt("1.2")
        showPatience: Boolean = true,
    ) : this(
        id,
        name,
        version,
        engineApi,
        locale,
        seasons.frozenList(),
        vocab,
        apps.frozenList(),
        meters.frozenList(),
        cardSeries.frozenList(),
        eventPatterns.frozenList(),
        proof,
        phone,
        pacing,
        attention,
        blurb,
        cover,
        banner,
        contentNote,
        showActions,
        toolMiss,
        showPatience,
    )

    /** The same title as another of its phones shows it. */
    public fun withPhone(phone: PhoneProfile): TitleManifest = copy(phone = phone)

    public fun validate(knownTokens: Set<String> = emptySet()): Outcome<TitleManifest> =
        validate {
            uniqueIds("seasons", seasons.map { it.id })
            val episodeIds = mutableSetOf<EpisodeId>()
            seasons.forEachIndexed { seasonIndex, season ->
                season.episodes.forEachIndexed { index, episode ->
                    val path = "seasons[$seasonIndex].episodes[$index].id"
                    check(episodeIds.add(episode.id), ProblemCode.SEMANTIC_DUPLICATE_ID, fieldRef(path)) {
                        "Duplicate episode id ${episode.id}"
                    }
                }
            }
            checkRules(this@TitleManifest)
            checkPhone(phone, apps, knownTokens)
            checkPacing(pacing)
            this@TitleManifest
        }
}

@Serializable
@ConsistentCopyVisibility
public data class SeasonDef private constructor(
    val id: SeasonId,
    val name: String,
    @Serializable(with = FrozenListSerializer::class)
    val episodes: List<EpisodeRef>,
) {
    public constructor(
        id: SeasonId,
        name: String,
        episodes: Collection<EpisodeRef>,
    ) : this(
        id,
        name,
        episodes.frozenList(),
    )
}

@Serializable
public data class EpisodeRef(
    val id: EpisodeId,
    val number: Int,
    val file: String,
    val name: String = "",
    val logline: String? = null,
)

@Serializable
public enum class AttentionMode {
    FOLLOW,
    FREE,
}

// The compiler maps the serialized field path to the writer's file and line.
internal fun fieldRef(path: String): SourceRef = SourceRef(path, FIRST_LINE)

internal fun <T> ValidationScope.uniqueIds(
    path: String,
    ids: List<T>,
) {
    val seen = mutableSetOf<T>()
    ids.forEachIndexed { index, id ->
        check(seen.add(id), ProblemCode.SEMANTIC_DUPLICATE_ID, fieldRef("$path[$index].id")) {
            "Duplicate id $id in $path"
        }
    }
}

private const val FIRST_LINE = 1
