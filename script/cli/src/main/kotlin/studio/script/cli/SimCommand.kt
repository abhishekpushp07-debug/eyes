package studio.script.cli

import studio.sim.SimRequest
import studio.sim.SimSummary

internal class SimCommand(
    private val simulate: (SimRequest) -> SimSummary,
) {
    fun run(
        arguments: List<String>,
        output: (String) -> Unit,
    ): Int {
        val request = parse(arguments) ?: return USAGE
        val result = simulate(request)
        result.lines().forEach(output)
        return if (result.successful) ZERO else ONE
    }

    private fun parse(args: List<String>): SimRequest? {
        val title = args.firstOrNull()?.takeIf { it.isNotBlank() && !it.startsWith('-') } ?: return null
        val options = options(args) ?: return null
        val runs = (options["--runs"] ?: "400").toIntOrNull()?.takeIf { it > ZERO } ?: return null
        val seed = (options["--seed"] ?: "1").toLongOrNull() ?: return null
        val episode = options["--episode"]?.let { it.toIntOrNull()?.takeIf { n -> n > ZERO } ?: return null }
        return SimRequest(title, runs, seed, episode)
    }

    private fun options(args: List<String>): Map<String, String>? {
        if (args.size % TWO == ZERO) return null
        val options = mutableMapOf<String, String>()
        for (i in ONE until args.size step TWO) {
            val key = args[i]
            if (key !in valid || options.put(key, args[i + ONE]) != null) return null
        }
        return options
    }

    private companion object {
        const val USAGE = 2
        val valid = setOf("--runs", "--seed", "--episode")
    }
}

private const val ONE = 1
private const val TWO = 2
private const val ZERO = 0
