package studio.engine.session

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import studio.engine.casefile.Book
import studio.engine.director.ClockSleeper
import studio.engine.director.Cue
import studio.engine.director.Gate
import studio.engine.director.RevealedWorld
import studio.engine.director.Sleeper
import studio.engine.director.TimePolicy
import studio.engine.files.RevealedFiles
import studio.engine.files.documentBookmarks
import studio.engine.files.editLine
import studio.engine.files.editRow
import studio.engine.files.editRows
import studio.engine.files.filesAt
import studio.engine.paper.WrittenPaper
import studio.engine.phone.PhoneContents
import studio.engine.phone.Phones
import studio.engine.phone.phone
import studio.engine.query.CallLog
import studio.engine.query.NotebookPage
import studio.engine.query.calls
import studio.engine.query.editInfoPin
import studio.engine.query.infoBookmarks
import studio.engine.search.ShownTranscripts
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.script.model.pack.TitlePack
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.EmptyCoroutineContext

/** One reader serializes all VM changes, including automatic sends from the director. */
@Suppress("LongParameterList")
public class TitleSession(
    scope: CoroutineScope,
    internal val title: TitlePack,
    pack: EpisodePack,
    clock: WallClock,
    sleeper: Sleeper = ClockSleeper(clock),
    carry: Carry = Carry(),
    seed: Long = 0L,
    dispatcher: CoroutineDispatcher? = null,
    autoSend: Boolean = false,
    gate: Gate? = null,
    private val episodes: (Int) -> EpisodePack? = { n -> pack.takeIf { it.header.episode == n } },
    private val storage: SessionStorage? = null,
) {
    private val archive =
        History(title, { key, edition -> storage?.source?.earlier(key, edition) }) { key ->
            val source = storage?.source
            val loaded = if (source is CachedPacks) source.history(key) else source?.episode(key)
            loaded?.getOrNull() ?: episodes(key.episode)
        }
    private val actor =
        SessionActor(
            scope,
            title,
            pack,
            clock,
            sleeper,
            carry,
            seed,
            dispatcher,
            autoSend,
            gate,
            episodes,
            storage,
            archive,
        )

    @get:JvmSynthetic internal val past: SessionPast = SessionPast(actor, archive, storage?.io ?: EmptyCoroutineContext)

    private val hurryObserver =
        AtomicReference<(() -> Unit)?>().takeIf { storage?.debug == true }?.also { observer ->
            actor.reader.invokeOnCompletion { observer.set(null) }
        }

    @get:JvmSynthetic internal val shownTranscripts: ShownTranscripts = ShownTranscripts()

    /** Report fully displayed text from this exact row. A stale page cannot publish another playback's words. */
    public fun transcriptShown(
        frame: SessionState,
        item: Item.Bubble,
        text: String,
    ): Boolean = shownTranscripts.confirm(this, frame, item, text)

    @get:JvmSynthetic internal val world: World get() = actor.world

    @get:JvmSynthetic internal val journal: Journal get() = actor.journal

    @get:JvmSynthetic internal val mediaOrigins: SessionMediaIndex get() = actor.mediaOrigins

    /** The language tag in which this title is read. */
    @get:JvmSynthetic internal val language: String get() = title.manifest.locale

    /** What lies on the phone in his hand. */
    @JvmSynthetic
    internal fun contents(frame: SessionState) = PhoneContents(title, frame, frame.phone, revealedFiles(frame))

    @JvmSynthetic
    internal fun fileProjection(frame: SessionState): RevealedFiles? =
        actor.files.visible(frame)?.takeIf { state.value === frame }

    /** For what he knows and keeps: a paper of a phone that he has laid down is not in its folders, but he has read it. */
    @JvmSynthetic
    internal fun knownFiles(frame: SessionState): RevealedFiles? =
        actor.files.known(frame)?.takeIf { state.value === frame }

    /**
     * A directory belongs to one current reveal boundary and expires with that frame. It has the folders of the phone
     * in hand.
     */
    public fun revealedFiles(frame: SessionState): FileDirectory? = fileProjection(frame)?.visible

    /** The same files for a reader of papers, who may ask when the phone is locked or the episode is over. */
    @JvmSynthetic
    internal fun filesAt(view: RevealedWorld): FileDirectory? = title.filesAt(view)

    public class SavedLine internal constructor(
        public val line: Target.Line,
        public val label: String,
        public val excerpt: String,
    )

    /** Resolve saved addresses through the live directory. The save itself never contains document text. */
    public fun savedLines(frame: SessionState): PersistentList<SavedLine> {
        val files = knownFiles(frame)?.visible ?: return persistentListOf()
        val lines = frame.documentBookmarks(files)
        return if (state.value === frame) lines else persistentListOf()
    }

    public suspend fun setLinePin(
        frame: SessionState,
        line: Target.Line,
        saved: Boolean,
    ): Boolean = setFilePin(frame, saved) { frame.editLine(it, line, saved) }

    public suspend fun setRowPin(
        frame: SessionState,
        row: LogRowTarget,
        saved: Boolean,
    ): Boolean = setFilePin(frame, saved) { frame.editRow(it, row, saved) }

    /** Several rows in one act and one frame: all of them, or none when one is refused or the places do not suffice. */
    public suspend fun setRowPins(
        frame: SessionState,
        rows: PersistentList<LogRowTarget>,
        saved: Boolean,
    ): Boolean = setFilePin(frame, saved) { frame.editRows(it, rows, saved) }

    private suspend fun setFilePin(
        frame: SessionState,
        saved: Boolean,
        edit: (FileDirectory) -> ViewState?,
    ): Boolean =
        actor.mailbox.barrier(actor.reader) {
            if (!canBookmark(frame)) return@barrier false
            if (saved && !actor.files.reading(frame)) return@barrier false
            val files = if (saved) fileProjection(frame) else knownFiles(frame)
            val next = files?.visible?.let(edit) ?: return@barrier false
            actor.update(next)
            true
        }

    /** Only addresses are persisted. Reconstruct their content from this playback's revealed prefix. */
    public fun savedInfo(frame: SessionState): PersistentList<Pair<InfoTarget, VisibleInfo>> {
        if (state.value !== frame) return persistentListOf()
        return frame.infoBookmarks().takeIf { state.value === frame } ?: persistentListOf()
    }

    public suspend fun setInfoPin(
        frame: SessionState,
        target: InfoTarget,
        saved: Boolean,
    ): Boolean =
        actor.mailbox.barrier(actor.reader) {
            if (!canBookmark(frame)) return@barrier false
            val next = frame.editInfoPin(target, saved) ?: return@barrier false
            actor.update(next)
            true
        }

    public fun playFrom(
        expected: SessionState,
        input: Input,
        completed: (Boolean, String?) -> Unit,
    ) {
        actor.playFrom(expected, input, completed)
    }

    /** Says [input] to the question of [asked], as soon as the story listens. */
    @JvmSynthetic
    internal fun tell(
        asked: SessionState,
        input: Input.Submit,
        heard: () -> Unit = {},
    ) {
        actor.tell(asked, input, heard)
    }

    /** A mounted decision must release the old sheet on the UI thread before revealing its first beat. */
    public fun playMounted(
        expected: SessionState,
        input: Input,
        beforeReveal: suspend () -> Unit,
        rejected: () -> Unit,
    ) {
        require(input is Input.Choose || input is Input.Submit)
        actor.playFrom(expected, input, { accepted, _ -> if (!accepted) rejected() }, beforeReveal)
    }

    public val state: StateFlow<SessionState> get() = actor.state
    public val cues: Flow<Cue> get() = actor.cues

    /** Restrict selectors to authored indicators of the phone in hand. An app cannot probe arbitrary story flags. */
    public fun indicator(index: Int): Flow<Boolean> =
        state.visibleWhen {
            Phones
                .profile(title, it)
                .indicators
                .getOrNull(index)
                ?.condition
        }

    /** Expose only a declared widget's visibility at the current reveal boundary. */
    public fun widgetVisible(index: Int): Flow<Boolean> =
        state.visibleWhen {
            Phones
                .profile(title, it)
                .widgets
                .getOrNull(index)
                ?.condition
        }

    /** One debug observer per reader. An older registration cannot detach a replacement. */
    public fun observeHurryAttempts(listener: () -> Unit): AutoCloseable {
        val observer = hurryObserver ?: return AutoCloseable {}
        val callback = listener::invoke
        observer.set(callback)
        if (actor.reader.isCompleted) observer.compareAndSet(callback, null)
        return AutoCloseable { observer.compareAndSet(callback, null) }
    }

    public fun intent(intent: Intent) {
        if (intent === Intent.Hurry) hurryObserver?.get()?.invoke()
        actor.intent(intent)
    }

    /** Serialize preference changes with taps, pauses and episode changes. */
    public fun setAutoSend(enabled: Boolean) {
        actor.mailbox.trySend { actor.presenter.setAutoSend(actor.loop, enabled) }
    }

    /** Who runs the clocks. It works at any moment, and nobody loses or gains time by it. */
    public fun setTimePolicy(policy: TimePolicy) {
        actor.mailbox.trySend { actor.presenter.setTimePolicy(actor.loop, policy) }
    }

    /** "Let it pass": the question on the screen runs out by the player's hand. Only under [TimePolicy.Untimed]. */
    public fun letPass(
        expected: SessionState,
        completed: (Boolean) -> Unit = {},
    ): Unit = actor.letPass(expected, completed)

    public suspend fun flush(): Boolean = actor.flush()

    /** All rows of one conversation, with those of the finished episodes. */
    public suspend fun history(thread: ThreadId): PersistentList<HistoryItem> = past.thread(thread)

    @JvmSynthetic
    internal suspend fun pastPages(frame: SessionState): PersistentList<NotebookPage> = past.pages(frame)

    /** The papers of every finished episode, rebuilt once from the save. */
    @JvmSynthetic
    internal suspend fun pastPapers(frame: SessionState): PersistentList<WrittenPaper> = past.papers(frame)

    /**
     * Every finished episode at its end, for the same readers that take the running one. Its pack has the header, the
     * questions and all tables, but no operations, pins or pages: a season with them weighs half as much again.
     */
    @JvmSynthetic
    internal suspend fun pastEpisodes(frame: SessionState): PersistentList<RevealedWorld> = past.episodes(frame)

    /** The finished evenings, each as the last frame of its own, oldest first. They stay the same while a playback runs. */
    @JvmSynthetic
    internal suspend fun evenings(frame: SessionState): List<SessionState> = past.evenings(frame)

    /** Whom he had met when this evening began. The first question of a playback waits for the past, later ones do not. */
    @JvmSynthetic
    internal suspend fun met(frame: SessionState): PersistentSet<ContactId> = past.met(frame)

    @JvmSynthetic
    internal fun known(frame: SessionState): PersistentSet<ContactId> = past.known(frame)

    /** The calls of finished episodes, for [callLog][studio.engine.query.callLog]. Empty once [frame] belongs to a run that is over. */
    public suspend fun pastCalls(frame: SessionState): PersistentList<CallLog.Entry> =
        pastEpisodes(frame).flatMap { it.calls() }.toPersistentList()

    /** The season as [frame] shows it. Null once the frame belongs to a run that is over. */
    @JvmSynthetic
    internal suspend fun book(frame: SessionState): Book? = past.book(frame)

    // StateFlow may retain the published instance after an equal focus update. Reject a different
    // caller frame and any unpublished change the actor is still committing.
    private fun canBookmark(frame: SessionState): Boolean = state.value === frame && actor.output.current == frame

    @JvmSynthetic
    internal suspend fun savePagePins(
        frame: SessionState,
        pins: PersistentList<ViewState.PagePin>,
    ): Boolean =
        actor.mailbox.barrier(actor.reader) {
            if (!canBookmark(frame)) return@barrier false
            actor.update(frame.viewState.copy(player = frame.viewState.player.copy(pagePins = pins)))
            true
        }

    public fun debugHash(): String? = if (storage?.debug == true) WorldHash.of(state.value.view.raw) else null
}
