package studio.engine.search

import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.edit.lastWords
import studio.engine.edit.strayEdits
import studio.engine.files.RevealedFiles
import studio.engine.phone.Phones
import studio.engine.phone.rowsInHand
import studio.engine.query.InteractionView
import studio.engine.query.incomingMessages
import studio.engine.query.lasting
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.social.goneLines
import studio.engine.vm.Input
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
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
    private val saved = archives.values.mapTo(mutableSetOf()) { (it.source as FileContent.OldChat).id }
    private var snapshot: Snapshot? = null
    private var earlier: EarlierMessages? = null

    /** The part of [earlier] that lies on one phone, made once for each time a phone is taken up. */
    private var onPhone: Pair<PhoneId?, EarlierMessages>? = null

    /** Disk replay runs outside the phone search lock. Closing or replacing playback discards the result. */
    suspend fun readEarlier(frame: SessionState): EarlierMessages? =
        if (frame.open()) EarlierMessages.read(session, frame, ordinary) else null

    fun includeEarlier(messages: EarlierMessages) {
        if (hasEarlier()) return
        earlier = messages
        onPhone = null
        snapshot = null
    }

    fun visible(frame: SessionState): Boolean = session.state.value === frame && frame.open() && files() != null

    /** Capture the eligible view while locked. Only the caller on the search dispatcher walks these rows. */
    fun times(frame: SessionState): Sequence<StoryInstant>? {
        val history = earlierOn(frame) ?: return null
        val scope = files() ?: return null
        if (session.state.value !== frame || !frame.open()) return null
        return sequence {
            val gone = frame.goneLines(history.past)
            val words = frame.lastWords(gone)
            yieldAll(history.without(gone).times())
            for ((context, rows) in scope.chatRows(frame)) {
                for (row in rows) {
                    if (row is Item.Bubble && !words[context].tookDown(row.seq)) row.at?.let { yield(it) }
                }
            }
        }
    }

    private fun earlierOn(frame: SessionState): EarlierMessages? {
        val all = earlier ?: return null
        val phone = Phones.inHand(frame)?.phone
        onPhone?.let { (known, part) -> if (known == phone) return part }
        return all.only { Phones.holds(frame, OpContext.InThread(it)) }.also { onPhone = phone to it }
    }

    /** An edit of today can change what was said in an earlier episode. Then the old rows are read again. */
    fun hasEarlier(): Boolean = earlier?.edits == session.state.value.view.strayEdits

    fun previous(location: Location<Ctx>) = earlier?.at(location)

    private class Snapshot(
        val search: RevealedSearch,
        val files: RevealedFiles,
        val view: WeakReference<RevealedWorld>,
        val transcripts: Map<Int, DisplayedText>,
        val gone: Set<PlayerPin>,
        val earlier: EarlierMessages?,
    )

    /** Non-thread surfaces and any extra text need explicit renderer acknowledgement. */
    fun refresh(
        otherContexts: Set<Ctx> = emptySet(),
        displayed: List<DisplayedText> = emptyList(),
    ): Boolean {
        val scope = files() ?: return clear()
        val state = session.state.value
        if (!state.open()) return clear()
        val rows = scope.chatRows(state)
        for (context in otherContexts) {
            if (context !is OpContext.InThread) rows[context] = state.view.rowsInHand(context)
        }
        val past = earlierOn(state)
        // The end of a story is rare. Then everything is indexed anew without it, as after a change of phone.
        val gone = state.goneLines(past?.past ?: Social.Past.None)
        val base =
            snapshot?.takeIf { it.gone == gone && it.earlier === past }?.search
                ?: RevealedSearch.empty(past?.without(gone))
        val transcripts = session.shownTranscripts.snapshot(state)
        val updated = base.update(rows, displayed + transcripts.values, state.lastWords(gone))
        if (files() !== scope || session.state.value !== state) return clear()
        snapshot = Snapshot(updated, scope, WeakReference(state.view), transcripts, gone, past)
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

    /** An archive owns the negative seed prefix only. Later revealed chat remains independently searchable. */
    private fun RevealedFiles.chatRows(frame: SessionState): MutableMap<Ctx, List<Item>> {
        val opened = visibleArchives()
        val seeds = frame.uniqueSeeds(opened)
        val allowed = ordinary + opened
        val chats = mutableMapOf<Ctx, List<Item>>()
        for (thread in frame.view.incomingMessages().keys) {
            if (thread !in allowed) continue
            val context = OpContext.InThread(thread)
            val rows = frame.view.lasting(thread)
            chats[context] =
                if (thread in saved) {
                    rows.filter { row ->
                        if (row.seq < FIRST_LIVE) seeds[row.seq] == thread else thread in ordinary
                    }
                } else {
                    rows
                }
        }
        return chats
    }

    private fun RevealedFiles.visibleArchives(): List<ThreadId> =
        visible.files.mapNotNull { file ->
            if (archives[file.id] === file) (file.source as FileContent.OldChat).id else null
        }

    /** Files jumps carry only a signed sequence. A second owner invalidates that sequence. */
    private fun SessionState.uniqueSeeds(opened: List<ThreadId>): Map<Int, ThreadId?> {
        val owners = mutableMapOf<Int, ThreadId?>()
        for (thread in opened) {
            for (item in view.items(OpContext.InThread(thread))) {
                if (item.seq >= FIRST_LIVE) break
                if (item !is Item.Bubble || item.at == null || item.body !is Body.Text) continue
                owners[item.seq] = if (item.seq in owners) null else thread
            }
        }
        return owners
    }

    private fun clear(): Boolean {
        snapshot = null
        return false
    }
}

/** The words of now. A line that a feed took away has none, like one that was taken down. */
private fun SessionState.lastWords(gone: Set<PlayerPin>): Map<Ctx, Map<Int, String?>> {
    val last = view.lastWords
    val away = gone.filter { it.episode == episode.episode }.groupBy { it.thread }
    return last +
        away.map { (thread, pins) ->
            val context = OpContext.InThread(thread)
            context to last[context].orEmpty() + pins.associate { it.seq to null }
        }
}

private const val FIRST_LIVE = 0
private const val NO_HITS = 0
