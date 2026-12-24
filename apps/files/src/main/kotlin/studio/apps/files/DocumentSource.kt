package studio.apps.files

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.DocumentLocation
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.TitleSession.SavedLine
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.ui.phone.plugin.LocalArgumentLinks

/** A bookmark identifies a one-based logical line, independent of page wrapping. */
public fun documentSource(
    owner: TitleSession,
    pack: EpisodePack,
): @Composable (SavedLine) -> Unit {
    val playback = owner.state.value.playback
    return read@{ saved ->
        val frame = owner.state.collectAsState().value
        if (frame.playback != playback || !pack.matches(frame)) return@read
        val file = remember(frame, saved) { owner.savedDocument(frame, saved) } ?: return@read
        val pages = remember(pack, file) { pack.documentPages(file).toPersistentList() }
        if (pages.isEmpty() || owner.state.value !== frame) return@read
        val line = saved.line
        val focus = DocumentLocation(line.number, saved.excerpt)
        CompositionLocalProvider(LocalArgumentLinks provides null) {
            documentScreen(line.file, pages, DocumentActions(null), focus, line.number)
        }
    }
}

private fun EpisodePack.matches(frame: SessionState): Boolean {
    val active = frame.episode
    return active.title == header.title && active.season == header.season && active.episode == header.episode
}

private fun TitleSession.savedDocument(
    frame: SessionState,
    saved: SavedLine,
): FileContent.Document? {
    val file = revealedFiles(frame)?.files?.singleOrNull { it.id == saved.line.file } ?: return null
    val live = savedLines(frame).singleOrNull { it.line == saved.line } ?: return null
    if (saved.label != live.label || saved.excerpt != live.excerpt) return null
    if (revealedFiles(frame)?.files?.any { it === file } != true) return null
    return file.source as? FileContent.Document
}

internal fun EpisodePack.documentPages(source: FileContent.Document): List<TypedPage> {
    if (source.origin.season != header.season || source.origin.episode != header.episode) return emptyList()
    val record = direction["doc.${source.id}"] ?: return emptyList()
    val template = DocTemplates.resolve((record["template"] as? JsonPrimitive)?.content ?: "typewriter")
    val raw = record["pages"] as? JsonArray ?: return emptyList()
    return raw.map { TypedPage(template, listOf((it as? JsonPrimitive)?.content ?: return emptyList())) }
}
