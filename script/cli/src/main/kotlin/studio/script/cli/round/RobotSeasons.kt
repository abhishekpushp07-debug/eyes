package studio.script.cli.round

import studio.script.cli.CONTENT_ERROR
import studio.script.cli.EpisodeFile
import studio.script.cli.INDEX
import studio.script.cli.Refusal
import studio.script.cli.SUCCESS
import studio.script.cli.TitleFolder
import studio.script.cli.refuse
import studio.script.cli.releasedThrough
import studio.sim.RoundSeasons
import studio.sim.SimRequest
import studio.sim.SimStudio
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.writeText

/** What was asked for with `studioc sim <title> --through N`. */
internal data class RobotsCall(
    val request: SimRequest,
    /** Places the writer shut on purpose, as `s1.e4:120`. */
    val closed: Set<String> = emptySet(),
    /** The folder of the round, or nothing for the folder of the reports. */
    val out: String? = null,
    /** Only the one season that a report names. The seed of [request] is its own. */
    val again: Boolean = false,
)

/**
 * The robots play what is compiled. The report carries the digest of the script, and both have to be the same title: else
 * a correction that nobody compiled would be called played.
 */
internal class RobotSeasons(
    private val root: Path,
    private val studio: SimStudio = SimStudio(root),
    private val seasons: (SimRequest, Set<String>) -> RoundSeasons? = studio::round,
) {
    /** Zero only when nothing stands in the way of a round. */
    fun run(
        call: RobotsCall,
        output: (String) -> Unit,
    ): Int =
        try {
            if (call.again) return again(call, output)
            val into = call.out?.let(root::resolve)
            if (into != null && !Files.isDirectory(into)) refuse("There is no folder for the report")
            val report = play(call)
            val folder = into ?: reports(call.request)
            folder.resolve(RobotsReport.FILE).writeText(report.json())
            report.page().forEach(output)
            if (report.findings.isEmpty()) SUCCESS else CONTENT_ERROR
        } catch (refusal: Refusal) {
            output(refusal.message.orEmpty())
            CONTENT_ERROR
        }

    /** It leaves the report of the many as it is. */
    private fun again(
        call: RobotsCall,
        output: (String) -> Unit,
    ): Int {
        compiled(call.request)
        val journal = reports(call.request).resolve("again.journal")
        val season = studio.again(call.request, journal) ?: refuse(NOTHING)
        season.page(call.request, "${root.relativize(journal)}").forEach(output)
        return if (season.stuck == null && season.apart == null) SUCCESS else CONTENT_ERROR
    }

    private fun reports(request: SimRequest) =
        Files.createDirectories(root.resolve("build/reports/sim/${request.title}"))

    /** What is compiled, if it comes from the script of today, and what a round of it is made of. */
    private fun compiled(request: SimRequest): Pair<TitleFolder, RoundTitle> {
        val folder = root.resolve("build/titles/${request.title}")
        if (!Files.isRegularFile(folder.resolve(INDEX))) refuse(NOTHING)
        val compiled = TitleFolder.read(folder)
        val end = request.episode?.let { EpisodeFile.all(compiled).getOrNull(it.dec()) } ?: refuse(NOTHING)
        val round = RoundTitle.of(studio.script(compiled.pack.manifest.id.value), end.slot)
        if (!compiled.releasedThrough(end.slot).folder.isSame(round.released.folder)) {
            refuse("The script was changed since it was compiled. Compile it and let them play again")
        }
        return compiled to round
    }

    private fun play(call: RobotsCall): ThroughReport {
        val (compiled, round) = compiled(call.request)
        val played = seasons(call.request, call.closed) ?: refuse(NOTHING)
        // They play for minutes. A title that was compiled meanwhile is another one than the digest says.
        if (!TitleFolder.read(root.resolve("build/titles/${call.request.title}")).isSame(compiled)) {
            refuse("The title was compiled again while they played. Let them play it")
        }
        return ThroughReport(played, round.digest, call.closed)
    }

    private fun TitleFolder.isSame(other: TitleFolder): Boolean = index().contentEquals(other.index())

    private companion object {
        const val NOTHING = "Nothing to play: no such title or episode, or it was changed and not compiled since"
    }
}
