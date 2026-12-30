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
import studio.script.model.LockWidgetDef
import studio.script.model.PhoneProfile
import studio.script.model.StatusIndicator
import studio.script.model.story.Moment
import studio.script.model.story.StoryTable

private const val FIRST_LINE = 1

/** Every line that can set a flag and every condition that asks for it. */
public data class FlagUse(
    val set: List<SourceRef>,
    val read: List<SourceRef>,
)

/** The flags that are asked for outside the script: by the tables of the season and by the phone itself. */
public fun CheckedSeason.flagsAsked(phone: PhoneProfile): Map<FlagId, List<SourceRef>> {
    val shown = (phone.indicators + phone.widgets).flatMap(::flagsShown)
    val tables = (episodes.map { it.tables } + books).flatMap { it.written.entries }
    val inTables = tables.flatMap { (table, written) -> table.flags(written.value).map { it to written.at("") } }
    return (shown.map { it to SourceRef("title.toml", FIRST_LINE) } + inTables).groupBy({ it.first }, { it.second })
}

@Suppress("UNCHECKED_CAST") // StoryData files each value under the table whose type decoded it.
internal fun <T : Any> StoryTable<T>.flags(value: Any?): Set<FlagId> =
    FlagFinder().also { format.serialize(it, value as T) }.found

/** The flags a sign in the status bar or a line of the lock screen waits for. Its condition is plain text, `always` or flags. */
internal fun flagsShown(part: Any?): Set<FlagId> {
    val condition = (part as? StatusIndicator)?.condition ?: (part as? LockWidgetDef)?.condition ?: return emptySet()
    return FlagExpr
        .parse(condition)
        .getOrNull()
        ?.flags
        .orEmpty()
}

/** Goes through a value of any type along its own serializer and keeps the flags of every condition in it. */
@OptIn(ExperimentalSerializationApi::class)
private class FlagFinder : AbstractEncoder() {
    val found = mutableSetOf<FlagId>()
    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun <T> encodeSerializableValue(
        serializer: SerializationStrategy<T>,
        value: T,
    ) {
        found += (value as? FlagExpr)?.flags ?: (value as? Moment)?.flags?.flags ?: flagsShown(value)
        if (value !is FlagExpr) super.encodeSerializableValue(serializer, value)
    }

    override fun encodeValue(value: Any) = Unit

    override fun encodeNull() = Unit
}
