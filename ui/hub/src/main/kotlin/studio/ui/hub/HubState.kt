package studio.ui.hub

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import studio.kernel.EpisodeId
import studio.kernel.TitleId
import studio.script.model.CatalogEntry
import studio.script.model.EpisodeSummary

@Immutable
public data class HubProgress(
    val currentEpisode: Int? = null,
    val fraction: Double = EMPTY,
    val finishedEpisodes: Int = ZERO,
    val lastPlayedMs: Long? = null,
    val unreadable: Boolean = false,
)

@Immutable
public data class HubTitle(
    val entry: CatalogEntry,
    val progress: HubProgress = HubProgress(),
    val dates: PersistentMap<EpisodeId, String> = persistentMapOf(),
) {
    public val id: TitleId get() = entry.id
    public val episodes: PersistentList<EpisodeSummary> = entry.seasons.flatMap { it.episodes }.toPersistentList()
    public val finished: Boolean get() = episodes.isNotEmpty() && progress.finishedEpisodes >= episodes.size
    public val started: Boolean
        get() = progress.currentEpisode != null || progress.finishedEpisodes > ZERO || progress.lastPlayedMs != null

    /** Only the current episode and its predecessors may expose names or dates. */
    public val reached: Int
        get() =
            maxOf(progress.currentEpisode ?: FIRST, progress.finishedEpisodes.inc())
                .coerceIn(ZERO, episodes.size)

    internal val fraction: Float
        get() =
            progress.fraction
                .takeIf { it.isFinite() }
                ?.coerceIn(EMPTY, FULL)
                ?.toFloat() ?: EMPTY.toFloat()

    internal val status: String
        get() =
            when {
                progress.unreadable -> "Save unavailable"
                finished -> "Finished"
                !started -> "New"
                else -> "Episode $reached of ${episodes.size}"
            }
}

@Immutable
public data class UnavailableTitle(
    val id: TitleId,
    val problem: BootProblem,
) {
    internal val displayName: String =
        id.value.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercaseChar) }
}

@Immutable
public sealed interface HubState {
    public data object Loading : HubState

    public data object Error : HubState

    @Immutable
    public data class Ready(
        val titles: PersistentList<HubTitle>,
        val lastTitle: TitleId? = null,
        val unavailable: PersistentList<UnavailableTitle> = persistentListOf(),
    ) : HubState {
        public val resume: HubTitle? =
            titles.firstOrNull { it.id == lastTitle && it.canResume() }
                ?: titles.filter { it.started && it.canResume() }.maxByOrNull {
                    it.progress.lastPlayedMs
                        ?: Long.MIN_VALUE
                }

        private fun HubTitle.canResume(): Boolean = !finished && !progress.unreadable && episodes.isNotEmpty()
    }
}

private const val ZERO = 0
private const val FIRST = 1
private const val EMPTY = 0.0
private const val FULL = 1.0
