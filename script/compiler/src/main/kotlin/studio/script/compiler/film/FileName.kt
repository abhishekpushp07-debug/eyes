package studio.script.compiler.film

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import studio.kernel.AssetId
import studio.kernel.Outcome

/** The name of a file in a row that only the compiler reads. The module of the packed types keeps its own to itself. */
internal object FileName : KSerializer<AssetId> {
    override val descriptor = PrimitiveSerialDescriptor("studio.kernel.AssetId", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): AssetId {
        val name = decoder.decodeString()
        val id = AssetId.of(name)
        require(id is Outcome.Ok) { "'$name' cannot name a file: small letters, digits and single dashes" }
        return id.value
    }

    override fun serialize(
        encoder: Encoder,
        value: AssetId,
    ) = encoder.encodeString(value.value)
}
