package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.files.RevealedFiles
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.Cast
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
    val asked = listOfNotNull(frame.interaction, frame.window).any { frame.argumentView(it) != null }
    return if (asked) revealedPages(frame) else persistentListOf()
}

/** Every document he can open now, with its lines, whether somebody asks for one or not. */
public fun TitleSession.revealedPages(frame: SessionState): PersistentList<ArgumentFile> {
    if (frame !== state.value) return persistentListOf()
    val pack = frame.view.pack ?: return persistentListOf()
    val directory = revealedFiles(frame) ?: return persistentListOf()
    val owners =
        directory.files
            .mapNotNull { (it.source as? FileContent.OldChat)?.id }
            .groupingBy { it }
            .eachCount()
    val pages =
        directory.files.map { file ->
            val archive = file.source as? FileContent.OldChat
            if (archive != null && owners[archive.id] == UNIQUE) {
                frame.archivePage(archive.id, file)
            } else {
                pack.filePage(file)
            }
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
        val table = FileContent.Log.Table.read(direction["log.${source.id}"])
        val passages =
            table?.rows.orEmpty().mapIndexed { i, row ->
                LogRowTarget(file.id, i.inc()) to "${row.time.format()} · ${row.label}"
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
    val scope = fileProjection(frame) ?: return null
    return scope.fragment(frame.view.raw.cast, thread, row)
}

/** An old chat can be read while its one file is open, or when no file holds it. */
internal fun RevealedFiles.fragment(
    cast: Cast,
    thread: ThreadId,
    row: Item.Bubble,
): String? {
    val chat = cast.threads.singleOrNull { it.id == thread } ?: return null
    val source = visible.files.singleOrNull { (it.source as? FileContent.OldChat)?.id == thread }
    return if (source != null || ordinarySeed(chat)) row.archiveText() else null
}

private fun SessionState.archivePage(
    thread: ThreadId,
    source: FileDef,
): ArgumentFile {
    val passages = persistentListOf<Pair<Target, String>>().builder()
    for (row in view.items(OpContext.InThread(thread))) {
        if (row.seq >= FIRST_ARGUMENT_ROW) break
        val text = (row as? Item.Bubble)?.archiveText() ?: return ArgumentFile(source, null, persistentListOf())
        passages.add(Target.Message(thread, text, row.seq) to text)
    }
    return ArgumentFile(source, null, passages.build())
}

private const val UNIQUE = 1

private fun Item.Bubble.archiveText(): String? = if (at == null) null else (body as? Body.Text)?.text
