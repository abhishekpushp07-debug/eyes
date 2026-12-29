package studio.script.model.story

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.script.model.frozenList

/** Everything an episode knows about sound that can be taken apart. Most episodes know nothing, and that costs nothing. */
public class SoundTable private constructor(
    public val benches: List<SoundBench>,
    public val hours: List<SoundHour>,
) {
    public constructor(benches: Collection<SoundBench>, hours: Collection<SoundHour>) :
        this(benches.frozenList(), hours.frozenList())

    public fun encode(): JsonObject =
        JsonObject(
            mapOf(
                BENCHES to JsonArray(benches.map { Json.encodeToJsonElement(SoundBench.serializer(), it) }),
                HOURS to JsonArray(hours.map { Json.encodeToJsonElement(SoundHour.serializer(), it) }),
            ),
        )

    public companion object {
        /** Its name among the tables of an episode. */
        public const val NAME: String = "sound"
        private const val BENCHES = "benches"
        private const val HOURS = "hours"
        private val none = SoundTable(emptyList(), emptyList())

        /** A damaged entry is left out and the rest is played: content never stops the phone. */
        public fun of(tables: Map<String, JsonObject>): SoundTable {
            val table = tables[NAME] ?: return none
            return SoundTable(
                table.rows(BENCHES, SoundBench.serializer()).filter(SoundBench::valid).distinctBy { it.note },
                table.rows(HOURS, SoundHour.serializer()).distinctBy { it.id },
            )
        }

        private fun <T : Any> JsonObject.rows(
            key: String,
            type: DeserializationStrategy<T>,
        ): List<T> = (get(key) as? JsonArray).orEmpty().mapNotNull { row(it, type) }

        private fun <T : Any> row(
            element: JsonElement,
            type: DeserializationStrategy<T>,
        ): T? =
            try {
                Json.decodeFromJsonElement(type, element)
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
