package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target

public typealias ArgumentFile = Selectors.ArgumentFile

internal fun TitleSession.visibleArgumentFiles(frame: SessionState): PersistentList<ArgumentFile> {
    if (frame !== state.value) return persistentListOf()
    val prompt = frame.interaction ?: return persistentListOf()
    if (frame.argumentView(prompt) == null) return persistentListOf()
    val pack = frame.view.pack ?: return persistentListOf()
    val directory = revealedFiles(frame) ?: return persistentListOf()
    val pages =
        directory.files.map { file ->
            val archive = file.source as? FileContent.OldChat
            if (archive == null) pack.filePage(file) else frame.archivePage(archive.id, file)
        }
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

internal fun TitleSession.archiveFragment(
    frame: SessionState,
    thread: ThreadId,
    row: Item.Bubble,
): String? {
    val directory = revealedFiles(frame) ?: return null
    if (directory.files.none { (it.source as? FileContent.OldChat)?.id == thread }) return null
    return row.archiveText()
}

private fun SessionState.archivePage(
    thread: ThreadId,
    source: FileDef,
): ArgumentFile {
    val passages = persistentListOf<Pair<Target, String>>().builder()
    for (row in view.items(OpContext.InThread(thread))) {
        if (row.seq >= FIRST_ARGUMENT_ROW) break
        val text = (row as? Item.Bubble)?.archiveText() ?: return ArgumentFile(source, null, persistentListOf())
        passages.add(Target.Message(thread, text) to text)
    }
    return ArgumentFile(source, null, passages.build())
}

private fun Item.Bubble.archiveText(): String? = if (at == null) null else (body as? Body.Text)?.text
