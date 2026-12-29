package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.jsonObject
import studio.script.model.FrozenListSerializer
import studio.script.model.frozenList
import studio.script.model.ir.EpisodePack

/** Everything an episode knows about sound that can be taken apart. Most episodes know nothing, and that costs nothing. */
@Serializable
@ConsistentCopyVisibility
public data class SoundTable private constructor(
    @Serializable(with = Benches::class)
    public val benches: List<SoundBench> = emptyList(),
    @Serializable(with = Hours::class)
    public val hours: List<SoundHour> = emptyList(),
) {
    public constructor(benches: Collection<SoundBench>, hours: Collection<SoundHour>) :
        this(benches.frozenList(), hours.frozenList())

    public companion object {
        /** What a bench shows. The answers stand in the questions, so a better word for a sound restarts no saved game. */
        public val TABLE: StoryTable<SoundTable> = StoryTable("sound", serializer(), picture = true)
        private val none = SoundTable()

        public fun of(pack: EpisodePack): SoundTable = TABLE.of(pack) ?: none
    }
}

/** A damaged entry is left out and the rest is played: content never stops the phone. */
internal open class SoundRows<T : Any>(
    private val row: KSerializer<T>,
    private val key: String,
    private val fits: (T) -> Boolean,
) : JsonTransformingSerializer<List<T>>(FrozenListSerializer(row)) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        JsonArray((element as? JsonArray).orEmpty().filter(::reads).distinctBy { it.jsonObject[key] })

    private fun reads(element: JsonElement): Boolean =
        try {
            fits(Json.decodeFromJsonElement(row, element))
        } catch (_: IllegalArgumentException) {
            false
        }
}

internal object Benches : SoundRows<SoundBench>(SoundBench.serializer(), "note", SoundBench::valid)

internal object Hours : SoundRows<SoundHour>(SoundHour.serializer(), "id", { true })
