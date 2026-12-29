package studio.surfaces

import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.Nothing
import studio.script.model.ir.Presentation
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.cross.GatherBoard
import studio.surfaces.cross.GatherBoard.Identity
import studio.surfaces.cross.PickerJournal

/** One stack-only question occurrence. The journal owner and UI executor outlive every reading. */
internal class SessionStack(
    private val session: TitleSession,
    private val interaction: Int,
    private val owner: () -> PickerJournal?,
    private val reserve: (Send) -> (Boolean) -> Unit,
) {
    data class Send(val id: Identity, val input: Input.Submit)

    private fun target(keys: Collection<String>): Target? {
        if (keys.isEmpty()) return Nothing
        return SetOf(keys.map { key ->
            val id = key.substringAfter(':', "")
            when (key.substringBefore(':')) {
                "pin" -> Target.Pin(PinId.of(id).getOrNull() ?: return null)
                "file" -> Target.File(AssetId.of(id).getOrNull() ?: return null)
                else -> return null
            }
        })
    }

    private fun current(frame: SessionState) = session.state.value === frame && frame.decisionContext != null &&
        frame.interaction?.let { it.index == interaction && it.present == Presentation.TOOL } == true

    fun gather(view: StackBoard.View, frame: SessionState, label: (String) -> String, count: (Int) -> String):
        ReadingA11y.Reading? {
        val journal = view.owner
        fun live() = owner() === journal && current(frame)
        return view.gatherMounted(::live, label, count) { answer ->
            val target = when (answer) {
                GatherBoard.Nothing -> Nothing
                is GatherBoard.SetOf -> target(answer.items)
            }
            if (target == null || !live()) false else journal.handoff { id ->
                val send = Send(id, Input.Submit(interaction, target))
                val completed = reserve(send)
                session.playFrom(frame, send.input) { accepted, _ ->
                    completed(accepted)
                }
            }
        }
    }

    /** Reconstruct only from the reserved image. No provider, picker or session action during recovery. */
    private fun pending(journal: PickerJournal): Send? {
        val id = journal.submission ?: return null
        val target = target(journal.board.chips) ?: return null
        return Send(id, Input.Submit(interaction, target))
    }

    val pending get() = owner()?.let(::pending)

    fun receipt(saved: StackSave): Boolean {
        val journal = owner() ?: return false
        return pending(journal) == saved.send && journal.submissionReceipt(saved.send.id, saved.accepted)
    }

    fun acknowledge(send: Send): Boolean {
        val journal = owner() ?: return false
        return pending(journal) == send && journal.acknowledgeSubmission(send.id)
    }
}
