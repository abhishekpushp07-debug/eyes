package studio.script.cli.round

import studio.script.cli.CONTENT_ERROR
import studio.script.cli.Refusal
import studio.script.cli.SUCCESS
import studio.script.cli.TitleFolder
import studio.script.cli.refuse
import studio.script.cli.releasedThrough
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
)

/**
 * The robots play what is compiled. The report carries the digest of the script, and both have to be the same title: else
 * a correction that nobody compiled would be called played.
 */
internal class RobotSeasons(
    private val root: Path,
    private val studio: SimStudio = SimStudio(root),
) {
    /** Zero only when nothing stands in the way of a round. */
    fun run(
        call: RobotsCall,
        output: (String) -> Unit,
    ): Int =
        try {
            val into = call.out?.let(root::resolve)
            if (into != null && !Files.isDirectory(into)) refuse("There is no folder for the report")
            val report = play(call)
            val folder = into ?: Files.createDirectories(root.resolve("build/reports/sim/${call.request.title}"))
            folder.resolve(RobotsReport.FILE).writeText(report.json())
            report.page().forEach(output)
            if (report.findings.isEmpty()) SUCCESS else CONTENT_ERROR
        } catch (refusal: Refusal) {
            output(refusal.message.orEmpty())
            CONTENT_ERROR
        }

    private fun play(call: RobotsCall): ThroughReport {
        val played =
            studio.seasons(call.request, call.closed)
                ?: refuse("Nothing to play: no such title or episode, or it was changed and not compiled since")
        val last = played.episodes.last().name.replace('.', '/')
        val round = RoundTitle.of(studio.script(played.title), last)
        val compiled = TitleFolder.read(root.resolve("build/titles/${played.title}")).releasedThrough(last)
        if (!compiled.folder.index().contentEquals(round.released.folder.index())) {
            refuse("The script was changed since it was compiled. Compile it and let them play again")
        }
        return ThroughReport(played, round.digest, call.closed)
    }
}
