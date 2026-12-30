package studio.desk

import studio.engine.vm.Input
import studio.engine.world.Status
import studio.kernel.SourceRef
import studio.sim.DeskBook
import studio.sim.DeskFrame
import studio.sim.DeskRoad
import studio.sim.DeskRun

/** The hands at the desk. A run is for one thread at a time: [DeskRobot] is the only one that plays. */
internal class DeskPlay(
    book: DeskBook,
    private val title: String,
) {
    private val pen = DeskPen(book)
    private val run: DeskRun get() = pen.book.run

    /** The files that the page may ask for, by their names. */
    val media: Map<String, Medium> get() = pen.table.media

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
        val ref =
            run.frame.lines.now
                .copy(line = number)
        val words =
            when (run.to(ref)) {
                DeskRoad.THERE -> ""
                DeskRoad.NONE -> "No road leads to line $number" + run.lacking(ref)?.let(::lacking).orEmpty()
                DeskRoad.GAVE_UP -> "No road found to line $number, but there may be one: the search ended early"
            }
        val refused = run.refused.joinToString()
        return view(if (refused.isEmpty()) words else "$words · A fault to report, the engine refused: $refused")
    }

    private fun lacking(answer: SourceRef) =
        ": the answer on line ${answer.line} points at something the player does not have by then. " +
            "Bring it to him before that, or let the answer point at something else"

    /** What the writer has to know before the first move. */
    fun open(): DeskView =
        view(
            pen.book.stuck
                ?.let { "Nobody can play episode $it to its end yet. This one begins as if somebody had" }
                .orEmpty(),
        )

    /** The answers that are missing among those he can give, each by its line. */
    private fun shut(): String =
        run.shut.joinToString(" · ") {
            "The answer on line ${it.line} cannot be given here yet: the player does not have what it points at"
        }

    /** Forces a flag to the other side. What is answered on this road may still set it again. */
    fun flip(index: Int): DeskView {
        val flag = run.flags.getOrNull(index) ?: return view()
        val on = flag !in run.frame.step.world.flags
        val whole = run.force(flag, on)
        val words =
            when {
                (flag in run.frame.step.world.flags) != on -> {
                    "An answer on this road sets ${flag.value}, so it cannot be off here"
                }

                whole -> {
                    ""
                }

                else -> {
                    "With this flag the road ends at line ${run.frame.lines.now.line}. Flip it back and the desk returns"
                }
            }
        return view(words)
    }

    /** Shows what the file would say with this touch. Nothing is written yet. */
    fun point(touch: Touch): DeskView {
        pen.point(touch)
        return view()
    }

    /** The hand lets go of what it pointed at. */
    fun drop(): DeskView {
        pen.drop()
        return view()
    }

    /** Whoever has just bound a thing that comes too late hears it now and not from a player. */
    fun write(): DeskView = view(listOf(pen.write(), shut()).filter { it.isNotEmpty() }.joinToString(". "))

    fun undo(): DeskView = view(pen.undo())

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
                pen.view(),
            ),
            talk(frame.step.world.status),
            message.ifEmpty(::shut),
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
        return talk.view(question)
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
