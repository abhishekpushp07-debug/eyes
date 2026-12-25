package studio.ui.phone.notify

import studio.engine.director.DirectorState
import studio.engine.director.Notice
import studio.engine.director.RevealedWorld
import studio.engine.query.MediaPreview
import studio.engine.query.incomingMessages
import studio.engine.query.mediaPreview
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber
import studio.engine.director.NoticeKind as SourceKind

internal sealed interface NoticeTarget {
    data class Open(
        val context: Ctx,
    ) : NoticeTarget

    data class Reminder(
        val row: ReminderRow,
    ) : NoticeTarget

    data class External(
        val seq: Long,
        val app: AppNotice,
    ) : NoticeTarget

    fun tap(
        open: (Ctx) -> Unit,
        dismiss: (Long) -> Unit,
    ) {
        when (this) {
            is Open -> open(context)
            is Reminder -> dismiss(row.seq)
            is External -> dismiss(seq)
        }
    }
}

/** Keep this projection for the lifetime of the revealed prefix, including focus and typing changes. */
internal class NoticePrefix(
    private val view: RevealedWorld,
    private val threads: List<ThreadReadState>,
    val passive: List<Arrival<NoticeTarget>>,
    val batches: Set<Int>,
    private val history: (OpContext.InThread) -> List<Item> = view::items,
) {
    val through: Int get() = view.revealed

    /** A director can request attention before delivery. Never inspect beyond the paired prefix. */
    fun item(notice: Notice): Item? {
        val thread = notice.context as? OpContext.InThread ?: return null
        val seq = notice.seq ?: return null
        if (seq > through || notice.part != FIRST) return null
        val items = history(thread)
        val item = items.getOrNull(items.binarySearchBy(seq) { it.seq }) ?: return null
        if (item is Item.Bubble && item.from != notice.sender) return null
        if (item is Item.Deleted && item.from != notice.sender) return null
        return item
    }

    fun media(
        notice: Notice,
        item: Item?,
        words: Lexicon,
    ): MediaPreview? {
        if (item == null || item is Item.Deleted) return null
        val thread = notice.context as? OpContext.InThread ?: return null
        return view.mediaPreview(thread.id, item, words)
    }

    fun card(notice: Notice): Item.CardEarned? {
        val seq = notice.seq ?: return null
        if (seq > through || notice.part != FIRST) return null
        val rows = view.items(notice.context)
        return rows.getOrNull(rows.binarySearchBy(seq) { it.seq }) as? Item.CardEarned
    }

    fun call(
        notice: Notice,
        original: Arrival<NoticeTarget>,
    ): Arrival<NoticeTarget> {
        val thread = notice.context as? OpContext.InThread ?: return original
        val seq = notice.seq ?: return original
        if (seq > through) return original
        val items = view.items(thread)
        val pill = items.getOrNull(items.binarySearchBy(seq) { it.seq }) as? Item.Pill ?: return original
        val call = pill.callRow(thread.id, original.sender) ?: return original
        return original.copy(preview = checkNotNull(call.pill(thread.id)), glyph = pill.event.kind)
    }

    fun badges(marks: Map<ThreadId, Long>): BadgeCounts = Badges.fromPrefix(threads, marks)
}

