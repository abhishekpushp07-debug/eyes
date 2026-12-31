package studio.script.compiler.check

import studio.kernel.AppId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.NeedKind
import studio.script.compiler.report.NeedState
import studio.script.model.AppDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.nearestKey
import studio.script.model.story.PhotoTable

/**
 * An app whose kind nobody builds gets no icon, and everything in it is lost to the player without a word. The kinds are the
 * rows SCREEN of `abilities.tsv`. A draft hears of it, a release stops (decision 136). A list of apps that lacks one the
 * story uses is an error in both (decision 145): the list takes the place of the apps that every phone has.
 */
internal fun appKinds(
    source: TitleSource,
    seasons: List<CheckedSeason>,
    release: Boolean,
    /** Which episodes the build has. The gallery of a later one is not missed yet. */
    holds: (PackHeader) -> Boolean = { true },
): List<Problem> {
    val packs = seasons.flatMap { it.episodes }.map { it.pack }.filter { holds(it.header) }
    val severity = if (release) Severity.ERROR else Severity.WARNING
    val phone = AppList(source)
    return phone.strange(severity) + phone.lacks(packs) + listOfNotNull(phone.gallery(packs, severity))
}

private class AppList(
    private val source: TitleSource,
) {
    private val apps = source.manifest.apps

    /** Whoever writes no list has these, and one who writes exactly these loses nothing either. */
    private val unwritten = apps == AppDef.defaults
    private val built =
        Abilities.rows
            .filter { it.kind == NeedKind.SCREEN && it.state == NeedState.Ready && it.name !in NO_APP }
            .map { it.name }

    /** What the writer meant is there already, only under a kind that he has misspelt. */
    private val kinds = apps.map { if (it.kind in built) it.kind else nearestKey(it.kind, built) }

    fun strange(severity: Severity): List<Problem> =
        apps.withIndex().filter { it.value.kind !in built }.map { (index, app) ->
            val state = Abilities.state(NeedKind.SCREEN, app.kind)
            val (code, why) =
                if (state is NeedState.Planned) {
                    ProblemCode.STORY_NEED_PLANNED to "Phase ${state.phase} brings it. Take the app out until then"
                } else {
                    val near = nearestKey(app.kind, built)
                    ProblemCode.STORY_NEED_OPEN to
                        if (near == null) "Write one of ${built.joinToString()}" else "Did you mean \"$near\"?"
                }
            val message = "No phone has an app of kind \"${app.kind}\", so \"${app.label}\" would not be there. $why"
            Problem(code, severity, message, source.ref("apps[$index].kind"))
        }

    /** Whatever the player has to open, and no app of the list opens it. */
    fun lacks(packs: List<EpisodePack>): List<Problem> {
        if (unwritten) return emptyList()
        val chats = packs.flatMap(::chats).groupBy { it.host }.filterKeys { host -> apps.none { it.id == host } }
        val hosts =
            chats.map { (host, lost) ->
                val usual = AppDef.defaults.firstOrNull { it.id == host }
                val app = usual ?: AppDef(host, CHAT, host.value.replaceFirstChar(Char::uppercase))
                missing(app, "\"${lost.first().title}\"")
            }
        val files =
            source
                .fileDeclarations()
                .getOrNull()
                ?.files
                .orEmpty()
        val kept = packs.any { pack -> pack.ops.any { it is Op.Grant } }
        return hosts +
            listOfNotNull(
                files.firstOrNull()?.let { lacking(FILES, "\"${it.details.name}\"") },
                if (kept) lacking(EVIDENCE, "what he has kept") else null,
            )
    }

    /** An old conversation lies among the files, and a call comes to him over whatever he looks at. */
    private fun chats(pack: EpisodePack): List<ThreadDef> {
        val told = pack.ops.mapNotNullTo(mutableSetOf()) { ((it as? Op.Enter)?.context as? OpContext.InThread)?.id }
        return source.cast.threads.filter { it.id in told && it.kind !in ELSEWHERE }
    }

    private fun lacking(
        kind: String,
        lost: String,
    ): Problem? = if (kind in kinds) null else missing(AppDef.defaults.first { it.kind == kind }, lost)

    private fun missing(
        app: AppDef,
        lost: String,
    ): Problem {
        val message = "$REPLACES, and in it nobody can open $lost. ${app.block()}"
        return Problem(ProblemCode.STORY_NEED_OPEN, Severity.ERROR, message, source.ref("apps[0].id"))
    }

    fun gallery(
        packs: List<EpisodePack>,
        severity: Severity,
    ): Problem? {
        val pictures = packs.firstOrNull { PhotoTable.TABLE.of(it) != null }
        if (pictures == null || PHOTOS in kinds) return null
        val photos = AppDef(AppId(PHOTOS), PHOTOS, "Photos")
        val add =
            if (unwritten) {
                "$REPLACES, so write all of them, in one line above the first [ of title.toml: " +
                    (AppDef.defaults + photos).joinToString(", ", "apps = [", "]") { it.row() }
            } else {
                photos.block()
            }
        val message =
            "The [[photo]] and [[album]] rows of episode ${pictures.header.episode} lie in the gallery, " +
                "and this title has none: nobody could open them. $add"
        return Problem(ProblemCode.STORY_NEED_OPEN, severity, message, source.ref("id"))
    }

    private fun AppDef.block() = "Add [[apps]] with ${said()}"

    private fun AppDef.row() = "{ ${said()}${if (dock) ", dock = true" else ""} }"

    private fun AppDef.said() = "id = \"${id.value}\", kind = \"$kind\", label = \"$label\""
}

private val ELSEWHERE = setOf(ThreadKind.ARCHIVE, ThreadKind.CALL)

/** A scene outside the phone and a call on the line have a heading like an app, and no icon. */
private val NO_APP = setOf("scene", "call")
private const val CHAT = "chat"
private const val FILES = "files"
private const val EVIDENCE = "evidence"
private const val PHOTOS = "photos"
private const val REPLACES = "A list of apps takes the place of the six apps that every phone has"
