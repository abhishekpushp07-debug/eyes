package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.liveAttachment
import studio.apps.chat.thread.unreadDivider
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.evidenceSource
import studio.engine.query.Timeline as Frame

private const val PREVIOUS_MINUTE = -1L
private const val BOTTOM = 0
private const val TYPING = Long.MIN_VALUE + 1

@Composable
internal fun messengerTimeline(
    host: AppPluginHost,
    route: ChatRoute.Thread,
    covered: Boolean,
    shared: TypingPresence? = null,
) {
    val thread = route.threadId
    val data = remember(host, thread) { host.session.timeline(OpContext.InThread(thread)) }
    val timeline by data.collectAsStateWithLifecycle(initialValue = null)
    val current = timeline ?: return
    val cast = host.title.cast
    val definition = cast.threads.firstOrNull { it.id == thread } ?: return
    val player = cast.contacts.singleOrNull { it.kind == ContactKind.ME } ?: return
    val state = rememberLazyListState()
    val playback = host.chatPlayback()
    val swap =
        if (shared != null && playback != null) {
            rememberTypingSwap(playback, thread, shared, Studio.reduceMotion)
        } else {
            null
        }
    val visit = remember(playback, route, swap, state) { ConversationVisit(route, playback, swap, state) }
    val cues = rememberChatCues(host)
    val selected = remember(cues) { ConversationSelection { cues.request(ChatEvent.SELECT) } }
    conversationViewport { width, content ->
        val painter = rememberMessageGraphics(host, definition, width, player.id, selected)
        val messages = remember(current.items) { RevealedRows(current) }
        val display = remember(host, painter, width, selected, visit) { Display(host, painter, width, selected, visit) }
        messageActions(host, selected, painter, messages) { modal ->
            liveConversation(host, thread, scrollToBottom = { state.requestScrollToItem(BOTTOM) }) {
                val gestures = rememberQuoteGestures(cues)
                val obscured = covered || modal || LocalViewerCoverage.current?.open == true
                Box(content) {
                    visit.publish(messages, player.id, obscured) { batch ->
                        display.body(current, messages, gestures, batch, obscured)
                    }
                }
            }
        }
    }
}

