package studio.script.compiler.report

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.model.PhoneProfile
import studio.script.model.story.StoryTable

private const val FIRST_LINE = 1

/** Every line that can set a flag and every condition that asks for it. */
public data class FlagUse(
    val set: List<SourceRef>,
    val read: List<SourceRef>,
)

/** The flags that are asked for outside the script: by the tables of the season and by the phone itself. */
public fun CheckedSeason.flagsAsked(phone: PhoneProfile): Map<FlagId, List<SourceRef>> {
    val shown =
        (phone.indicators.map { it.condition } + phone.widgets.map { it.condition })
            .mapNotNull { FlagExpr.parse(it).getOrNull() }
            .flatMap { it.flags }
    val tables = (episodes.map { it.tables } + books).flatMap { it.written.entries }
    val inTables = tables.flatMap { (table, written) -> table.flags(written.value).map { it to written.at("") } }
    return (shown.map { it to SourceRef("title.toml", FIRST_LINE) } + inTables).groupBy({ it.first }, { it.second })
}

@Suppress("UNCHECKED_CAST") // StoryData files each value under the table whose type decoded it.
private fun <T : Any> StoryTable<T>.flags(value: Any?): Set<FlagId> =
    FlagFinder().also { format.serialize(it, value as T) }.found

/** Goes through a value of any type along its own serializer and keeps the flags of every condition in it. */
@OptIn(ExperimentalSerializationApi::class)
private class FlagFinder : AbstractEncoder() {
    val found = mutableSetOf<FlagId>()
    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun <T> encodeSerializableValue(
        serializer: SerializationStrategy<T>,
        value: T,
    ) {
        if (value is FlagExpr) found += value.flags else super.encodeSerializableValue(serializer, value)
    }

    override fun encodeValue(value: Any) = Unit

    override fun encodeNull() = Unit
}
