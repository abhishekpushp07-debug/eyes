package studio.engine.query

import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.kernel.StoryDate
import studio.script.model.TitleManifest
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart

/** A null part denotes an unfilled slot. Answers and result data stay in the engine. */
public class NotebookPage internal constructor(
    public val episode: EpisodeKey,
    public val number: Int,
    public val date: StoryDate,
    public val lines: List<List<String?>>,
    public val bank: List<String>,
)

/** One reader per playback. Neither an old publication nor an equal copy can authorize a page. */
public class NotebookReader(
    private val session: TitleSession,
    manifest: TitleManifest,
) {
    private val playback = session.state.value.playback
    private val title = manifest.id
    private val notebook = manifest.apps.singleOrNull { it.kind == "ledger" }?.let { OpContext.InApp(it.id) }

    public fun badged(state: SessionState): Boolean = pending(state) != null

    public fun page(state: SessionState): NotebookPage? {
        val index = pending(state) ?: return null
        val view = state.view
        if ((state.director.focus ?: view.raw.context) != notebook) return null
        val pack = view.pack ?: return null
        val page = pack.pages[index]
        val lines =
            buildList {
                for (line in page.lines) {
                    add(buildList { line.forEach { add((it as? PagePart.Text)?.text) } })
                }
            }
        val date = view.storyDate ?: pack.header.date
        return NotebookPage(view.raw.episode, index, date, lines, page.bank)
    }

    private fun current(state: SessionState): Boolean =
        state === session.state.value && state.playback == playback && state.status == SessionStatus.PLAYING

    private fun pending(state: SessionState): Int? {
        if (!current(state) || notebook == null || !state.settled()) return null
        val pack = state.view.pack ?: return null
        val world = state.view.raw
        val header = pack.header
        if (header.title != title || world.episode != EpisodeKey(title, header.season, header.episode)) return null
        val index = world.pending.page ?: return null
        return index.takeIf { it in pack.pages.indices && it !in world.pages }
    }
}

private fun SessionState.settled(): Boolean {
    val waiting = director.locked || director.gate != null || director.mode != DirectorMode.IDLE
    val world = view.raw
    val disclosed = director.revealed == view.revealed && view.revealed == world.seq
    val ready = world.status == Status.RUNNING && world.cursor.frame == null && world.pending.interaction == null
    return !waiting && disclosed && ready
}
