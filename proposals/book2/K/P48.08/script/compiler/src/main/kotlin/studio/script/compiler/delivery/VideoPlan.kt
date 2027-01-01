package studio.script.compiler.delivery

import java.util.Collections
import studio.kernel.AssetId
import studio.script.compiler.assets.ClipKind
import studio.script.compiler.assets.ClipProvenance
import studio.script.compiler.assets.IntakeMovie
import studio.script.compiler.assets.checkClip
import studio.script.compiler.report.VideoReport
import studio.script.compiler.report.videoBudget

internal data class VideoInput(
    val id: AssetId,
    val headers: Map<Int, ByteArray>,
    val accepted: Map<Int, IntakeMovie>,
    val provenance: ClipProvenance?,
)

internal data class EpisodeClips(val season: String, val episode: Int, val ids: List<AssetId>)
internal data class EpisodeVideos(
    val season: String,
    val episode: Int,
    val requiredName: String,
    val clips: List<VideoInput>,
)

internal class VideoPlan(
    val report: VideoReport? = null,
    val units: List<VideoUnits> = emptyList(),
    val warnings: Map<AssetId, String> = emptyMap(),
    val error: String? = null,
)

/** Resolve declarations from source before filtering the accepted files or merging shared clips. */
internal fun planVideos(
    episodes: List<EpisodeVideos>,
    film: VideoInput?,
    release: Boolean,
    declarations: List<EpisodeClips>,
    declaredFilm: AssetId?,
): VideoPlan {
    val invalid = VideoPlan(error = "ASSET_VIDEO_INVENTORY")
    if (film?.id != declaredFilm || episodes.size != declarations.size) return invalid
    // Companion names and budget rows still require distinct episode numbers across the plan.
    val remaining = mutableMapOf<Int, EpisodeClips>()
    for (row in declarations) {
        if (row.episode <= 0 || row.season.isBlank() || remaining.put(row.episode, row) != null) return invalid
    }
    val warnings = mutableMapOf<AssetId, String>()
    val units = mutableListOf<VideoUnits>()
    fun check(input: VideoInput, kind: ClipKind, rows: Map<Int, IntakeMovie>): String? {
        val result = checkClip(kind, input.headers, input.provenance, release, rows)
        result.warning?.let { warnings[input.id] = it }
        return result.error
    }
    fun VideoUnit.freeze() = copy(files = Collections.unmodifiableMap(files))

    for (episode in episodes.sortedBy { it.episode }) {
        val row = remaining.remove(episode.episode) ?: return invalid
        val ids = row.ids.toMutableSet()
        if (row.season != episode.season || ids.size != row.ids.size || ids.size != episode.clips.size) return invalid
        val clips = episode.clips.map { input ->
            if (!ids.remove(input.id)) return invalid
            val rows = input.accepted.toMap()
            check(input, ClipKind.CLIP, rows)?.let { return VideoPlan(error = it) }
            ClipBytes(input.id, rows.getValue(360).fileBytes, rows.getValue(540).fileBytes)
        }
        val cut = cutVideoUnits(episode.episode, episode.requiredName, clips)
        units += cut.copy(required = cut.required.freeze(), companion = cut.companion?.freeze())
    }
    val filmBytes = film?.let { input ->
        val rows = input.accepted.toMap()
        check(input, ClipKind.FILM, rows)?.let { return VideoPlan(error = it) }
        rows.getValue(540).fileBytes
    }
    val report = videoBudget(units, filmBytes, release)
    return VideoPlan(report, if (report.passed) Collections.unmodifiableList(units) else emptyList(),
        Collections.unmodifiableMap(warnings))
}
