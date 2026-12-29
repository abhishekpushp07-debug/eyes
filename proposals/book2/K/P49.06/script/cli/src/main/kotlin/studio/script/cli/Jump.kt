package studio.script.cli

import studio.sim.route.Arrival
import studio.sim.route.FlagSite
import studio.sim.route.GuardCheck
import studio.sim.route.RouteFinder
import studio.sim.route.RoutePack
import studio.sim.route.RouteResult

// One opaque result per completed episode in season order.
internal data class Past(val finished: List<String>, val flags: Set<String>)

internal data class Step<S : Any>(
    val state: S,
    val lines: List<Int>,
    val checks: Map<Int, GuardCheck> = emptyMap(),
) {
    fun arrival() = Arrival(state, lines.toSet(), checks)
}

internal sealed interface LocalSlot {
    data object Ordinary : LocalSlot

    class Rehearsal(
        val title: String,
        val episode: Int,
        val carry: Past,
        val journal: List<String>,
        val visible: List<Int>,
        val pending: List<Int>,
    ) : LocalSlot
}

internal enum class Effect {
    SYNC, MAP_EVENT, QUEUE_ACHIEVEMENT;

    fun attempt(slot: LocalSlot, localProbe: (Effect) -> Unit): Boolean {
        if (slot !== LocalSlot.Ordinary) return false
        localProbe(this)
        return true
    }
}

internal class Jump<S : Any>(
    val title: String,
    private val episode: Int,
    campaign: List<Past>,
    private val setters: List<FlagSite>,
    private val start: (Past) -> Step<S>,
    private val moves: (S) -> List<String>,
    private val advance: (S, String) -> Step<S>,
    private val maxFrames: Int = 50_000,
) {
    private val valid = campaign.filter { it.finished.size == episode - 1 }

    private fun routes(order: List<Past>) = RoutePack(
        order, setters, { start(it).arrival() }, moves, { s, input -> advance(s, input).arrival() }, maxFrames,
    )

    fun play(args: List<String>, past: Past?, write: (String) -> Unit): LocalSlot.Rehearsal? {
        val match = if (args.size == 3 && args[0] == "play" && args[1] == "--at") {
            Regex("e([1-9][0-9]*):([1-9][0-9]*)").matchEntire(args[2])
        } else null
        val day = match?.groupValues?.get(1)?.toIntOrNull()
        val line = match?.groupValues?.get(2)?.toIntOrNull()
        if (day == null || line == null) {
            write("Use play --at e4:121 with positive episode and line numbers.")
            return null
        }
        return at(day, line, past, write)
    }

    fun at(day: Int, line: Int, past: Past?, write: (String) -> Unit): LocalSlot.Rehearsal? {
        if (day != episode || day <= 0 || line <= 0 || (past != null && past !in valid)) {
            write("Check the episode, line and campaign past.")
            return null
        }
        return when (val route = RouteFinder.to(routes(valid), line, past)) {
            is RouteResult.Found -> replay(route, line) ?: run {
                write("Replay disagrees with the route. Rebuild the pinned episode.")
                null
            }
            is RouteResult.Blocked -> {
                write(route.condition)
                for (site in route.needs) write("Check ${site.flag} at e${site.episode}:${site.line}.")
                if (!route.limited && past != null) offer(past, line, write)
                null
            }
        }
    }

    private fun offer(past: Past, line: Int, write: (String) -> Unit) {
        val nearest = valid.distinct().filterNot { it == past }.sortedBy { other ->
            past.finished.indices.count { past.finished[it] != other.finished[it] } +
                (past.flags - other.flags).size + (other.flags - past.flags).size
        }
        when (val alternative = RouteFinder.to(routes(nearest), line, null)) {
            is RouteResult.Found -> if (replay(alternative, line) != null) {
                write("Try campaign past ${valid.indexOf(alternative.carry) + 1}.")
            }
            is RouteResult.Blocked -> if (alternative.limited) write(alternative.condition)
        }
    }

    // Keep the input producing the target. Only the director's visibility cursor stops early.
    private fun replay(route: RouteResult.Found<String, Past>, line: Int): LocalSlot.Rehearsal? {
        var step = start(route.carry)
        val visible = mutableListOf<Int>()
        for (input in route.inputs) {
            if (line in step.lines || input !in moves(step.state)) return null
            visible.addAll(step.lines)
            step = advance(step.state, input)
        }
        val index = step.lines.indexOf(line)
        if (index < 0) return null
        visible.addAll(step.lines.take(index))
        val carry = Past(route.carry.finished.toList(), route.carry.flags.toSet())
        return LocalSlot.Rehearsal(title, episode, carry, route.inputs.toList(), visible, step.lines.drop(index))
    }
}
