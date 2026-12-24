package studio.surfaces.clock

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.query.selectors
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.script.model.pack.TitlePack
import java.time.YearMonth

/** A row can have a join and departure, one known time, a date alone or no stated time. */
internal data class ClockStatement(
    val text: String,
    val row: Target?,
    val at: StoryInstant? = null,
    val until: StoryInstant? = null,
    val date: StoryDate? = null,
)

internal class ClockArtifact(
    rows: List<ClockStatement>,
    val info: VisibleInfo? = null,
    val visible: () -> Boolean = { true },
) {
    val statements: PersistentList<ClockStatement> = rows.toPersistentList()
}

/** Resolve exactly one requested artifact. Loading a file starts from the live, filtered directory. */
internal sealed interface ClockSource {
    suspend fun read(session: TitleSession): ClockArtifact?

    class Info(
        private val thread: ThreadId,
        private val contact: (ContactId) -> String,
    ) : ClockSource {
        override suspend fun read(session: TitleSession): ClockArtifact? {
            val visible = session.selectors.groupInfo(thread).first() ?: return null
            return ClockArtifact(visible.statements(contact), visible)
        }
    }

    class File(
        private val title: TitlePack,
        private val id: AssetId,
        private val directory: () -> FileDirectory,
        private val load: (FileOrigin) -> EpisodePack?,
    ) : ClockSource {
        override suspend fun read(session: TitleSession): ClockArtifact? {
            val inventory = directory()
            val file = inventory.files.singleOrNull { it.id == id } ?: return null
            if (title.files?.files?.singleOrNull { it.id == id } != file || !file.details.date.isValid()) return null
            val rows =
                when (val content = file.source) {
                    is FileContent.Log -> episode(content.origin)?.log(file, content)
                    is FileContent.Document -> episode(content.origin)?.document(file, content)
                    else -> null
                }
            if (rows.isNullOrEmpty() || inventory !== directory()) return null
            return ClockArtifact(rows) { inventory === directory() }
        }

        private fun episode(origin: FileOrigin) = load(origin)?.takeIf { it.header.title == title.manifest.id }
    }

    class Pins(
        requested: Collection<PinId>,
        private val contexts: Collection<Ctx>,
        private val describe: (PinId) -> String?,
    ) : ClockSource {
        private val ids = requested.toPersistentList()

        override suspend fun read(session: TitleSession): ClockArtifact? {
            val held =
                session.selectors.pins
                    .first()
                    .held
            if (ids.isEmpty() || !held.containsAll(ids) || ids.distinct().size != ids.size) return null
            val view = session.state.value.view
            val grants = mutableMapOf<PinId, StoryInstant?>()
            for (ctx in contexts) {
                for (row in view.items(ctx)) {
                    if (row is Item.PinDrop && row.pin in held) grants[row.pin] = row.at
                }
            }
            return ClockArtifact(ids.map { ClockStatement(describe(it) ?: return null, Target.Pin(it), grants[it]) })
        }
    }
}

private fun VisibleInfo.statements(contact: (ContactId) -> String): List<ClockStatement> =
    buildList {
        add(ClockStatement(contact(page.createdBy), target("created"), page.createdOn))
        if (page.description.isNotBlank()) add(ClockStatement(page.description, target("description")))
        for (pin in page.pinnedEntries) add(ClockStatement(pin.text, target(pin.row)))
        for ((id, joined) in members) add(ClockStatement(contact(id), null, joined))
        for (entry in previous) {
            add(ClockStatement(contact(entry.member), target(entry.row), entry.added, entry.removed))
        }
    }

private fun EpisodePack.record(
    origin: FileOrigin,
    key: String,
    id: String,
): JsonObject? {
    if (header.season != origin.season || header.episode != origin.episode) return null
    return direction["$key.$id"]?.takeIf { it["id"].text() == id }
}

private fun EpisodePack.log(
    file: FileDef,
    content: FileContent.Log,
): List<ClockStatement>? {
    val record = record(content.origin, "log", content.id) ?: return null
    val rows = record["rows"] as? JsonArray ?: return null
    return rows.mapIndexed { index, row ->
        val entry = row as? JsonObject ?: return null
        val time = StoryClock.parse(entry["time"].text() ?: return null).getOrNull() ?: return null
        val text = entry["text"].text() ?: return null
        ClockStatement(text, LogRowTarget(file.id, index.inc()), StoryInstant(file.details.date, time))
    }
}

private fun EpisodePack.document(
    file: FileDef,
    content: FileContent.Document,
): List<ClockStatement>? {
    val record = record(content.origin, "doc", content.id) ?: return null
    val pages = record["pages"] as? JsonArray ?: return null
    val lines = pages.flatMap { it.text()?.lines() ?: return null }
    if (lines.size != content.lineCount) return null
    return lines.mapIndexed { index, text ->
        ClockStatement(text, Target.Line(file.id, index.inc()), date = file.details.date)
    }
}

private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private const val FIRST = 1
private const val LAST_YEAR = 9_999
private const val LAST_MONTH = 12

private fun StoryDate.isValid(): Boolean =
    year in FIRST..LAST_YEAR && month in FIRST..LAST_MONTH && YearMonth.of(year, month).isValidDay(day)
