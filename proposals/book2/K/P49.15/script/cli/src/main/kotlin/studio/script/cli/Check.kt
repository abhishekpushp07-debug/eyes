package studio.script.cli

import java.util.concurrent.CancellationException
import studio.script.compiler.report.PaceReport

/** Local writer report. Enrollment precedes every read and pins one revision through the final check. */
internal class CheckDraft(
    private val enroll: (String) -> Inputs?,
    private val nanoTime: () -> Long = System::nanoTime,
) {
    enum class Level { PASS, WARN, FAIL }

    data class Finding(val level: Level, val summary: String)

    data class Episode(val season: String, val number: Int, val targetMs: LongRange?)

    data class Unreachable(val season: String, val episode: Int, val line: Int)

    data class Campaign(val completed: Int, val unreachable: List<Unreachable>, val findings: List<Finding>)

    interface Inputs {
        val episodes: List<Episode>
        fun strictCompile(): List<Finding>?
        fun doctor(): List<Finding>?
        fun campaign(seasons: Int): Campaign?
        fun art(): List<Finding>?
        fun sound(): List<Finding>?
        fun text(): List<Finding>?
        fun normalRoutes(episode: Episode): List<PaceReport.Route>?
        fun skills(): List<Finding>?
        fun current(): Boolean
    }

    fun run(args: List<String>, write: (String) -> Unit): Int {
        val title = args.singleOrNull()?.takeIf(::validId) ?: return 2
        val start = nanoTime()
        val input = attempt { enroll(title) }
        val episodes = attempt { input?.episodes?.toList() }.orEmpty()
        val keys = episodes.map { it.season to it.number }.toSet()
        val complete = keys.isNotEmpty() && keys.size == episodes.size && keys.all { validId(it.first) && it.second > 0 }
        val rows = mutableListOf<Pair<String, Finding>>()

        fun row(name: String, check: Inputs.() -> Finding?) {
            val result = attempt { input?.check() }
            rows += name to (result ?: Finding(Level.FAIL, "Check unavailable"))
        }

        row("Strict compile") { best(strictCompile()) }
        row("Doctor") { best(doctor()) }
        row("Campaign") {
            val run = campaign(seasons) ?: return@row null
            val site = run.unreachable.firstOrNull()
            when {
                !complete || run.completed != seasons -> Finding(Level.FAIL, "Incomplete campaign")
                site == null -> best(run.findings)
                (site.season to site.episode) !in keys || site.line <= 0 -> null
                else -> Finding(Level.FAIL, "${site.season}/e${site.episode} line ${site.line} unreachable")
            }
        }
        row("Art") { best(art()) }
        row("Sound") { best(sound()) }
        row("Text") { best(text()) }
        row("Pace") {
            if (!complete) return@row null
            val findings = episodes.map { episode ->
                val name = "${episode.season}/e${episode.number}"
                attempt {
                    val routes = requireNotNull(normalRoutes(episode))
                    val median = PaceReport.select(routes)[1].elapsedMs
                    val target = requireNotNull(episode.targetMs)
                    require(!target.isEmpty() && target.first >= 0)
                    if (median in target) Finding(Level.PASS, "All ${episodes.size} episodes within target")
                    else Finding(Level.WARN, "$name median $median ms outside $target ms")
                } ?: Finding(Level.FAIL, "$name missing or invalid pace data")
            }
            findings.maxBy { it.level }
        }
        row("Skills") { best(skills()) }

        val current = attempt { input?.current() } == true
        var failed = false
        for ((name, finding) in rows) {
            val result = if (current) finding else Finding(Level.FAIL, "No current inputs")
            write("$name | ${result.level.name.lowercase()} | ${result.summary}")
            if (result.level == Level.FAIL) failed = true
        }
        write("Elapsed | ${(nanoTime() - start) / 1_000_000} ms")
        return if (failed) 1 else 0
    }

    // The producer orders equally severe findings and supplies short, spoiler-free local summaries.
    private fun best(findings: List<Finding>?): Finding? {
        if (findings == null || findings.any { finding ->
                val text = finding.summary
                text.length !in 1..80 || text.isBlank() || text.any { it !in ' '..'~' || it == '|' }
            }
        ) return null
        return findings.maxByOrNull { it.level }
    }

    private inline fun <T> attempt(read: () -> T?): T? = try {
        read()
    } catch (interrupted: InterruptedException) {
        Thread.currentThread().interrupt()
        throw interrupted
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun validId(id: String): Boolean = id.length <= 48 && slug.matches(id)

    private val slug = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    private val seasons = 2_000
}
