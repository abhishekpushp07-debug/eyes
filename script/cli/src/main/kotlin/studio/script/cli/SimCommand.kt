package studio.script.cli

import studio.script.cli.round.RobotsCall
import studio.script.cli.round.ThroughReport
import studio.sim.SimRequest
import studio.sim.SimSummary

internal class SimCommand(
    private val robots: (RobotsCall, (String) -> Unit) -> Int = { _, _ -> USAGE },
    private val simulate: (SimRequest) -> SimSummary,
) {
    fun run(
        arguments: List<String>,
        output: (String) -> Unit,
    ): Int {
        val title = arguments.firstOrNull()?.takeIf { it.isNotBlank() && !it.startsWith('-') } ?: return USAGE
        val options = options(arguments) ?: return USAGE
        if (THROUGH in options) return robots(seasons(title, options) ?: return USAGE, output)
        if (options.keys.any(ofRobots::contains)) return USAGE
        val result = simulate(request(title, options, EPISODE, RUNS) ?: return USAGE)
        result.lines().forEach(output)
        return if (result.successful) SUCCESS else CONTENT_ERROR
    }

    /** Whole seasons up to one episode, or only one episode: together they would mean nothing. */
    private fun seasons(
        title: String,
        options: Map<String, String>,
    ): RobotsCall? {
        if (EPISODE in options) return null
        if (AGAIN in options) return again(title, options)
        val request = request(title, options, THROUGH, ThroughReport.ENOUGH) ?: return null
        val closed = options[CLOSED]?.split(',')?.toSet().orEmpty()
        return RobotsCall(request, closed, options[OUT])
    }

    /** The one season that a report names by its seed. Every other option belongs to many seasons. */
    private fun again(
        title: String,
        options: Map<String, String>,
    ): RobotsCall? {
        if (options.keys != setOf(THROUGH, AGAIN)) return null
        val call = mapOf(THROUGH to options.getValue(THROUGH), SEED to options.getValue(AGAIN))
        return request(title, call, THROUGH, NONE.inc())?.let { RobotsCall(it, again = true) }
    }

    /** [last] names the option that says after which episode it stops. */
    private fun request(
        title: String,
        options: Map<String, String>,
        last: String,
        usual: Int,
    ): SimRequest? {
        val runs = (options["--runs"] ?: "$usual").toIntOrNull()?.takeIf { it > NONE } ?: return null
        val seed = (options[SEED] ?: "1").toLongOrNull() ?: return null
        val episode = options[last]?.let { it.toIntOrNull()?.takeIf { n -> n > NONE } ?: return null }
        return SimRequest(title, runs, seed, episode)
    }

    private fun options(args: List<String>): Map<String, String>? {
        val pairs = args.drop(ONE).chunked(PAIR)
        val options = pairs.filter { it.size == PAIR }.associate { (key, value) -> key to value }
        return options.takeIf { it.size == pairs.size && it.keys.all(valid::contains) }
    }

    private companion object {
        const val EPISODE = "--episode"
        const val THROUGH = "--through"
        const val CLOSED = "--closed"
        const val OUT = "--out"
        const val AGAIN = "--again"
        const val SEED = "--seed"
        const val RUNS = 400
        const val PAIR = 2
        const val NONE = 0
        const val ONE = 1
        val ofRobots = setOf(CLOSED, OUT, AGAIN)
        val valid = ofRobots + setOf("--runs", SEED, EPISODE, THROUGH)
    }
}
