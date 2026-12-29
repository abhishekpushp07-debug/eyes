package studio.engine.search

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import studio.engine.files.RevealedFiles
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.pack.TitlePack

/** One playback. Read only the chat projection that ordinary search admits. */
public class PhoneDates(
    private val session: TitleSession,
    title: TitlePack,
    private val tokens: DateTokens,
) {
    private val search = SessionSearch(session, title) { session.fileProjection(session.state.value) }

    /** A season address can share both thread and sequence with a live row. Never open it as live. */
    public class Field internal constructor(
        public val shown: RevealedDateField<Ctx>,
        public val earlier: HistoryItem?,
    )

    public class Page internal constructor(
        public val fields: List<Field>,
        public val current: () -> Boolean,
    )

    /** Run on the search dispatcher. History precedes this episode's append-ordered fields. */
    public suspend fun read(frame: SessionState): Page {
        val grant = session.fileProjection(frame)
        val receipts = session.shownTranscripts.snapshot(frame)
        val visible = search.visible(frame)
        fun current() = session.state.value === frame && session.fileProjection(frame) === grant &&
            session.shownTranscripts.snapshot(frame) === receipts && search.visible(frame) == visible
        if (!visible || grant == null || !current()) return Page(emptyList(), ::current)

        val history = search.readEarlier(frame) ?: return Page(emptyList(), ::current)
        if (!current()) return Page(emptyList(), ::current)
        val fields = mutableListOf<Field>()
        for ((entry, text) in history.entries()) {
            currentCoroutineContext().ensureActive()
            val earlier = history.at(entry.location) ?: continue
            field(entry.location, text, earlier)?.let(fields::add)
        }
        if (current()) fields.addAll(live(frame, grant, receipts))
        return Page(if (current()) fields else emptyList(), ::current)
    }

    private fun field(location: Location<Ctx>, text: String, earlier: HistoryItem? = null): Field? {
        val keys = tokens.keys(text)
        if (keys.isEmpty()) return null
        return Field(RevealedDateField(location, text, keys), earlier)
    }

    private suspend fun live(
        frame: SessionState,
        grant: RevealedFiles,
        receipts: Map<Int, DisplayedText>,
    ): List<Field> {
        val fields = mutableListOf<Field>()
        for ((context, items) in with(search) { grant.chatRows(frame) }) {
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
