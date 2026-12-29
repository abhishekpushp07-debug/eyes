package studio.engine.vm

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.BufferUnderflowException

import studio.engine.vm.ForeseenPlan.Chosen
import studio.engine.vm.ForeseenPlan.State
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ForeseenIssue.Pick

/** One segment of sends and choices, using the same pure VM transition for play and replay. */
internal class ForeseenChoices(
    private val plan: ForeseenPlan,
    private val send: (World) -> Step? = { null },
    private val apply: (World, Input.Choose) -> Step?,
) {
    companion object {
        /** The caller supplies a verified pack and the trusted issue from that lowering. */
        fun bind(plan: ForeseenPlan, pack: EpisodePack): ForeseenChoices? {
            if (!plan.matches(pack.header.contentHash)) return null
            return ForeseenChoices(
                plan,
                { world -> Vm.apply(pack, world, Input.Send).getOrNull() },
                { world, choice -> Vm.apply(pack, world, choice).getOrNull() },
            )
        }
    }

    private val binding = Any()

    class Frame internal constructor(
        internal val binding: Any,
        val state: State<Step>,
        val journal: Journal,
        val emitted: List<Emit>,
        val visited: List<Int>,
    ) {
        val step: Step get() = state.world
    }

    fun open(initial: Step): Frame = Frame(binding, plan.begin(initial), Journal(), initial.emits, initial.visited)

    /** Publish only the final boundary, retaining output from every intermediate transition. */
    fun choose(frame: Frame, input: Input.Choose): Frame? = accept(frame, input)

    fun accept(frame: Frame, input: Input): Frame? {
        if (frame.binding !== binding) return null
        var state = frame.state
        var journal = frame.journal
        val emitted = mutableListOf<Emit>()
        val visited = mutableListOf<Int>()
        val automaticSites = mutableSetOf<Int>()
        var entry: ForeseenPlan.Entry? = when (input) {
            is Input.Choose -> Chosen(Pick(input.interaction, input.option))
            Input.Send -> null
            else -> return null
        }
        while (true) {
            val before = state.world
            if (entry == null) {
                if (before.block != Block.NeedsSend || before.world.pending.interaction != null) return null
                state = plan.continueAfterSend(state) { step -> send(step.world).acceptedAfter(step) } ?: return null
                journal = journal.append(Input.Send)
            } else {
                val ask = (before.block as? Block.NeedsChoice)?.interaction ?: return null
                if (ask != before.world.pending.interaction) return null
                val choice = Input.Choose(ask, entry.pick.option)
                state = plan.advance(state, ask, entry) { step, _ ->
                    apply(step.world, choice).acceptedAfter(step)
                } ?: return null
                journal = journal.append(choice)
            }
            val after = state.world
            if (after.block == Block.NeedsSend && after.world.pending.interaction != null) return null
            emitted.addAll(after.emits)
            visited.addAll(after.visited)
            val next = (after.block as? Block.NeedsChoice)?.interaction ?: break
            if (next != after.world.pending.interaction) return null
            entry = plan.automatic(state, next) ?: break
            // A linked cycle must not monopolise the input thread.
            if (!automaticSites.add(next)) return null
        }
        return Frame(
            binding,
            state,
            journal,
            java.util.Collections.unmodifiableList(emitted),
            java.util.Collections.unmodifiableList(visited),
        )
    }

    private fun Step?.acceptedAfter(before: Step): Step? =
        this?.takeUnless { it.block == Block.Faulted || it.world === before.world }

    /** Saved automatic inputs are evidence, never additional player actions. */
    fun replay(initial: Step, saved: Journal): Frame? {
        var frame = open(initial)
        var index = 0
        while (index < saved.inputs.size) {
            frame = accept(frame, saved.inputs[index]) ?: return null
            while (index < frame.journal.inputs.size) {
                if (saved.inputs.getOrNull(index) != frame.journal.inputs[index]) return null
                index++
            }
        }
        return frame
    }

    // The host pins the publication independently of the save. No key means memory-only play.
    private fun header(): ByteArray? {
        val key = plan.publication?.takeIf { it.isNotBlank() } ?: return null
        if (plan.contentHash.length > 256 || key.length > 256) return null
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeInt(0x46534A02)
            it.writeUTF(plan.contentHash)
            it.writeUTF(key)
            // Include even rules beyond the saved cursor. Lowering order is immaterial.
            it.writeInt(plan.links.size)
            for (link in plan.links.sortedBy { rule -> rule.implied.interaction }) {
                it.writeInt(link.earlier.interaction)
                it.writeInt(link.earlier.option)
                it.writeInt(link.implied.interaction)
                it.writeInt(link.implied.option)
            }
        }
        return bytes.toByteArray()
    }

    fun save(frame: Frame): ByteArray? {
        if (frame.binding !== binding) return null
        val bytes = ByteArrayOutputStream()
        val answers = frame.state.journal.iterator()
        DataOutputStream(bytes).use { out ->
            out.write(header() ?: return null)
            out.writeInt(frame.journal.inputs.size)
            for (input in frame.journal.inputs) {
                when (input) {
                    Input.Send -> out.writeByte(0)
                    is Input.Choose -> {
                        if (!answers.hasNext()) return null
                        val entry = answers.next()
                        if (entry.pick != Pick(input.interaction, input.option)) return null
                        out.writeByte(if (entry is ForeseenPlan.Foreseen) 2 else 1)
                        out.writeInt(input.interaction)
                        out.writeInt(input.option)
                        if (entry is ForeseenPlan.Foreseen) {
                            out.writeInt(entry.cause.interaction)
                            out.writeInt(entry.cause.option)
                        }
                    }
                    else -> return null
                }
            }
        }
        return if (answers.hasNext()) null else bytes.toByteArray()
    }

    /** Recompute every cause with the pure reducer. Publish only after canonical byte equality. */
    fun resume(initial: Step, saved: ByteArray): Frame? {
        val expected = header() ?: return null
        val source = ByteBuffer.wrap(saved)
        var journal = Journal()
        try {
            for (byte in expected) if (source.get() != byte) return null
            val count = source.int
            if (count !in 0..source.remaining()) return null
            repeat(count) {
                val input = when (val tag = source.get().toInt()) {
                    0 -> Input.Send
                    1, 2 -> {
                        val choice = Input.Choose(source.int, source.int)
                        if (tag == 2) source.getLong() // Skip untrusted cause until canonical comparison.
                        choice
                    }
                    else -> return null
                }
                journal = journal.append(input)
            }
            if (source.hasRemaining()) return null
        } catch (_: BufferUnderflowException) {
            return null
        }
        val restored = replay(initial, journal) ?: return null
        return restored.takeIf { saved.contentEquals(save(it)) }
    }
}
