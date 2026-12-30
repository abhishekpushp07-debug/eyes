@file:UseSerializers(AssetIdSerializer::class)

package studio.script.model.story

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import studio.kernel.AssetId
import studio.script.model.AssetIdSerializer

/** His own sentence, read out to him: under the line [at] stands the one on [paper] that [says] this. */
@Serializable
public data class Quote(
    val at: StoryLine,
    @property:Shows(Shows.PAPER)
    val paper: AssetId,
    @Words(false) val says: String,
)

/** Table `quotes` of an episode: one [Quote] by its id. A picture table: the line of the story stands with it or without it. */
public object QuoteTable {
    public val TABLE: StoryTable<Map<String, Quote>> =
        StoryTable("quotes", MapSerializer(String.serializer(), Quote.serializer()), picture = true)
}
