package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

/** A disclosed file and its individually addressable passages. Candidate order follows the directory. */
public class ArgumentFile internal constructor(
    public val file: FileDef,
    public val template: String?,
    public val passages: PersistentList<Pair<Target, String>>,
)

/** Filter by publication before looking up any metadata. Never join records from a different episode. */
public fun TitleSession.argumentFiles(frame: SessionState): PersistentList<ArgumentFile> {
    if (frame !== state.value) return persistentListOf()
    val prompt = frame.interaction ?: return persistentListOf()
    if (frame.argumentView(prompt) == null) return persistentListOf()
    val pack = frame.view.pack ?: return persistentListOf()
    val directory = revealedFiles(frame) ?: return persistentListOf()
    val pages = directory.files.map { pack.filePage(it) }
    return if (frame === state.value) pages.toPersistentList() else persistentListOf()
}

internal fun EpisodePack.filePage(file: FileDef): ArgumentFile {
    val origin = FileOrigin(header.season, header.episode)
    val source = file.source
    if (source is FileContent.Document && source.origin == origin) {
        val data = direction["doc.${source.id}"]
        val template = (data?.get("template") as? JsonPrimitive)?.content
        val pages = data?.get("pages") as? JsonArray
        val lines = pages.orEmpty().flatMap { (it as? JsonPrimitive)?.content?.lines().orEmpty() }
        val passages = lines.take(source.lineCount).mapIndexed { i, text -> Target.Line(file.id, i.inc()) to text }
        return ArgumentFile(file, template, passages.toPersistentList())
    }
    if (source is FileContent.Log && source.origin == origin) {
        val rows = direction["log.${source.id}"]?.get("rows") as? JsonArray
        val passages =
            rows.orEmpty().mapIndexedNotNull { i, row ->
                val fields = row as? JsonObject ?: return@mapIndexedNotNull null
                val text = (fields["text"] as? JsonPrimitive)?.content ?: return@mapIndexedNotNull null
                val time = (fields["time"] as? JsonPrimitive)?.content
                LogRowTarget(file.id, i.inc()) to listOfNotNull(time, text).joinToString(" · ")
            }
        return ArgumentFile(file, null, passages.toPersistentList())
    }
    return ArgumentFile(file, null, persistentListOf())
}
