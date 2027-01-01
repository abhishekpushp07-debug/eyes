package studio.engine.session

import java.util.concurrent.atomic.AtomicReference
import studio.engine.director.DirectorSnapshot
import studio.engine.director.OutcomeStage
import studio.engine.director.RevealLoop
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.ir.OutcomePoint
import studio.script.model.ir.EpisodePack

/** One owner per staged loop. Only the composer's send callback may reserve a line. */
internal class StageSender(
    private val loop: RevealLoop,
    private val pack: EpisodePack,
    journal: Journal,
    world: World,
    delays: Map<OutcomePoint, Long> = emptyMap(),
) {
    class Row(val journal: Journal, val world: World)
    class Request(val focus: Any)
    private class Slot(val row: Row, val pending: Request? = null, val retired: Boolean = false)

    private val schedule = delays.toMap()
    private val slot = AtomicReference(Slot(Row(journal, world)))
    val row: Row get() = slot.get().row

    fun reserve(expected: Row): Request? {
        val focus = loop.sendFocus
        val before = slot.get()
        if (before.retired || before.row !== expected || before.pending?.focus === focus) return null
        val request = Request(focus)
        return request.takeIf { slot.compareAndSet(before, Slot(expected, request)) }
    }

    fun discard(request: Request) {
        val before = slot.get()
        if (before.pending === request) slot.compareAndSet(before, Slot(before.row))
    }

    fun retire(): Row = slot.updateAndGet { Slot(it.row, retired = true) }.row

    class Handoff(val row: Row, val screen: DirectorSnapshot)

    // Final capture only. An already posted command either published before this cut or loses its claim.
    fun handoff(): Handoff = loop.checkpoint { screen, _, _ ->
        val last = slot.getAndUpdate { Slot(it.row, retired = true) }
        check(!last.retired)
        Handoff(last.row, screen)
    }

    suspend fun submit(request: Request): Boolean {
        val reserved = slot.get()
        if (reserved.pending !== request) return false
        // Claim before suspending. Late discard or duplicate delivery cannot cancel the writer.
        val writing = Slot(reserved.row, Request(request.focus))
        if (!slot.compareAndSet(reserved, writing)) return false
        try {
            val before = writing.row
            val input = Input.Send
            val step = Vm.applyRecorded(pack, before.world, input).getOrNull() ?: return false
            if (step.world.fault != null || step.world === before.world) return false
            val next = Slot(Row(before.journal.append(input, before.world, step), step.world))
            return loop.stagedStep(step, OutcomeStage(next.row.journal, schedule)) {
                // The mailbox holds the playback lock across this check and publication.
                loop.sendFocus === request.focus && slot.compareAndSet(writing, next)
            }
        } finally {
            // Compete with an in-flight commit. Never undo a swap or revive a retired owner.
            slot.compareAndSet(writing, Slot(writing.row))
        }
    }
}