/** Create a fresh center and read/dismissal state with each playback. Notice ids are episode-local. */
internal class DirectorNotices(
    title: TitlePack,
) {
    private val words = Lexicon.layered(Lexicons.defaults, Lexicon(title.lexicon))
    private val cards = title.manifest.cardSeries.associate { it.id to it.label }
    private val contacts = title.cast.contacts.associateBy { it.id }
    private val anonymous = contacts.filterValues { it.kind == ContactKind.UNKNOWN_NUMBER }.keys
    private val threads = title.cast.threads.associateBy { it.id }
    private val apps = title.manifest.apps.associate { it.id to it.label }
    private val external =
        title.manifest.apps
            .filter { it.kind == "external" }
            .associateBy { it.label }
    private val contexts =
        buildList {
            threads.keys.forEach { add(OpContext.InThread(it)) }
            apps.keys.forEach { add(OpContext.InApp(it)) }
            add(OpContext.InScene)
        }

    fun prefix(view: RevealedWorld): NoticePrefix {
        val messages =
            view.incomingMessages().map { (id, rows) ->
                ThreadReadState(threads.getValue(id).host, id, rows.map { it.toLong() })
            }
        val batches = mutableSetOf<Int>()
        val passive =
            buildList {
                for (context in contexts) {
                    for (item in view.items(context)) {
                        if (item !is Item.Pill) continue
                        if (item.event.kind == "banners") batches += item.seq
                        (item.reminder(context) ?: item.externalNotice())?.let(::add)
                    }
                }
            }
        return NoticePrefix(view, messages, passive, batches)
    }

    private fun Item.Pill.externalNotice(): Arrival<NoticeTarget>? {
        if (event.kind != "app.notice") return null
        val definition = external[event.fields["app"]] ?: return null
        val text = event.fields["text"] ?: return null
        val row = AppNotice(definition.id, definition.label, text, definition.icon)
        val target = NoticeTarget.External(seq.toLong(), row)
        return Arrival(order(seq), target, row.label, row.lines.joinToString("\n"))
    }

    fun select(
        state: DirectorState,
        prefix: NoticePrefix,
        readThrough: Map<ThreadId, Long> = emptyMap(),
        dismissed: Set<Long> = emptySet(),
    ): NoticeSelection<NoticeTarget> {
        require(prefix.through == state.revealed)
        if (state.ending != null) return NoticeSelection(emptyList(), prefix.badges(readThrough), locked = true)
        val retained = mutableMapOf<Long, String>()
        val notices =
            state.notices.mapNotNull {
                if (it.coveredByArrival(state)) return@mapNotNull null
                val item = prefix.item(it)
                val deleted = item as? Item.Deleted
                val row = revealedArrival(it, prefix, item) ?: return@mapNotNull null
                if (deleted?.lockKeeps == true) {
                    val original = arrival(it, state.revealed, null, deleted, PreviewSurface.LOCK)
                    if (original != null) retained[row.seq] = original.preview
                }
                row
            }
        val passive = prefix.passive.filterNot { (it.seq shr Int.SIZE_BITS) in dismissed }
        return NoticeSelection(
            (notices + passive).sortedBy { it.seq },
            prefix.badges(readThrough),
            state.focus?.let(NoticeTarget::Open),
            state.locked,
            NoticePresentation(prefix.batches, retained),
        )
    }

    fun revealedArrival(
        notice: Notice,
        prefix: NoticePrefix,
        item: Item? = prefix.item(notice),
    ): Arrival<NoticeTarget>? {
        val media = prefix.media(notice, item, words)
        val row = arrival(notice, prefix.through, media, item as? Item.Deleted) ?: return null
        return decorated(notice, prefix, row)
    }

    private fun decorated(
        notice: Notice,
        prefix: NoticePrefix,
        row: Arrival<NoticeTarget>,
    ): Arrival<NoticeTarget> =
        when {
            notice.kind == SourceKind.CALL -> prefix.call(notice, row)
            cards.isEmpty() -> row
            else -> prefix.card(notice)?.let { cardPreview(row, it) } ?: row
        }

    private fun cardPreview(
        row: Arrival<NoticeTarget>,
        award: Item.CardEarned,
    ): Arrival<NoticeTarget> {
        val series = cards[award.series] ?: return row
        val source = PreviewSource("$series · ${award.n} “${award.text}”")
        return row.copy(preview = Previews.text(source, PreviewSurface.BANNER))
    }

    private fun ThreadDef.hidden(notice: Notice): Boolean =
        isAnonymousNumber(anonymous) ||
            (kind != ThreadKind.GROUP && kind != ThreadKind.APP && notice.sender?.let(anonymous::contains) == true)

    private fun Notice.displaySender(hidden: Boolean): String? =
        contacts[sender]?.takeUnless { hidden || it.kind == ContactKind.UNKNOWN_NUMBER }?.name

    private fun Notice.label(
        thread: ThreadDef?,
        senderName: String?,
        hidden: Boolean,
    ): String? {
        val app = (context as? OpContext.InApp)?.id ?: thread?.host?.takeIf { kind == SourceKind.APP }
        return when {
            app != null -> apps[app]
            thread != null && hidden -> maskedNumber(thread.title)
            kind == SourceKind.GROUP -> thread?.title
            else -> senderName ?: thread?.title
        }
    }

    /** Director previews can precede disclosure. A sequence is an ordering key, never permission to inspect a line. */
    internal fun arrival(
        notice: Notice,
        revealed: Int,
        media: MediaPreview? = null,
        deleted: Item.Deleted? = null,
        surface: PreviewSurface = PreviewSurface.BANNER,
    ): Arrival<NoticeTarget>? {
        val id = notice.occurrence(revealed) ?: return null
        if (notice.kind == SourceKind.REMINDER) return null
        val thread = (notice.context as? OpContext.InThread)?.id?.let(threads::get)
        val hidden = thread?.hidden(notice) == true
        val sender = notice.displaySender(hidden)
        val label = notice.label(thread, sender, hidden) ?: return null
        val source =
            PreviewSource(
                if (notice.seq == null) "" else notice.preview,
                groupSender = sender?.takeIf { notice.kind == SourceKind.GROUP },
                mediaPhrase = media?.text,
                deletedPhrase = deleted?.let { words.text(LexKeys.CHAT_DELETED) },
                lockKeeps = deleted?.lockKeeps == true,
            )
        val text = Previews.text(source, surface)
        return Arrival(id, NoticeTarget.Open(notice.context), label, text, media?.glyph, yourTurn = notice.seq == null)
    }

    fun waiting(
        context: Ctx,
        revealed: Int,
    ): Arrival<NoticeTarget>? = arrival(Notice(context, null, "", SourceKind.MESSAGE), revealed)
}

/** Input can follow a message in free mode. Its route already exists on the message card. */
private fun Notice.coveredByArrival(state: DirectorState): Boolean =
    seq == null && state.notices.any { it.context == context && it.seq != null && it.kind != SourceKind.REMINDER }

private fun Item.Pill.reminder(context: Ctx): Arrival<NoticeTarget>? {
    val row = reminderRow((context as? OpContext.InThread)?.id) ?: return null
    return Arrival(order(seq), NoticeTarget.Reminder(row), row.quoted, row.clock)
}

/** Bundle positions are stable when focus clears a different thread from the same batch.
 * A waiting input sorts just after the revealed prefix. Its destination is displayed only as a safe label.
 */
internal fun Notice.occurrence(revealed: Int): Long? =
    when {
        seq != null && part >= FIRST -> {
            order(checkNotNull(seq)) + part
        }

        seq == null && sender == null && kind == SourceKind.MESSAGE && part == FIRST -> {
            order(revealed) +
                Int.MAX_VALUE
        }

        else -> {
            null
        }
    }

private fun order(seq: Int): Long = seq.toLong() shl Int.SIZE_BITS

private const val FIRST = 0
