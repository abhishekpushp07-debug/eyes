package studio.script.cli

import studio.sim.route.Arrival
import studio.sim.route.FlagSite
import studio.sim.route.GuardCheck
import studio.sim.route.RouteFinder
import studio.sim.route.RoutePack
import studio.sim.route.RouteResult

// One opaque result per completed episode in season order.
internal data class Past(val finished: List<String>, val flags: Set<String>) {
    fun snapshot() = Past(finished.toList(), flags.toSet())
}

internal data class Step<S : Any>(
    val revision: PlayDraft.Revision,
    val carry: Past,
    val state: S,
    val lines: List<Int>,
    val checks: Map<Int, GuardCheck> = emptyMap(),
) {
    fun arrival() = Arrival(state, lines.toSet(), checks)
    fun observation() = state to lines
}

internal sealed interface LocalSlot {
    data object Ordinary : LocalSlot

    class Rehearsal(
        val title: String,
        val episode: Int,
        val revision: PlayDraft.Revision,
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

// One serialized caller owns all jumps for a title and episode, including retained link callbacks.
internal class JumpSelection(private val matches: (PlayDraft.Revision) -> Boolean) {
    private var current: PlayDraft.Revision? = null

    fun retire() {
        current = null
    }

    fun enroll(generation: String, packDigest: String, lines: List<Int?>): PlayDraft.Revision {
        retire()
        val revision = PlayDraft.Revision(generation, packDigest, lines)
        if (revision.valid) current = revision
        return revision
    }

    fun selected(): PlayDraft.Revision? {
        val pin = current ?: return null
        val live = matches(pin)
        if (current !== pin) return null
        if (!live) retire()
        return current
    }
}

internal class Jump<S : Any>(
    val title: String,
    private val episode: Int,
    campaign: List<Past>,
    private val setters: List<FlagSite>,
    private val revision: PlayDraft.Revision,
    private val selected: () -> PlayDraft.Revision?,
    private val start: (Past) -> Step<S>,
    private val moves: (S) -> List<String>,
    private val advance: (Past, S, String) -> Step<S>,
    private val maxFrames: Int = 50_000,
) {
    private val valid = campaign.filter { it.finished.size == episode - 1 }.map(Past::snapshot)

    private class Changed : RuntimeException()
    private var retired = false

    private fun live() {
        if (retired || !revision.valid || selected() !== revision) {
            retired = true
            throw Changed()
        }
    }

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
        val pinned = past?.let { requested -> valid.firstOrNull { it == requested } }
        if (day != episode || day <= 0 || line <= 0 || (past != null && pinned == null)) {
            write("Check the episode, line and campaign past.")
            return null
        }
        return try {
            search(valid, line, pinned) { blocked ->
                write(blocked.condition)
                for (site in blocked.needs) write("Check ${site.flag} at e${site.episode}:${site.line}.")
                if (!blocked.limited && pinned != null) offer(pinned, line, write)
            }
        } catch (_: Changed) {
            write("Replay disagrees with the route. Rebuild the pinned episode.")
            null
        }
    }

    private fun offer(past: Past, line: Int, write: (String) -> Unit) {
        val nearest = valid.distinct().filterNot { it == past }.sortedBy { other ->
            past.finished.indices.count { past.finished[it] != other.finished[it] } +
                (past.flags - other.flags).size + (other.flags - past.flags).size
        }
        val alternative = search(nearest, line, null) { if (it.limited) write(it.condition) } ?: return
        write("Try campaign past ${valid.indexOf(alternative.carry) + 1}.")
    }

    private fun search(
        order: List<Past>,
        line: Int,
        past: Past?,
        blocked: (RouteResult.Blocked) -> Unit,
    ): LocalSlot.Rehearsal? {
        live()
        lateinit var carry: Past
        lateinit var opening: Pair<S, List<Int>>
        // Equal continuations can reveal different batches. Keep one trace per edge of the current carry.
        val edges = mutableMapOf<Pair<S, String>, Pair<S, List<Int>>>()
        fun checked(step: Step<S>): Step<S> {
            live()
            if (step.revision !== revision || step.carry != carry) throw Changed()
            return step.copy(lines = step.lines.toList())
        }
        fun choices(state: S) = moves(state).also { live() }
        val pack = RoutePack(
            order, setters,
            start = {
                carry = it
                edges.clear()
                val step = checked(start(carry))
                opening = step.observation()
                step.arrival()
            },
            moves = ::choices,
            advance = { state, input ->
                val step = checked(advance(carry, state, input))
                edges[state to input] = step.observation()
                step.arrival()
            },
            maxFrames = maxFrames,
        )
        val route = RouteFinder.to(pack, line, past)
        if (route is RouteResult.Blocked) {
            blocked(route)
            return null
        }
        check(route is RouteResult.Found)
        if (route.carry != carry) throw Changed()
        var step = checked(start(carry))
        if (opening != step.observation()) throw Changed()
        val visible = mutableListOf<Int>()
        for (input in route.inputs) {
            if (line in step.lines || input !in choices(step.state)) throw Changed()
            visible.addAll(step.lines)
            val expected = edges[step.state to input]
            step = checked(advance(carry, step.state, input))
            if (expected != step.observation()) throw Changed()
        }
        // Keep the input producing the target. Only the director's visibility cursor stops early.
        val index = step.lines.indexOf(line)
        if (index < 0) throw Changed()
        visible.addAll(step.lines.take(index))
        return LocalSlot.Rehearsal(
            title, episode, revision, carry.snapshot(), route.inputs.toList(), visible.toList(), step.lines.drop(index),
        )
    }
}
