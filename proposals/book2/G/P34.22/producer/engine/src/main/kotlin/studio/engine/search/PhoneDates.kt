package studio.engine.search

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.engine.files.RevealedFiles
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** One playback and language. Renderer captures, acknowledgements and disposal run on the UI thread. */
public class PhoneDates(
    private val session: TitleSession,
    private val title: TitlePack,
    private val tokens: DateTokens,
) : AutoCloseable {
    private val search = SessionSearch(session, title) { session.fileProjection(session.state.value) }

    private class Publication(val rows: DateHistory? = null)
    private val history = MutableStateFlow<Publication?>(Publication())
    private var pending: Render? = null
    public val updates: StateFlow<Any?> = history.asStateFlow()

    /** Capture before rendering. Only the newest draw may acknowledge, regardless of callback order. */
    public fun acknowledge(frame: SessionState): Render? {
        val grant = session.fileProjection(frame) ?: return null
        if (history.value == null || !search.visible(frame)) return null
        return Render(frame, grant).also { pending = it }
    }

    public inner class Render internal constructor(private val frame: SessionState, private val grant: RevealedFiles) :
        (List<DisplayedRow>) -> Boolean {
        private val transcripts = session.shownTranscripts.snapshot(frame)
        private var accepted: Publication? = null

        override fun invoke(rows: List<DisplayedRow>): Boolean {
            if (pending !== this) return false
            val next = Publication(DateHistory(frame, grant, rows.toList()))
            if (pending !== this) return false
            pending = null
            val before = history.value ?: return false
            if (!search.visible(frame) || session.fileProjection(frame) !== grant) return false
            if (session.shownTranscripts.snapshot(frame) !== transcripts) return false
            accepted = next
            return history.compareAndSet(before, next)
        }

        /** A late disposal must never clear a successor, including a redraw on the same frame. */
        public fun withdraw() {
            if (pending === this) pending = null
            val shown = accepted ?: return
            accepted = null
            history.compareAndSet(shown, Publication())
        }
    }

    override fun close() {
        pending = null
        history.value = null
    }

    /** A season address can share both thread and sequence with a live row. Never open it as live. */
    public class Field internal constructor(
        public val shown: RevealedDateField<Ctx>,
        public val earlier: HistoryItem?,
        public val target: Target? = null,
    )

    public class Page internal constructor(
        public val fields: List<Field>,
        public val current: () -> Boolean,
    )

    /** Run on the search dispatcher. History precedes this episode's append-ordered fields. */
    public suspend fun read(frame: SessionState): Page {
        val grant = session.fileProjection(frame)
        val publication = history.value ?: return Page(emptyList()) { false }
        val shown = publication.rows
        val receipts = session.shownTranscripts.snapshot(frame)
        val visible = search.visible(frame)
        fun current() = session.state.value === frame && session.fileProjection(frame) === grant &&
            session.shownTranscripts.snapshot(frame) === receipts && history.value === publication &&
            search.visible(frame) == visible
        if (!visible || grant == null || !current()) return Page(emptyList(), ::current)

        val earlierMessages = search.readEarlier(frame) ?: return Page(emptyList(), ::current)
        if (!current()) return Page(emptyList(), ::current)
        val fields = mutableListOf<Field>()
        for ((entry, text) in earlierMessages.entries()) {
            currentCoroutineContext().ensureActive()
            val earlier = earlierMessages.at(entry.location) ?: continue
            field(entry.location, text, earlier)?.let(fields::add)
        }
        if (!current()) return Page(emptyList(), ::current)
        val chats = with(search) { grant.chatRows(frame) }
        fields.addAll(live(frame, chats, receipts))
        if (shown?.frame === frame && shown.grant === grant && current()) {
            shown.visit(title, chats) { location, text, target ->
                field(location, text, target = target)?.let(fields::add)
            }
        }
        return Page(if (current()) fields else emptyList(), ::current)
    }

    private fun field(
        location: Location<Ctx>,
        text: String,
        earlier: HistoryItem? = null,
        target: Target? = null,
    ): Field? {
        val keys = tokens.keys(text)
        if (keys.isEmpty()) return null
        return Field(RevealedDateField(location, text, keys), earlier, target)
    }

    private suspend fun live(
        frame: SessionState,
        chats: Map<Ctx, List<Item>>,
        receipts: Map<Int, DisplayedText>,
    ): List<Field> {
        val fields = mutableListOf<Field>()
        for ((context, items) in chats) {
            for (item in items) {
                currentCoroutineContext().ensureActive()
                if (item !is Item.Bubble || item.seq > frame.view.revealed) continue
                val kind = when (item.body) {
                    is Body.Text, is Body.Forward -> SearchField.MESSAGE
                    is Body.Doc -> SearchField.FILE_NAME
                    is Body.Media -> SearchField.CAPTION
                }
                val location = Location(context, item.seq.toLong(), kind)
                field(location, item.body.shownText())?.let(fields::add)
                val receipt = receipts[item.seq] ?: continue
                if (receipt.context == context && receipt.source === item && receipt.field == SearchField.TRANSCRIPT) {
                    field(location.copy(field = receipt.field), receipt.text)?.let(fields::add)
                }
            }
        }
        fields.sortBy { it.shown.seq }
        return fields
    }
}
