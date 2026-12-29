package studio.desk

import studio.engine.vm.Input
import studio.engine.world.Status
import studio.sim.DeskFrame
import studio.sim.DeskRoad
import studio.sim.DeskRun

/** The hands at the desk. A run is for one thread at a time: [DeskRobot] is the only one that plays. */
internal class DeskPlay(
    private val run: DeskRun,
    private val title: String,
) {
    /** The moves so far and, after steps back, those that lie ahead. */
    private var road = emptyList<Input>()

    /** Takes the last move back. The road ahead stays, so [forth] plays it again. */
    fun back(): DeskView {
        run.back()
        return view()
    }

    fun forth(): DeskView {
        val frame = run.frame
        val next = road.getOrNull(frame.journal.size)
        return answer(frame.moves.indexOfFirst { it.input == next })
    }

    fun answer(move: Int): DeskView {
        if (move in run.frame.moves.indices) run.play(move)
        return view()
    }

    /** Goes to a line of the script, counted from zero. */
    fun go(line: Int): DeskView {
        val number = line.inc()
        val words =
            when (
                run.to(
                    run.frame.lines.now
                        .copy(line = number),
                )
            ) {
                DeskRoad.THERE -> ""
                DeskRoad.NONE -> "No road leads to line $number"
                DeskRoad.GAVE_UP -> "No road found to line $number, but there may be one: the search ended early"
            }
        val refused = run.refused.joinToString()
        return view(if (refused.isEmpty()) words else "$words · A fault to report, the engine refused: $refused")
    }

    /** Forces a flag to the other side. An answer on this road may still set it again. */
    fun flip(index: Int): DeskView {
        val flag = run.flags.getOrNull(index) ?: return view()
        val on = flag !in run.frame.step.world.flags
        run.force(flag, on)
        val kept = (flag in run.frame.step.world.flags) == on
        return view(if (kept) "" else "An answer on this road sets ${flag.value}, so it cannot be off here")
    }

    fun view(message: String = ""): DeskView {
        val frame = run.frame
        if (road.take(frame.journal.size) != frame.journal) road = frame.journal
        val held =
            frame.step.world.inventory.pins.keys
                .sortedBy { it.value }
        return DeskView(
            title,
            DeskLists(
                script(frame),
                frame.moves.mapIndexed { index, move -> Line(move.label, "${index.inc()}", Look.SEEN) },
                flags(frame),
                held.map { Line(run.title(it), it.value, Look.SEEN) },
            ),
            talk(frame.step.world.status),
            message,
            busy = false,
        )
    }

    private fun talk(status: Status): Talk {
        val talk = run.talk
        val question =
            when (status) {
                Status.ENDED -> "The episode has ended"
                Status.FAULTED -> "The engine stopped here with a fault"
                Status.RUNNING -> talk.question ?: "What comes next"
            }
        return Talk(talk.place, talk.rows.map { Row(it.side, it.text, it.name, it.time) }, question)
    }

    private fun script(frame: DeskFrame): List<Line> {
        val now = frame.lines.now
        val new =
            frame.lines.played
                .filter { it.file == now.file }
                .mapTo(mutableSetOf()) { it.line }
        val seen =
            frame.lines.road
                .filter { it.file == now.file }
                .mapTo(mutableSetOf()) { it.line }
        return run.script.mapIndexed { index, text ->
            val number = index.inc()
            val look =
                when (number) {
                    now.line -> Look.NOW
                    in new -> Look.NEW
                    in seen -> Look.SEEN
                    else -> Look.REST
                }
            Line(text, "$number", look)
        }
    }

    private fun flags(frame: DeskFrame): List<Line> =
        run.flags.map { flag ->
            val on = flag in frame.step.world.flags
            val forced = flag in frame.forced
            val look =
                if (forced) {
                    Look.NEW
                } else if (on) {
                    Look.SEEN
                } else {
                    Look.REST
                }
            Line(if (forced) "${flag.value} · by hand" else flag.value, if (on) "on" else "off", look)
        }
}
