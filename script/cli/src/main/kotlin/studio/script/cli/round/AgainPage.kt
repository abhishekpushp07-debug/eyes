package studio.script.cli.round

import studio.sim.SeasonAgain
import studio.sim.SimRequest

/** The one season for whoever mends the title, with the command that shows where it stands. No word of the story. */
internal fun SeasonAgain.page(
    request: SimRequest,
    journal: String,
): List<String> =
    buildList {
        val last = evenings.last()
        add("${request.title}, the season of seed ${request.seed}")
        for (evening in evenings) if (stuck == null || evening != last) add("$evening came to its end")
        stuck?.let { add("$last stood still${it.line.place()}: ${it.why}") }
        apart?.let { add("${it.episode} went on differently${it.line.place()} after the phone was put down") }
        if (stuck == null && apart == null) add(OTHER)
        add("`studioc step ${request.title} ${evenings.size} --journal $journal` shows it")
    }

private const val OTHER = "Nothing is wrong with it. If a report named it, the title has been changed since then"

private fun Int?.place() = this?.let { " on line $it" }.orEmpty()
