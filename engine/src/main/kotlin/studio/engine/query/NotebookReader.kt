package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorMode
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.StoryDate
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart

internal class PageLocation(
    val episode: EpisodeKey,
    val number: Int,
    val date: StoryDate,
)

public typealias NotebookPage = Selectors.NotebookPage

/** One reader per playback. Neither an old publication nor an equal copy can authorize a page. */
public typealias NotebookReader = Selectors.NotebookReader

internal class BoundNotebookReader(
    private val session: TitleSession,
    manifest: TitleManifest,
) : NotebookReader {
    private val playback = session.state.value.playback
    private val title = manifest.id
    private val notebook = manifest.apps.singleOrNull { it.kind == "ledger" }?.let { OpContext.InApp(it.id) }

    override fun badged(state: SessionState): Boolean = pending(state) != null

    override fun page(state: SessionState): NotebookPage? {
        val index = pending(state) ?: return null
        return if (focused(state)) project(state, index) else null
    }

    override fun signed(state: SessionState): PersistentList<NotebookPage> =
        if (focused(state)) completed(state) else persistentListOf()

    private fun completed(state: SessionState): PersistentList<NotebookPage> =
        state.view.raw.pages.keys
            .sortedDescending()
            .mapNotNull { project(state, it) }
            .toPersistentList()

    private suspend fun pages(state: SessionState): PersistentList<NotebookPage> {
        if (state.episode.title != title || !available(state)) return persistentListOf()
        val previous = session.pastPages(state)
        if (!available(state)) return persistentListOf()
        return completed(state).mapNotNull { it.archiveCopy() }.toPersistentList().addingAll(previous)
    }

    override suspend fun bookmarks(state: SessionState): PersistentList<NotebookPage> {
        if (state.viewState.pagePins.isEmpty()) return persistentListOf()
        val held = state.viewState.pagePins.toSet()
        return pages(state).filter { it.address in held }.toPersistentList()
    }

    override suspend fun setBookmark(
        state: SessionState,
        page: NotebookPage,
        saved: Boolean,
    ): Boolean {
        if (saved && !focused(state)) return false
        val known = pages(state).singleOrNull { it.episode == page.episode && it.number == page.number } ?: return false
        if (!known.matchesSignedContent(page)) return false
        val pins = state.viewState.pagePins
        val key = known.address
        if (saved == (key in pins) || (saved && !state.hasPinRoom())) return false
        return session.savePagePins(state, if (saved) pins.adding(key) else pins.removing(key))
    }

    override suspend fun search(
        state: SessionState,
        text: String,
    ): PersistentList<NotebookPage> {
        if (!focused(state)) return persistentListOf()
        val matches = pages(state).searchLines(text)
        return if (current(state)) matches else persistentListOf()
    }

    /** Signed pages from earlier completed episodes, newest first. Nothing from the editor is retained. */
    override suspend fun previous(state: SessionState): PersistentList<NotebookPage> {
        if (state.episode.title != title || !focused(state)) return persistentListOf()
        return session.pastPages(state)
    }

    override fun inline(state: SessionState): InteractionView? {
        if (!focused(state) || state.view.raw.context != notebook) return null
        return state.interaction?.takeIf { it.options.isNotEmpty() }
    }

    /** The caller records the reveal cursor of the accepted decision, before the outcome advances. */
    override fun narration(
        state: SessionState,
        page: Int,
        after: Int,
    ): String? {
        val context = notebook ?: return null
        if (!focused(state) || page !in state.view.raw.pages || after !in START until state.view.revealed) return null
        val rows = state.view.items(context)
        return rows
            .asSequence()
            .filterIsInstance<Item.Narration>()
            .filter { it.seq > after }
            .flatMap { it.beats }
            .joinToString("\n")
            .takeIf { it.isNotBlank() }
    }

    override fun synced(state: SessionState): String? {
        val context = notebook ?: return null
        if (!focused(state)) return null
        val pill = state.view.items(context).lastOrNull { it is Item.Pill && it.event.kind == "ledger.synced" }
        val fields = (pill as? Item.Pill)?.event?.fields ?: return null
        return fields["label"] ?: fields["text"] ?: fields["acct"]
    }

    private fun available(state: SessionState): Boolean =
        current(state) && notebook != null && !state.director.locked &&
            state.director.gate == null && state.director.mode != DirectorMode.PAUSED

    private fun focused(state: SessionState): Boolean =
        available(state) && (state.director.focus ?: state.view.raw.context) == notebook

    private fun project(
        state: SessionState,
        index: Int,
    ): NotebookPage? {
        val view = state.view
        val pack = view.pack ?: return null
        if (index !in pack.pages.indices || pack.header.title != title) return null
        val page = pack.pages[index]
        val date = view.storyDate ?: pack.header.date
        val words =
            view.raw.pages[index]
                ?.values
                ?.map { page.bank[it] }
                ?.toPersistentList()
        val location = PageLocation(view.raw.episode, index, date)
        return NotebookPage(location, page.visibleLines(), page.bank.toPersistentList(), words)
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

    private companion object {
        const val START = 0
    }
}

/** Merge one editing gesture with the current route, read marks and coach receipts. */
@JvmSynthetic
internal fun SessionState.withDraft(
    intent: Intent.EditPage,
    manifest: TitleManifest,
): ViewState {
    if (!canEdit(intent)) return viewState
    val notebook = manifest.apps.singleOrNull { it.kind == "ledger" } ?: return viewState
    val world = view.raw
    if (manifest.id != episode.title ||
        (director.focus ?: world.context) != OpContext.InApp(notebook.id)
    ) {
        return viewState
    }
    val draft = intent.draft
    if (world.pending.page != draft.page || draft.page in world.pages) return viewState
    val page = view.pack?.pages?.getOrNull(draft.page) ?: return viewState
    if (!page.accepts(draft)) return viewState
    val saved = draft.takeIf { it.hasEdits() }
    return viewState.copy(player = viewState.player.copy(draft = saved))
}

private fun ViewState.Draft.hasEdits(): Boolean = selected != null || words.any { it != null }

private fun SessionState.canEdit(intent: Intent.EditPage): Boolean =
    intent.playback == playback && status == SessionStatus.PLAYING && settled()

private fun PageDef.accepts(draft: ViewState.Draft): Boolean {
    val selected = draft.selected
    if (selected != null && (selected !in draft.words.indices || draft.words[selected] != null)) return false
    val count = lines.sumOf { line -> line.count { it is PagePart.Blank } }
    return draft.words.size == count && draft.words.all { it == null || it in bank }
}

private fun PageDef.visibleLines(): PersistentList<PersistentList<String?>> =
    lines
        .map { line ->
            line.map { (it as? PagePart.Text)?.text }.toPersistentList()
        }.toPersistentList()

private fun NotebookPage.matchesSignedContent(page: NotebookPage): Boolean =
    written != null && written == page.written && lines == page.lines

/** The active page needs the full bank for sign-off. A saved or indexed page only needs the handwriting. */
private fun NotebookPage.archiveCopy(): NotebookPage? {
    val words = written ?: return null
    return NotebookPage(PageLocation(episode, number, date), lines, words, words)
}

/** No answer key, score or unused bank entries cross the archive boundary. */
@JvmSynthetic
internal fun EpisodePack.signedPage(
    world: World,
    number: Int,
): NotebookPage? {
    if (world.status != Status.ENDED) return null
    val page = pages.getOrNull(number) ?: return null
    val values = world.pages[number]?.values ?: return null
    val words = values.map { page.bank.getOrNull(it) ?: return null }.toPersistentList()
    val location = PageLocation(world.episode, number, header.date)
    return NotebookPage(location, page.visibleLines(), words, words)
}

private fun SessionState.settled(): Boolean {
    val waiting = director.locked || director.gate != null || director.mode != DirectorMode.IDLE
    val world = view.raw
    val disclosed = director.revealed == view.revealed && view.revealed == world.seq
    val ready = world.status == Status.RUNNING && world.cursor.frame == null && world.pending.interaction == null
    return !waiting && disclosed && ready
}
