package studio.apps.files.archive

import studio.apps.files.list.FilesList
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.FileDef
import studio.script.model.ir.OpContext
import studio.script.model.ir.SeedEntry

/** A file that is revealed later leaves an open book alone. Only the book's own [file] can close it. */
internal fun RevealedArchive.Companion.of(
    file: FileDef,
    session: TitleSession,
    alive: () -> Unit,
): RevealedArchive? {
    val visible = FilesList.project(listOf(file), FileDef::id) { true }
    val hidden = FilesList.project(listOf(file), FileDef::id) { false }
    return openSession(file.id, session, alive) {
        val shown = session.revealedFiles(session.state.value)?.files.orEmpty()
        if (shown.any { it === file }) visible else hidden
    }
}

/** Read only the seed prefix the VM retained for the current episode. Never read unvalidated pack rows. */
internal fun RevealedArchive.Companion.openSession(
    file: AssetId,
    session: TitleSession,
    alive: () -> Unit = {},
    visible: () -> FilesList<AssetId, FileDef>,
): RevealedArchive? {
    val original = session.state.value
    if (!original.available()) return null
    val playback = original.playback
    val hidden = FilesList.project(emptyList<FileDef>(), FileDef::id) { false }
    val guarded = {
        val inventory = visible()
        val state = session.state.value
        if (state.playback == playback && state.available()) inventory else hidden
    }
    return open(file, guarded, alive, original.view::archiveEntries)
}

private fun SessionState.available(): Boolean =
    status == SessionStatus.PLAYING && !director.locked && director.gate == null && director.mode != DirectorMode.PAUSED

private fun RevealedWorld.archiveEntries(thread: ThreadId): List<SeedEntry> =
    buildList {
        for (item in items(OpContext.InThread(thread))) {
            if (item.seq >= FIRST_NON_ARCHIVE) break
            val bubble = item as? Item.Bubble ?: return emptyList()
            val at = bubble.at ?: return emptyList()
            val body = bubble.body as? Body.Text ?: return emptyList()
            add(SeedEntry(bubble.seq.toLong(), thread, at, bubble.from, body.text))
        }
    }

private const val FIRST_NON_ARCHIVE = 0
