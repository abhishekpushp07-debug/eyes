@file:UseSerializers(
    SavedTitleId::class,
)

package studio.engine.save

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.director.DirectorSnapshot
import studio.engine.session.ViewState
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.kernel.EngineApi
import studio.kernel.SaveFormat
import studio.kernel.TitleId

@Serializable
@Suppress("LongParameterList")
public data class SaveFile(
    val titleId: TitleId,
    val titleVersion: Int,
    val season: SeasonState = SeasonState(),
    val current: CurrentEpisode? = null,
    val view: ViewState = ViewState(),
    val createdMs: Long = 0L,
    val updatedMs: Long = 0L,
    val playSeconds: Long = 0L,
    val engineApi: Int = EngineApi.CURRENT,
    val formatVersion: Int = SaveFormat.CURRENT,
) {
    init {
        require(current == null || current.key.title == titleId)
    }
}

@Serializable
@Suppress("LongParameterList")
public data class CurrentEpisode(
    val key: EpisodeKey,
    val contentHash: String,
    val structureHash: String,
    val carry: Carry = Carry(),
    val seed: Long = 0L,
    @Serializable(with = SavedJournal::class)
    val journal: Journal = Journal(),
    val director: DirectorSnapshot = DirectorSnapshot(),
    val opIndex: Int = 0,
    val playSeconds: Long = 0L,
    val totalOps: Int = 0,
)
