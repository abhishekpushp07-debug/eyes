package studio.engine.search

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** One playback. Combine ordinary search with acknowledged, still-revealed evidence. */
public class PhoneDates(
    private val session: TitleSession,
    private val title: TitlePack,
    private val tokens: DateTokens,
) {
    private val search = SessionSearch(session, title) { session.fileProjection(session.state.value) }

    private val history = MutableStateFlow<DateHistory?>(null)
    public val updates: StateFlow<Any?> = history.asStateFlow()

    /** Capture before rendering. Publish the complete displayed history once, including empty on withdrawal. */
    public fun acknowledge(frame: SessionState): ((List<DisplayedRow>) -> Boolean)? {
        val before = history.value
        val grant = session.fileProjection(frame) ?: return null
        if (!search.visible(frame)) return null
        return { rows ->
            val next = DateHistory(frame, grant, rows.toList())
            search.visible(frame) && session.fileProjection(frame) === grant && history.compareAndSet(before, next)
        }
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
        val shown = history.value
        val receipts = session.shownTranscripts.snapshot(frame)
        val visible = search.visible(frame)
        fun current() = session.state.value === frame && session.fileProjection(frame) === grant &&
            session.shownTranscripts.snapshot(frame) === receipts && history.value === shown &&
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
