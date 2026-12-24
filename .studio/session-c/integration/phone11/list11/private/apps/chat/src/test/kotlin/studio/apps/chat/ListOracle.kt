package studio.apps.chat

import studio.engine.ListBestRoute
import studio.engine.query.mediaPreview
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body

/** Derive independently ordered previews from the engine-only route, with no UI cells in the oracle. */
internal class ListOracle(private val plan: ListBestRoute) {
    fun expected(moment: ListMoment, state: SessionState): List<ListObservation> {
        val world = plan.replay[moment.ordinal]
        val through = plan.milestones[moment.ordinal]
        check(state.view.revealed == through)
        return world.cast.threads.filter { it.host == plan.app }.mapNotNull { def ->
            val items = world.threads[def.id]?.items.orEmpty().filter { it.seq <= through }
            if (items.isEmpty() && !def.preexisting) return@mapNotNull null
            val last = items.lastOrNull()?.seq
            val preview = items.asReversed().firstNotNullOfOrNull { preview(world, def, it, state) }
            val throughRead = state.readThrough[def.id] ?: 0
            val unread = items.count { row ->
                val from = when (row) {
                    is Item.Bubble -> row.from
                    is Item.Deleted -> row.from
                    else -> null
                }
                def.kind != ThreadKind.ARCHIVE && row.seq > throughRead && from != null && from != world.player
            }
            last to E1ListCheckpointsTest.observe(def.id, preview?.first, preview?.second.orEmpty(), unread)
        }.sortedByDescending { it.first }.map { it.second }
    }

    private fun preview(
        world: World,
        def: ThreadDef,
        row: Item,
        state: SessionState,
    ): Pair<PreviewCategory, String>? {
        val words = plan.words
        val kind: PreviewCategory
        var line: String
        when (row) {
            is Item.Bubble -> {
                val text = (row.body as? Body.Text)?.text
                kind = if (text == null) PreviewCategory.MEDIA else PreviewCategory.TEXT
                line = text ?: media(state, def.id, row.seq) ?: words.text(LexKeys.NOTICE_MEDIA)
                if (def.kind == ThreadKind.GROUP) {
                    val author = world.cast.contacts.singleOrNull { it.id == row.from }?.name
                    val short = author?.trim()?.substringBefore(' ')
                    if (!short.isNullOrBlank()) {
                        line = words.text(LexKeys.CHAT_GROUP_PREVIEW, "sender" to short, "preview" to line)
                    }
                }
            }
            is Item.Pill -> {
                kind = PreviewCategory.PILL
                line = media(state, def.id, row.seq) ?: row.event.fields["label"] ?: row.event.fields["text"] ?: return null
            }
            is Item.Deleted -> {
                kind = PreviewCategory.PILL
                line = words.text(LexKeys.CHAT_DELETED)
            }
            else -> return null
        }
        return kind to line.replace(Regex("[\\r\\n\\u0085\\u2028\\u2029]+"), " ")
    }

    private fun media(state: SessionState, id: ThreadId, seq: Int): String? {
        val row = state.view.items(studio.script.model.ir.OpContext.InThread(id)).singleOrNull { it.seq == seq }
        return row?.let { state.view.mediaPreview(id, it, plan.words)?.text }
    }
}
