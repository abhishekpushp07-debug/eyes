package studio.engine.query

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Receipt
import studio.engine.director.RevealedWorld
import studio.engine.director.Typing
import studio.engine.director.canShowTyping
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** Visibility can change without a new reveal or a change to either sender. */
internal val DirectorState.visibleTyping: Map<Ctx, Typing>
    get() =
        when {
            locked || gate != null || ending != null -> emptyMap()
            mode == DirectorMode.PAUSED || mode == DirectorMode.ENDED -> emptyMap()
            else -> typing
        }

private fun Typing.shownIn(
    thread: ThreadKind,
    contacts: Map<ContactId, Contact>,
): Boolean {
    if (thread != ThreadKind.CHAT && thread != ThreadKind.GROUP) return false
    if (contacts[contact]?.canShowTyping() == true) return true
    return thread == ThreadKind.GROUP && second?.let { contacts[it]?.canShowTyping() } == true
}

/** Pair a director snapshot with the matching immutable prefix. Never inspect pending dialogue. */
internal fun RevealedWorld.threadRows(
    title: TitlePack?,
    state: DirectorState,
    readThrough: Map<ThreadId, Long>,
    incoming: IncomingIds = incomingMessages(),
    media: ((ThreadId, Item) -> MediaPreview?)? = null,
): List<ThreadRowData> {
    require(title == null || title.manifest.id == raw.episode.title)
    require(state.revealed == revealed)
    val contacts = raw.cast.contacts.associateBy { it.id }
    val typing = state.visibleTyping
    val selections =
        raw.cast.threads.mapNotNull { thread ->
            if (thread.id !in raw.threads) return@mapNotNull null
            val context = OpContext.InThread(thread.id)
            val activities =
                items(context).recentActivities { item ->
                    val attachment =
                        when (item) {
                            is Item.Bubble, is Item.Pill -> media?.invoke(thread.id, item)
                            else -> null
                        }
                    preview(item, state.receipts[item.seq], attachment, thread.kind)
                }
            val peer = thread.members.firstOrNull { it != raw.player }
            val avatar =
                when (thread.kind) {
                    ThreadKind.GROUP, ThreadKind.UNKNOWN_NUMBER -> null
                    else -> contacts[peer]?.takeUnless { it.kind == ContactKind.UNKNOWN_NUMBER }?.avatar
                }
            ThreadSelection(
                thread,
                avatar,
                activities,
                readThrough[thread.id] ?: Long.MIN_VALUE,
                typing[context]?.takeIf { it.context == context }?.shownIn(thread.kind, contacts) == true,
            )
        }
    return ThreadRows.project(selections, storyClock) { row ->
        val ids = incoming[row.definition.id].orEmpty()
        val index = ids.binarySearchBy(row.readThrough) { it.toLong() }
        ids.size - if (index >= FOUND) index.inc() else index.inv()
    }
}

/** Keep latest activity time, but skip over narration and actions when choosing a preview. */
private inline fun List<Item>.recentActivities(preview: (Item) -> ThreadPreview?): List<RevealedActivity> =
    buildList {
        for (index in this@recentActivities.indices.reversed()) {
            val item = this@recentActivities[index]
            val text = preview(item)
            if (isEmpty() || text != null) {
                val dated = item is Item.Bubble && item.meta.dated
                add(RevealedActivity(item.seq.toLong(), item.at, text, false, dated))
            }
            if (text != null) break
        }
    }

private fun RevealedWorld.preview(
    item: Item,
    receipt: Receipt?,
    attachment: MediaPreview?,
    threadKind: ThreadKind,
): ThreadPreview? =
    when (item) {
        is Item.Bubble -> {
            val original = (item.body as? Body.Text)?.text
            val text = attachment?.text ?: original ?: phrase(LexKeys.NOTICE_MEDIA)
            val kind = if (original == null || attachment != null) ListPreviewKind.MEDIA else ListPreviewKind.TEXT
            val mine = item.from == raw.player
            val ticks = receipt?.takeIf { mine }?.toListReceipt()
            val sender =
                raw.cast.contacts
                    .firstOrNull { it.id == item.from }
                    ?.takeUnless { threadKind == ThreadKind.UNKNOWN_NUMBER || it.kind == ContactKind.UNKNOWN_NUMBER }
                    ?.name
            ThreadPreview(kind, text, sender, ticks, attachment?.glyph, mine)
        }

        is Item.Deleted -> {
            val text = phrase(LexKeys.CHAT_DELETED)
            ThreadPreview(ListPreviewKind.PILL, text)
        }

        is Item.Pill -> {
            item.pillPreview(attachment)
        }

        else -> {
            null
        }
    }

private fun RevealedWorld.phrase(key: String): String = raw.lexicon[key] ?: Lexicons.defaults.text(key)

private fun Item.Pill.pillPreview(attachment: MediaPreview?): ThreadPreview? {
    val text = attachment?.text ?: event.fields["label"] ?: event.fields["text"]
    return text?.let { ThreadPreview(ListPreviewKind.PILL, it, glyph = attachment?.glyph) }
}

private fun Receipt.toListReceipt(): ListReceipt =
    when (this) {
        Receipt.SENT -> ListReceipt.SENT
        Receipt.DELIVERED -> ListReceipt.DELIVERED
        Receipt.READ -> ListReceipt.READ
    }

private const val FOUND = 0
