package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.model.ir.PackHeader
import studio.script.model.nearestKey
import studio.script.model.story.PhotoTable

/**
 * An app whose kind nobody builds gets no icon, and everything in it is lost to the player without a word. The kinds are the
 * rows SCREEN of `abilities.tsv`. A draft hears of it, a release stops (decision 136).
 */
internal fun appKinds(
    source: TitleSource,
    seasons: List<CheckedSeason>,
    release: Boolean,
    /** Which episodes the build has. The gallery of a later one is not missed yet. */
    holds: (PackHeader) -> Boolean = { true },
): List<Problem> {
    val severity = if (release) Severity.ERROR else Severity.WARNING
    val apps = source.manifest.apps
    val built =
        Abilities.rows
            .filter { it.kind == NeedKind.SCREEN && it.state == NeedState.Ready && it.name !in NO_APP }
            .map { it.name }
    val strange =
        apps.withIndex().filter { it.value.kind !in built }.map { (index, app) ->
            val state = Abilities.state(NeedKind.SCREEN, app.kind)
            val (code, why) =
                if (state is NeedState.Planned) {
                    ProblemCode.STORY_NEED_PLANNED to "Phase ${state.phase} brings it. Take the app out until then"
                } else {
                    ProblemCode.STORY_NEED_OPEN to "Did you mean \"${nearestKey(app.kind, built)}\"?"
                }
            val message = "No phone has an app of kind \"${app.kind}\", so \"${app.label}\" would not be there. $why"
            Problem(code, severity, message, source.ref("apps[$index].kind"))
        }
    val pictures =
        seasons.flatMap { it.episodes }.firstOrNull {
            holds(it.pack.header) &&
                PhotoTable.TABLE.of(it.pack) != null
        }
    if (pictures == null || apps.any { it.kind == PHOTOS }) return strange
    val episode = pictures.pack.header.episode
    val message =
        "The [[photo]] and [[album]] rows of episode $episode lie in the gallery, and this title has none: " +
            "nobody could open them. Add [[apps]] with id = \"photos\", kind = \"photos\", label = \"Photos\""
    return strange + Problem(ProblemCode.STORY_NEED_OPEN, severity, message, source.ref("id"))
}

/** A scene outside the phone and a call on the line have a heading like an app, and no icon. */
private val NO_APP = setOf("scene", "call")
private const val PHOTOS = "photos"
