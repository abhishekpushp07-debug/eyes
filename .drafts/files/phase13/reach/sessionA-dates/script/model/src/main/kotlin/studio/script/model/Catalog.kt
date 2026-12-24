@file:UseSerializers(
    TitleIdSerializer::class,
    SeasonIdSerializer::class,
    EpisodeIdSerializer::class,
    AssetIdSerializer::class,
    DateSerializer::class,
)

package studio.script.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.kernel.AssetId
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.DateSerializer

@Serializable
@ConsistentCopyVisibility
public data class Catalog private constructor(
    @Serializable(with = FrozenListSerializer::class)
    val entries: List<CatalogEntry>,
) {
    public constructor(
        entries: Collection<CatalogEntry>,
    ) : this(
        entries.frozenList(),
    )

    public fun find(id: TitleId): CatalogEntry? = entries.find { it.id == id }
}

@Serializable
@ConsistentCopyVisibility
// Keep the serialized fields flat so writers can edit this table directly.
@Suppress("LongParameterList")
public data class CatalogEntry private constructor(
    val id: TitleId,
    val name: String,
    val version: Int,
    val blurb: String,
    val cover: AssetId?,
    @Serializable(with = FrozenListSerializer::class)
    val seasons: List<SeasonSummary>,
    val engineApi: Int,
    val banner: AssetId? = null,
    val contentNote: String? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    @Serializable(with = FrozenMapSerializer::class)
    val episodeDates: Map<EpisodeId, StoryDate> = emptyMap(),
) {
    // Keep the original List constructor alongside the public Collection constructor.
    private constructor(
        id: TitleId,
        name: String,
        version: Int,
        blurb: String,
        cover: AssetId?,
        seasons: List<SeasonSummary>,
        engineApi: Int,
        banner: AssetId?,
        contentNote: String?,
    ) : this(id, name, version, blurb, cover, seasons.frozenList(), engineApi, banner, contentNote, emptyMap())

    public fun withEpisodeDates(dates: Map<EpisodeId, StoryDate>): CatalogEntry =
        copy(episodeDates = dates.frozenMap())

    public constructor(
        id: TitleId,
        name: String,
        version: Int,
        blurb: String,
        cover: AssetId?,
        seasons: Collection<SeasonSummary>,
        engineApi: Int,
        banner: AssetId? = null,
        contentNote: String? = null,
    ) : this(
        id,
        name,
        version,
        blurb,
        cover,
        seasons.frozenList(),
        engineApi,
        banner,
        contentNote,
        emptyMap(),
    )

    public companion object {
        /** Project only hub metadata. Progress follows manifest order across season boundaries. */
        public fun from(
            title: TitleManifest,
            started: Set<EpisodeId> = emptySet(),
        ): CatalogEntry {
            val episodes = title.seasons.flatMap { it.episodes }
            val through = episodes.indexOfLast { it.id in started }
            var position = episodes.indices.first
            val seasons =
                title.seasons.mapIndexed { index, season ->
                    val summaries =
                        season.episodes.map { episode ->
                            val logline = if (position++ <= through) episode.logline else null
                            EpisodeSummary(episode.id, episode.number, episode.name, logline)
                        }
                    SeasonSummary(season.id, index.inc(), season.name, summaries)
                }
            return CatalogEntry(
                title.id,
                title.name,
                title.version,
                title.blurb,
                title.cover,
                seasons,
                title.engineApi,
                title.banner,
                title.contentNote,
            )
        }
    }
}

@Serializable
@ConsistentCopyVisibility
public data class SeasonSummary private constructor(
    val id: SeasonId,
    val number: Int,
    val name: String,
    @Serializable(with = FrozenListSerializer::class)
    val episodes: List<EpisodeSummary>,
) {
    public constructor(
        id: SeasonId,
        number: Int,
        name: String,
        episodes: Collection<EpisodeSummary>,
    ) : this(
        id,
        number,
        name,
        episodes.frozenList(),
    )
}

@Serializable
public data class EpisodeSummary(
    val id: EpisodeId,
    val number: Int,
    val name: String,
    val logline: String? = null,
)
