package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.AssetId

/**
 * Table "papers", read once for each pack. A broken record costs its own page and no other. It says only what can be seen on
 * a sheet, and an answer is kept by option and place: a word mended here never begins an episode again.
 */
public val PAPERS: StoryTable<Map<AssetId, PaperSheet>> = StoryTable(PaperTable.NAME, PaperRecords, picture = true)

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
