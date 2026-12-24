package studio.engine.save

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.hasText
import studio.kernel.ThreadId
import studio.script.model.ir.Target

/** A failed text search replays as a miss. An empty reference without a sequence cannot select anything. */
internal object SavedJournal : KSerializer<Journal> {
    private val codec = Journal.serializer()
    override val descriptor = codec.descriptor

    override fun serialize(
        encoder: Encoder,
        value: Journal,
    ) {
        val inputs =
            value.inputs.map { input ->
                when {
                    input is Input.Submit && input.target.hasText() -> {
                        Input.Submit(input.interaction, Target.Message(ThreadId("unmatched"), ""))
                    }

                    input is Input.Act && input.target.hasText() -> {
                        throw kotlinx.serialization.SerializationException("Unresolved action in journal")
                    }

                    else -> {
                        input
                    }
                }
            }
        codec.serialize(encoder, Journal(inputs.toPersistentList()))
    }

    override fun deserialize(decoder: Decoder): Journal = codec.deserialize(decoder)
}
