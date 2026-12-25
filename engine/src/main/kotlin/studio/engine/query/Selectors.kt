package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorState
import studio.engine.director.LockState
import studio.engine.director.Notice
import studio.engine.search.BoundFileSearch
import studio.engine.search.BoundPhoneSearch
import studio.engine.search.allowedSearchOptions
import studio.engine.search.submitSearchOption
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.StatusIndicator
import studio.script.model.TitleManifest
import studio.script.model.ir.AssetRef
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.ir.VisibleInfo
import studio.script.model.pack.TitlePack

public val TitleSession.selectors: Selectors get() = Selectors(state)

/** Only the data for the subscribed screen is projected. All projections start with the revealed prefix. */
public class Selectors(
    private val states: StateFlow<SessionState>,
) {
    public val conversationRows: Flow<PersistentList<ConversationRow>> = states.conversationRows()
    public val threadRows: Flow<PersistentList<ThreadRow>> =
        conversationRows.map { rows -> rows.map { it.row }.toPersistentList() }.distinctUntilChanged()
    public val notices: Flow<PersistentList<Notice>> = select { it.director.notices }
    public val interaction: Flow<InteractionView?> = select { it.interaction }
    public val storyClock: Flow<StoryInstant?> = select { it.view.storyClock }
    public val currentClock: StoryInstant? get() = states.value.view.storyClock
    public val pins: Flow<Pins> = select { it.visiblePins() }
    public val lock: Flow<LockState> = select { it.director.run { LockState(locked, lockText, ending) } }

    /** Read the settled result of a permission dialog declared for this episode. */
    public fun permissionIndicator(choice: StatusIndicator.DialogChoice): Flow<Boolean> =
        states.permissionIndicator(choice)

    /** Typed, revealed rows only. A later VM publication cannot expose a grant ahead of the director. */
    public fun groupInfo(thread: ThreadId): Flow<VisibleInfo?> =
        states
            .distinctUntilChanged { previous, next ->
                previous.view.raw === next.view.raw && previous.view.pack === next.view.pack &&
                    previous.view.revealed == next.view.revealed && previous.status == next.status &&
                    previous.playback == next.playback
            }.map { state ->
                val view = state.view
                val active = state.status == SessionStatus.PLAYING || state.status == SessionStatus.EPISODE_ENDED
                view.pack?.takeIf { active }?.let { view.raw.infoAt(it, thread, view.revealed) }
            }.distinctUntilChanged(::sameGroupInfo)

    /** Validate the displayed page again at tap time, even before the UI observes a newer frame. */
    public fun canAnswerInfo(
        prompt: InteractionView,
        page: VisibleInfo,
    ): Boolean = states.value.acceptsInfoAnswer(prompt, page)

    /** One visible message behind a held story pin, with no raw binding or hidden interaction data. */
    public class PinOrigin internal constructor(
        public val thread: ThreadId,
        public val label: String,
        public val seq: Int,
        public val image: AssetRef?,
    )

    public fun pinOrigin(id: PinId): PinOrigin? = states.value.pinOrigin(id)

    public fun clueScope(): String? = states.value.clueScope()

    /** All personal evidence uses the same budget, including saved pages and document lines. */
    public fun canSavePin(): Boolean = states.value.hasPinRoom()

    /** Recipient names and times of already revealed actions. Never includes a score or a result. */
    public class PinFacts internal constructor(
        public val savedAt: String?,
        public val shownTo: PersistentList<String>,
        public val alreadyShown: Boolean,
        public val recipient: String?,
    )

    public fun pinFacts(key: String): PinFacts? = states.value.let { it.pinFacts(key, it.visiblePins()) }

    /** Only revealed proof conversations still accepting this held item. */
    public class ProofChoice internal constructor(
        public val index: Int,
        public val line: AnchorView,
        public val recipient: String?,
    )

    public fun proofChoices(key: String): PersistentList<ProofChoice> =
        states.value.let { it.proofChoices(key, it.visiblePins()) }

    public fun comparisonSource(): AnchorView? = states.value.comparisonSource()

    public fun matchingOffer(
        thread: ThreadId,
        seq: Int,
    ): PinId? = states.value.matchingOffer(thread, seq)

    /** Publish a header's status in the same frame as the line that changed it. */
    public fun header(thread: ThreadId): Flow<Pair<Timeline, DirectorState.PeerStatus?>> {
        val context = OpContext.InThread(thread)
        return states
            .map { state -> state.timeline(context) to state.director.presence[thread] }
            .distinctUntilChanged { old, next -> old.second == next.second && sameTimeline(old.first, next.first) }
    }

    public fun timeline(ctx: Ctx): Flow<Timeline> = states.map { it.timeline(ctx) }.distinctUntilChanged(::sameTimeline)

    /** A partial narration and its eventual complete row are published in the same frame. */
    public class Conversation internal constructor(
        public val timeline: Timeline,
        public val releasing: PersistentList<String>?,
    )

    public fun currentConversation(thread: ThreadId): Conversation =
        states.value.visibleConversation(OpContext.InThread(thread))

    private fun SessionState.visibleConversation(context: OpContext.InThread): Conversation =
        Conversation(timeline(context), releasingBeats(context))

    public fun conversation(thread: ThreadId): Flow<Conversation> {
        val context = OpContext.InThread(thread)
        return states
            .map { it.visibleConversation(context) }
            .distinctUntilChanged { old, next ->
                old.releasing === next.releasing && sameTimeline(old.timeline, next.timeline)
            }
    }

    /** Localized text and the skin's glyph name for an already revealed attachment. */
    @ConsistentCopyVisibility
    public data class MediaPreview internal constructor(
        public val glyph: String,
        public val text: String,
    ) {
        override fun toString(): String = "MediaPreview(glyph=$glyph)"
    }

    private fun <T> select(project: (SessionState) -> T): Flow<T> = states.map { project(it) }.distinctUntilChanged()

    /** A disclosed file and its individually addressable passages. Candidate order follows the directory. */
    public class ArgumentFile internal constructor(
        public val file: FileDef,
        public val template: String?,
        public val passages: PersistentList<Pair<Target, String>>,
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

        /** Handwritten entries only. A page still being edited has no searchable text. */
        public val text: String get() = signedText()
    }

    public interface NotebookReader {
        public fun badged(state: SessionState): Boolean

        public fun page(state: SessionState): NotebookPage?

        public fun signed(state: SessionState): PersistentList<NotebookPage>

        public suspend fun previous(state: SessionState): PersistentList<NotebookPage>

        public suspend fun bookmarks(state: SessionState): PersistentList<NotebookPage>

        public suspend fun setBookmark(
            state: SessionState,
            page: NotebookPage,
            saved: Boolean,
        ): Boolean

        public suspend fun search(
            state: SessionState,
            text: String,
        ): PersistentList<NotebookPage>

        public fun inline(state: SessionState): InteractionView?

        public fun narration(
            state: SessionState,
            page: Int,
            after: Int,
        ): String?

        public fun synced(state: SessionState): String?

        public companion object {
            public operator fun invoke(
                session: TitleSession,
                manifest: TitleManifest,
            ): NotebookReader = BoundNotebookReader(session, manifest)
        }
    }

    /** A revealed address and folded token offsets. Resolve the bubble again in the current view before rendering. */
    public class MessageMatch internal constructor(
        public val thread: ThreadId,
        public val seq: Int,
        public val offsets: PersistentList<Int>,
        public val earlier: HistoryItem? = null,
        public val transcript: String? = null,
    )

    public interface PhoneSearch : AutoCloseable {
        /** Read only validated, completed episodes on first search. Never replay while mounting the field. */
        public suspend fun prepareHistory()

        public suspend fun days(): PersistentList<StoryDate> = emptyList<StoryDate>().toPersistentList()

        public fun query(
            text: String,
            from: StoryInstant? = null,
            to: StoryInstant? = null,
            thread: ThreadId? = null,
        ): PersistentList<MessageMatch>

        public fun countBetween(
            from: StoryInstant,
            to: StoryInstant,
        ): Int

        public fun acceptsMessages(frame: SessionState): Boolean

        public fun confirm(
            frame: SessionState,
            thread: ThreadId,
            seq: Int,
            miss: () -> Unit,
            completed: (Boolean) -> Unit,
        ): Boolean

        public companion object {
            public operator fun invoke(
                session: TitleSession,
                title: TitlePack,
            ): PhoneSearch = BoundPhoneSearch(session, title)
        }
    }

    public interface FileSearch {
        public fun find(text: String): PersistentList<AssetId>

        /** One-based first content match for each file, or zero for a name-only match. */
        public fun firstLines(text: String): PersistentMap<AssetId, Int>

        public companion object {
            public operator fun invoke(
                displayed: FileDirectory,
                lines: (FileDef) -> List<String>,
            ): FileSearch = BoundFileSearch(displayed, lines)
        }
    }
}

private fun SessionState.timeline(ctx: Ctx): Timeline =
    Timeline(
        view.items(ctx),
        director.visibleTyping[ctx]?.takeIf { it.context == ctx },
        director.composing?.takeIf { it.context == ctx },
        director.ready?.takeIf { it.context == ctx },
        director.draft?.takeIf { it.context == ctx },
    )

public fun TitleSession.argumentFiles(frame: SessionState): PersistentList<ArgumentFile> = visibleArgumentFiles(frame)

/** Only choices supported by a message already on this playback can be confirmed. */
public fun TitleSession.searchOptions(
    frame: SessionState,
    misses: Int,
): PersistentList<OptionView> = allowedSearchOptions(frame, misses)

public fun TitleSession.confirmSearchOption(
    frame: SessionState,
    option: OptionView,
    misses: Int,
    completed: (Boolean) -> Unit,
): Boolean = submitSearchOption(frame, option, misses, completed = completed)
