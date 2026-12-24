package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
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
    public val lines: PersistentList<PersistentList<String?>>,
    public val bank: PersistentList<String>,
    public val written: PersistentList<String>? = null,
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
        return if (focused(state)) project(state, index) else null
    }

    public fun signed(state: SessionState): PersistentList<NotebookPage> {
        if (!focused(state)) return persistentListOf()
        return state.view.raw.pages.keys
            .sortedDescending()
            .mapNotNull { project(state, it) }
            .toPersistentList()
    }

    public fun inline(state: SessionState): InteractionView? {
        if (!focused(state) || state.view.raw.context != notebook) return null
        return state.interaction?.takeIf { it.options.isNotEmpty() }
    }

    public fun synced(state: SessionState): String? {
        val context = notebook ?: return null
        if (!focused(state)) return null
        val pill = state.view.items(context).lastOrNull { it is Item.Pill && it.event.kind == "ledger.synced" }
        val fields = (pill as? Item.Pill)?.event?.fields ?: return null
        return fields["label"] ?: fields["text"] ?: fields["acct"]
    }

    private fun focused(state: SessionState): Boolean =
        current(state) && notebook != null && !state.director.locked && state.director.gate == null &&
            state.director.mode != DirectorMode.PAUSED && (state.director.focus ?: state.view.raw.context) == notebook

    private fun project(
        state: SessionState,
        index: Int,
    ): NotebookPage? {
        val view = state.view
        val pack = view.pack ?: return null
        if (index !in pack.pages.indices || pack.header.title != title) return null
        val page = pack.pages[index]
        val lines =
            page.lines
                .map { line ->
                    line.map { (it as? PagePart.Text)?.text }.toPersistentList()
                }.toPersistentList()
        val date = view.storyDate ?: pack.header.date
        val words =
            view.raw.pages[index]
                ?.values
                ?.map { page.bank[it] }
                ?.toPersistentList()
        return NotebookPage(view.raw.episode, index, date, lines, page.bank.toPersistentList(), words)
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
