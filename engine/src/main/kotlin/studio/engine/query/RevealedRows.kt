package studio.engine.query

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.Receipt
import studio.engine.director.RevealedWorld
import studio.engine.director.Typing
import studio.engine.director.canShowTyping
import studio.engine.director.passive
import studio.engine.edit.worded
import studio.engine.phone.conversationsInHand
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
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
            mode == DirectorMode.WAITING_FOCUS -> typing.filterKeys { it == focus }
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
        conversationsInHand.mapNotNull { thread ->
            val notice = state.waitingIn(thread.id)?.takeIf { thread.kind.acceptsNotices() }
            val known = thread.id in raw.threads || raw.facts?.threads?.contains(thread.id) == true
            if (thread.kind == ThreadKind.CALL || (!known && notice == null)) return@mapNotNull null
            val context = OpContext.InThread(thread.id)
            val waiting = notice?.let { waitingActivity(thread, it, contacts) }
            ThreadSelection(
                thread,
                thread.avatar(raw.player, contacts),
                activities(thread, state, media, waiting),
                readThrough[thread.id] ?: Long.MIN_VALUE,
                notice == null &&
                    typing[context]?.takeIf { it.context == context }?.shownIn(thread.kind, contacts) == true,
            )
        }
    return ThreadRows.project(selections, storyClock) { row ->
        val waiting = row.activities.firstOrNull()?.let { it.seq > revealed && it.countsAsUnread } == true
        incoming.unread(row.definition.id, row.readThrough, waiting)
    }
}

private fun ThreadDef.avatar(
    player: ContactId,
    contacts: Map<ContactId, Contact>,
): AssetId? {
    if (kind == ThreadKind.GROUP || kind == ThreadKind.UNKNOWN_NUMBER) return null
    val peer = members.firstOrNull { it != player }
    return contacts[peer]?.takeUnless { it.kind == ContactKind.UNKNOWN_NUMBER }?.avatar
}

private fun RevealedWorld.activities(
    thread: ThreadDef,
    state: DirectorState,
    media: ((ThreadId, Item) -> MediaPreview?)?,
    waiting: RevealedActivity?,
): List<RevealedActivity> {
    if (waiting?.preview != null) return listOf(waiting)
    val visible =
        worded(OpContext.InThread(thread.id)).recentActivities { item ->
            val attachment =
                when (item) {
                    is Item.Bubble, is Item.Pill -> media?.invoke(thread.id, item)
                    else -> null
                }
            preview(item, state.receipts[item.seq], attachment, thread.kind)
        }
    return if (waiting == null) visible else listOf(waiting) + visible
}

/** Only the announced sequence may supply a timestamp. Text always comes from the director, never the queue. */
private fun RevealedWorld.waitingActivity(
    thread: ThreadDef,
    notice: Notice,
    contacts: Map<ContactId, Contact>,
): RevealedActivity {
    val seq = notice.seq
    val timeline = raw.threads[thread.id]?.items
    val at =
        if (seq == null || timeline == null) {
            storyClock
        } else {
            timeline.getOrNull(timeline.binarySearchBy(seq) { it.seq })?.at ?: storyClock
        }
    val sender =
        contacts[notice.sender]?.takeUnless {
            thread.kind == ThreadKind.UNKNOWN_NUMBER ||
                it.kind == ContactKind.UNKNOWN_NUMBER
        }
    // A request for focus or a silent event moves the chat without erasing its last visible message.
    val preview =
        notice.preview
            .takeIf { seq != null && it.isNotBlank() }
            ?.let { ThreadPreview(ListPreviewKind.TEXT, it, sender?.name) }
    return RevealedActivity(seq?.toLong() ?: revealed.toLong().inc(), at, preview, brings(thread.id, notice))
}

/** Keep latest activity time, but skip over narration and player actions when choosing a preview. */
private inline fun List<Item>.recentActivities(preview: (Item) -> ThreadPreview?): List<RevealedActivity> =
    buildList {
        for (index in this@recentActivities.indices.reversed()) {
            val item = this@recentActivities[index]
            if (item.passive) continue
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

        else -> {
            pillPreview(item, attachment)
        }
    }

private fun RevealedWorld.pillPreview(
    item: Item,
    attachment: MediaPreview?,
): ThreadPreview? {
    val text = attachment?.text ?: raw.cast.eventText(item, raw.lexicon) ?: return null
    return ThreadPreview(ListPreviewKind.PILL, text, glyph = attachment?.glyph)
}

private fun RevealedWorld.phrase(key: String): String = raw.lexicon[key] ?: Lexicons.defaults.text(key)

private fun Receipt.toListReceipt(): ListReceipt =
    when (this) {
        Receipt.SENT -> ListReceipt.SENT
        Receipt.DELIVERED -> ListReceipt.DELIVERED
        Receipt.READ -> ListReceipt.READ
    }
