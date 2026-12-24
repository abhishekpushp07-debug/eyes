package studio.engine.search

import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.files.RevealedFiles
import studio.engine.query.InteractionView
import studio.engine.query.incomingMessages
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.FileContent
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import java.lang.ref.WeakReference

/**
 * One owner per playing session and playback. The host pairs the same title with the director and
 * the file projection. A restart requires a fresh owner, even if all the ids remain identical.
 */
internal class SessionSearch(
    private val session: TitleSession,
    title: TitlePack,
    private val files: () -> RevealedFiles?,
) {
    private val playback = session.state.value.playback
    private val archives =
        title.files
            ?.files
            .orEmpty()
            .filter { it.source is FileContent.OldChat }
            .associateBy { it.id }
    private val ordinary =
        title.cast.threads
            .filterNot { it.kind == ThreadKind.ARCHIVE }
            .mapTo(mutableSetOf()) { it.id }
            .minus(archives.values.map { (it.source as FileContent.OldChat).id })
    private var snapshot: Snapshot? = null
    private var earlier: EarlierMessages? = null

    /** Disk replay runs outside the phone search lock. Closing or replacing playback discards the result. */
    suspend fun readEarlier(frame: SessionState): EarlierMessages? =
        if (frame.open()) EarlierMessages.read(session, frame, ordinary) else null

    fun includeEarlier(messages: EarlierMessages) {
        if (earlier != null) return
        earlier = messages
        snapshot = null
    }

    fun visible(frame: SessionState): Boolean = session.state.value === frame && frame.open() && files() != null

    /** Capture the eligible view while locked. Only the caller on the search dispatcher walks these rows. */
    fun times(frame: SessionState): Sequence<StoryInstant>? {
        val history = earlier ?: return null
        val scope = files() ?: return null
        if (session.state.value !== frame || !frame.open()) return null
        return sequence {
            yieldAll(history.times())
            for (thread in scope.eligibleThreads(frame)) {
                for (row in frame.view.items(OpContext.InThread(thread))) {
                    if (row is Item.Bubble) row.at?.let { yield(it) }
                }
            }
        }
    }

    fun hasEarlier(): Boolean = earlier != null

    fun previous(location: Location<Ctx>) = earlier?.at(location)

    private class Snapshot(
        val search: RevealedSearch,
        val files: RevealedFiles,
        val view: WeakReference<RevealedWorld>,
        val transcripts: Map<Int, DisplayedText>,
    )

    /** Non-thread surfaces and any extra text need explicit renderer acknowledgement. */
    fun refresh(
        otherContexts: Set<Ctx> = emptySet(),
        displayed: List<DisplayedText> = emptyList(),
    ): Boolean {
        val scope = files() ?: return clear()
        val state = session.state.value
        if (!state.open()) return clear()
        val contexts = otherContexts.filterNotTo(linkedSetOf()) { it is OpContext.InThread }
        scope.eligibleThreads(state).mapTo(contexts) { OpContext.InThread(it) }
        val base = snapshot?.search ?: RevealedSearch.empty(earlier)
        val transcripts = session.shownTranscripts.snapshot(state)
        val updated = base.update(state.view, contexts, displayed + transcripts.values)
        if (files() !== scope || session.state.value !== state) return clear()
        snapshot = Snapshot(updated, scope, WeakReference(state.view), transcripts)
        return true
    }

    fun ready(): Boolean = current() != null || refresh()

    fun countBetween(
        from: StoryInstant,
        to: StoryInstant,
    ): Int {
        val before = current() ?: return NO_HITS
        val count = before.search.countMessages(from, to)
        return if (current() === before) count else NO_HITS
    }

    fun query(request: Query<Ctx>): List<Hit<Ctx>> {
        val before = current() ?: return emptyList()
        val results = before.search.query(request)
        return if (current() === before) results else emptyList()
    }

    fun messageAnswer(
        location: Location<Ctx>,
        acceptsMessages: (InteractionView) -> Boolean,
    ): Input.Submit? {
        val before = current() ?: return null
        val view = before.view.get() ?: return null
        val input = before.search.messageAnswer(view, location, acceptsMessages)
        return input?.takeIf { current() === before }
    }

    fun transcript(address: Location<Ctx>): String? {
        if (address.field != SearchField.TRANSCRIPT) return null
        val receipt = current()?.transcripts?.get(address.seq.toInt()) ?: return null
        return receipt.text.takeIf { receipt.context == address.context }
    }

    private fun current(): Snapshot? {
        val scope = files()
        val state = session.state.value
        return snapshot?.takeIf {
            state.open() && it.files === scope && it.view.get() === state.view &&
                it.transcripts === session.shownTranscripts.snapshot(state)
        }
    }

    private fun SessionState.open(): Boolean =
        playback == this@SessionSearch.playback && status == SessionStatus.PLAYING &&
            !director.locked && director.gate == null && director.mode != DirectorMode.PAUSED

    private fun RevealedFiles.eligibleThreads(state: SessionState): Set<ThreadId> {
        val permitted = ordinary + visibleArchives()
        return state.view
            .incomingMessages()
            .keys
            .intersect(permitted)
    }

    private fun RevealedFiles.visibleArchives(): Set<ThreadId> =
        visible.files.mapNotNullTo(mutableSetOf()) { file ->
            val registered = archives[file.id]
            if (registered === file) (file.source as FileContent.OldChat).id else null
        }

    private fun clear(): Boolean {
        snapshot = null
        return false
    }
}

private const val NO_HITS = 0
