package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId

/** Table "papers", read once for each pack. A broken record costs its own page and no other. */
public val PAPERS: StoryTable<Map<AssetId, PaperSheet>> = StoryTable(PaperTable.NAME, PaperRecords)

private object PaperRecords : KSerializer<Map<AssetId, PaperSheet>> {
    private val records = JsonObject.serializer()
    override val descriptor: SerialDescriptor = records.descriptor

    override fun deserialize(decoder: Decoder): Map<AssetId, PaperSheet> =
        PaperTable.read(decoder.decodeSerializableValue(records))

    override fun serialize(
        encoder: Encoder,
        value: Map<AssetId, PaperSheet>,
    ) {
        val sheets =
            value.entries.associate { (id, sheet) ->
                id.value to
                    Json.encodeToJsonElement(PaperSheet.serializer(), sheet)
            }
        encoder.encodeSerializableValue(records, JsonObject(sheets))
    }
}