@Stable
private class Display(
    val host: AppPluginHost,
    val graphics: MessageGraphics,
    val width: Int,
    val selection: ConversationSelection,
    val visit: ConversationVisit,
) {
    val swap = visit.swap
    val divider = visit.divider
    val thread = graphics.cast.thread
    val words = ChatStrings(host.lex)
    val events = PillRegistry.standard(host.lex)
    val menu = host.lex.text(LexKeys.LIVE_MENU_INFO)

    @Composable
    fun body(
        frame: Frame,
        messages: RevealedRows,
        gestures: QuoteGestures,
        batch: ArrivalBatch,
        covered: Boolean,
    ) {
        val state = visit.state
        val speaker = speaker(frame, LocalChatSkin.current.typing)
        val dots = swap?.showsSlot ?: (speaker != null)
        val rows =
            remember(graphics, messages, dots) {
                graphics.warm(frame.items)
                Timeline(Stream(messages, dots), { it?.seq?.toLong() ?: TYPING }, ::kind)
            }
        jumpTarget(visit.route.at, rows, state, selection.jump, Studio.reduceMotion)
        val follow = rememberFollowLatest(state, rows, graphics.cast.player, covered)
        val clock by host.session.storyClock.collectAsStateWithLifecycle(initialValue = null)
        val day = clock?.date
        val draw: @Composable (Item?) -> Unit =
            remember(this, messages, day, gestures, batch, speaker) {
                { item ->
                    if (item == null) {
                        typing(speaker?.name)
                    } else {
                        val index = messages.items.binarySearchBy(item.seq) { it.seq }
                        if (index >= BOTTOM) row(messages, index, day, gestures, batch)
                    }
                }
            }
        Box(Modifier.fillMaxSize()) {
            val watch = follow.watch()
            val placement = if (visit.route.at == null) watch else with(selection.jump) { watch.listFade() }
            conversationTimeline(rows, state, placement, !covered && follow.followBottom, draw)
            if (frame.canShowEarlier(covered)) earlierMessage(host, thread.id)
            if (!covered) follow.chip(words, Modifier.align(Alignment.BottomCenter))
            floatingDateChip(state, frame.items::dateFor, Modifier.align(Alignment.TopCenter)) {
                Pill(dateLabel(it, day))
            }
        }
    }

    private fun speaker(
        frame: Frame,
        enabled: Boolean,
    ): Contact? {
        if (swap != null || !enabled) return null
        if (thread.kind != ThreadKind.CHAT && thread.kind != ThreadKind.GROUP) return null
        val id = frame.typing?.contact ?: return null
        return host.title.cast.contacts.firstOrNull {
            it.id == id && it.kind == ContactKind.PERSON && it.typing.indicator
        }
    }

    @Composable
    private fun typing(name: String?) {
        val playback = visit.playback
        val pill = PillStyle(Studio.colors.bubbleIn, Studio.type.label.copy(color = Studio.colors.accent))
        val style = TypingStyle(pill, Studio.colors.accent, words.typing)
        if (playback != null && swap != null) {
            typingSlot(playback, swap, style)
        } else {
            typingRow(name.takeIf { thread.kind == ThreadKind.GROUP }, style, still = Studio.reduceMotion)
        }
    }

    private fun dateLabel(
        date: StoryDate,
        today: StoryDate?,
    ): String =
        when {
            date == today -> {
                host.lex.text(LexKeys.CHAT_TODAY)
            }

            today != null && date == (StoryInstant(today, StoryClock(BOTTOM)) + PREVIOUS_MINUTE).date -> {
                host.lex.text(LexKeys.CHAT_YESTERDAY)
            }

            else -> {
                date.format()
            }
        }

    @Composable
    private fun row(
        messages: RevealedRows,
        index: Int,
        day: StoryDate?,
        gestures: QuoteGestures,
        batch: ArrivalBatch,
    ) {
        val items = messages.items
        val item = items[index]
        val previous = items.getOrNull(index.dec())
        val next = items.getOrNull(index.inc())
        if (item.endsCall(previous, thread.id)) return
        val outgoing = ((item as? Item.Bubble)?.from ?: (item as? Item.Deleted)?.from) == graphics.cast.player
        val from = (item as? Item.Bubble)?.from
        val first = differentSender(from, previous)
        val last = differentSender(from, next)
        val gap = if (last) Studio.dimens.space8 + Studio.dimens.space2 else Studio.dimens.space2
        Column(
            Modifier.fillMaxWidth().padding(bottom = gap),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            val date = item.at?.date
            if (date != null && previous?.at?.date != date) {
                Pill(
                    dateLabel(date, day),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Studio.dimens.space8),
                )
            }
            if (divider != null && item.seq.toLong() == divider.first) {
                unreadDivider(divider, words::divider, Studio.type.label.copy(color = Studio.colors.accent))
            }
            visibleReplacement(item, outgoing) { shown ->
                if (shown is Item.Bubble) {
                    gestures.bubble(shown, outgoing) { enter(shown, first, last, batch, previous.typedAt()) }
                } else {
                    eventRow(shown.replacedByCall(next, thread.id), host, events, thread.id)
                }
            }
        }
    }

    @Composable
    private fun enter(
        item: Item.Bubble,
        first: Boolean,
        last: Boolean,
        batch: ArrivalBatch,
        typed: StoryInstant?,
    ) {
        val key = item.seq.toLong()
        val replacesDots = remember(swap, key) { swap?.exit?.row == key }
        if (swap != null && replacesDots) {
            val label = Studio.type.label.copy(color = Studio.colors.accent)
            val pill = PillStyle(Studio.colors.bubbleIn, label)
            val style = TypingStyle(pill, Studio.colors.accent, words.typing)
            typingArrival(swap, key, style) { bubble(item, first, last, it, typed) }
        } else {
            arrivalLayer(batch, key, DisplayClock::monotonicMs) { bubble(item, first, last, it, typed) }
        }
    }

    @Composable
    private fun bubble(
        item: Item.Bubble,
        first: Boolean,
        last: Boolean,
        layer: Modifier,
        typed: StoryInstant?,
    ) {
        val key = item.seq.toLong()
        if (item.meta.forwarded) {
            messageDecoration(
                host.lex.text(LexKeys.CHAT_FORWARDED),
                Studio.type.meta.copy(color = Studio.colors.onSurfaceLow),
                false,
            )
        }
        val source = layer.evidenceSource(thread.id, item.seq)
        if (item.body is Body.Text) {
            val modifier = source.selectMessage(key, selection.state, menu)
            val input = remember(item, first, typed) { graphics.cast.input(item, first, typed) }
            graphics.drawMessage(item, input, last, modifier, selection)
        } else {
            Box(source) { liveAttachment(host, thread.id, item, width) { selection.state.longPress(key) } }
        }
    }
}

private fun List<Item>.dateFor(seq: Long): StoryDate? {
    val row = getOrNull(binarySearchBy(seq) { it.seq.toLong() })
    return row?.at?.date
}

private fun differentSender(
    from: ContactId?,
    neighbour: Item?,
): Boolean = from == null || (neighbour as? Item.Bubble)?.from != from

private fun kind(item: Item?): RowKind =
    when (item) {
        null -> RowKind.TYPING
        is Item.Bubble -> if (item.body is Body.Text) RowKind.BUBBLE else RowKind.MEDIA
        is Item.Narration -> RowKind.NARRATION
        is Item.PlayerAction -> RowKind.ACTION
        is Item.PinDrop -> RowKind.PIN
        is Item.CardEarned -> RowKind.CARD
        is Item.Deleted -> RowKind.DELETED
        is Item.Pill, is Item.SceneHeader -> RowKind.PILL
    }
