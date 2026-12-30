package studio.engine.save

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.UNMATCHED
import studio.engine.vm.hasText
import studio.engine.vm.table
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.Target
import studio.script.model.story.Order

/** What nobody took is kept as a miss and no more. Only a table and a composed paper come back to him as he left them. */
internal object SavedJournal : KSerializer<Journal> {
    private val codec = Journal.serializer()
    override val descriptor = codec.descriptor

    override fun serialize(
        encoder: Encoder,
        value: Journal,
    ) {
        if (value.inputs.any { it is Input.Act && it.target !is Target.Against && it.target.hasText() }) {
            throw SerializationException("Unresolved action in journal")
        }
        val inputs = value.inputs.map { if (it is Input.Submit && it.isForgotten()) it.missed() else it }
        codec.serialize(encoder, Journal(inputs.toPersistentList()))
    }

    override fun deserialize(decoder: Decoder): Journal = codec.deserialize(decoder)

    /** The first two formats kept an argument as it was made, words and all, to weigh it again. */
    private fun Input.Submit.isForgotten(): Boolean {
        // The words of an order are names of the scene. It is the answer itself, and a later chapter asks who stood where.
        if ((target as? Target.Sequence)?.let(Order::of) != null) return false
        val words = target.hasText() && (option != null || target !is Target.Against)
        return words || (option == Input.UNANSWERED && target.table() == null && target !is ClauseTarget)
    }

    private fun Input.Submit.missed(): Input = Input.Submit(interaction, UNMATCHED, option = Input.UNANSWERED)
}
