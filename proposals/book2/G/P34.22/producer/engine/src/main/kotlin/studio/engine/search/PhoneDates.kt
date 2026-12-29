package studio.engine.search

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

    public class Page internal constructor(
        public val fields: List<RevealedDateField<Ctx>>,
        public val current: () -> Boolean,
    )

    public fun read(frame: SessionState): Page {
        val grant = session.fileProjection(frame)
        val receipts = session.shownTranscripts.snapshot(frame)
        val visible = search.visible(frame)
        fun current() = session.state.value === frame && session.fileProjection(frame) === grant &&
            session.shownTranscripts.snapshot(frame) === receipts && search.visible(frame) == visible
        if (!visible || grant == null || !current()) return Page(emptyList(), ::current)

        val fields = mutableListOf<RevealedDateField<Ctx>>()
        for ((context, items) in with(search) { grant.chatRows(frame) }) {
            for (item in items) {
                if (item !is Item.Bubble || item.seq > frame.view.revealed) continue
                fun add(field: SearchField, text: String) {
                    val keys = tokens.keys(text)
                    if (keys.isEmpty()) return
                    val at = Location(context, item.seq.toLong(), field)
                    fields.add(RevealedDateField(at, text, keys))
                }
                val field = when (item.body) {
                    is Body.Text, is Body.Forward -> SearchField.MESSAGE
                    is Body.Doc -> SearchField.FILE_NAME
                    is Body.Media -> SearchField.CAPTION
                }
                add(field, item.body.shownText())
                val receipt = receipts[item.seq] ?: continue
                if (receipt.context == context && receipt.source === item && receipt.field == SearchField.TRANSCRIPT) {
                    add(receipt.field, receipt.text)
                }
            }
        }
        fields.sortBy { it.seq }
        return Page(if (current()) fields else emptyList(), ::current)
    }
}
