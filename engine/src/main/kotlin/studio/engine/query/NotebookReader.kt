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

/** A null part denotes an unfilled slot. Answers and result data stay in the engine. */
public class NotebookPage internal constructor(
    location: PageLocation,
    public val lines: PersistentList<PersistentList<String?>>,
    public val bank: PersistentList<String>,
    public val written: PersistentList<String>? = null,
) {
    public val episode: EpisodeKey = location.episode
    public val number: Int = location.number
    public val date: StoryDate = location.date
}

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

    /** Signed pages from earlier completed episodes, newest first. Nothing from the editor is retained. */
    public suspend fun previous(state: SessionState): PersistentList<NotebookPage> {
        if (state.episode.title != title || !focused(state)) return persistentListOf()
        return session.pastPages(state)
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
}

private fun PageDef.visibleLines(): PersistentList<PersistentList<String?>> =
    lines
        .map { line ->
            line.map { (it as? PagePart.Text)?.text }.toPersistentList()
        }.toPersistentList()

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
