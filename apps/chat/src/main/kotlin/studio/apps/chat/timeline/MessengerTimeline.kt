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
import androidx.compose.runtime.rememberUpdatedState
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
import studio.apps.chat.live.typingSpeaker
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.liveAttachment
import studio.apps.chat.thread.unreadDivider
import studio.engine.director.Typing
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.evidenceSource

private const val BOTTOM = 0
private const val TYPING = Long.MIN_VALUE + 1
private const val RELEASING = Long.MIN_VALUE

@Composable
internal fun messengerTimeline(
    host: AppPluginHost,
    route: ChatRoute.Thread,
    covered: Boolean,
    shared: TypingPresence? = null,
) {
    val thread = route.threadId
    val data = remember(host, thread) { host.session.conversation(thread) }
    val initial = remember(data) { host.session.currentConversation(thread) }
    val current by data.collectAsStateWithLifecycle(initialValue = initial)
    val signal = current.timeline.typing
    val slot = remember(signal, current.releasing) { TimelineSlot(signal, current.releasing) }
    val cast = host.title.cast
    val definition = cast.threads.firstOrNull { it.id == thread } ?: return
    val player = cast.contacts.singleOrNull { it.kind == ContactKind.ME } ?: return
    val state = rememberLazyListState()
    val playback = host.chatPlayback()
    val swap =
        shared?.let { presence ->
            playback?.let { rememberTypingSwap(it, thread, presence, Studio.reduceMotion) }
        }
    val visit = remember(playback, route, swap, state) { ConversationVisit(route, playback, swap, state) }
    val cues = rememberChatCues(host)
    val selected = remember(cues) { ConversationSelection { cues.request(ChatEvent.SELECT) } }
    conversationViewport { width, content ->
        val painter = rememberMessageGraphics(host, definition, width, player.id, selected)
        val messages = remember(current.timeline.items) { RevealedRows(current.timeline) }
        val display = remember(host, painter, width, selected, visit) { Display(host, painter, width, selected, visit) }
        messageActions(host, selected, painter, messages) { modal ->
            liveConversation(host, thread, scrollToBottom = { state.requestScrollToItem(BOTTOM) }) {
                val gestures = rememberQuoteGestures(cues)
                val obscured = covered || modal || LocalViewerCoverage.current?.open == true
                Box(content) {
                    visit.publish(messages, player.id, obscured) { batch ->
                        display.body(slot, messages, gestures, batch, obscured)
                    }
                    val clear = current.timeline.canShowEarlier(obscured || current.releasing != null)
                    if (clear) earlierMessage(host, thread)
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
    val quoted = SubmittedRows(host, graphics.cast.thread.id)
    val swap = visit.swap
    val divider = visit.divider
    val thread = graphics.cast.thread
    val words = ChatStrings(host.lex)
    val events = PillRegistry.standard(host.lex)
    val menu = host.lex.text(LexKeys.LIVE_MENU_INFO)
    private val earlier = words.earlier(host.title.seeds, thread.id)

    @Composable
    fun body(
        frame: TimelineSlot,
        messages: RevealedRows,
        gestures: QuoteGestures,
        batch: ArrivalBatch,
        covered: Boolean,
    ) {
        val state = visit.state
        val presence = swap?.presence ?: standaloneTyping(frame.typing)
        val dots = swap?.showsSlot ?: presence.preview.value
        val pending = rememberUpdatedState(frame.releasing)
        val narrating = frame.releasing != null
        val rows = remember(graphics, messages, dots, narrating) { stream(messages, dots, narrating) }
        visit.position(rows, selection.jump, Studio.reduceMotion)
        quoted.listen(rows, state, selection.jump)
        val follow = rememberFollowLatest(state, rows, graphics.cast.player, covered)
        val clock by host.session.storyClock.collectAsStateWithLifecycle(initialValue = host.session.currentClock)
        val day = clock?.date
        val draw: @Composable (Item?) -> Unit =
            remember(this, messages, day, gestures, batch, presence) {
                { item ->
                    if (item == null) {
                        val prefix = pending.value
                        if (prefix == null) typing(presence) else activeNarration(host, prefix)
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
            if (!covered) follow.chip(words, Modifier.align(Alignment.BottomCenter))
            floatingDateChip(state, messages.items::dateFor, Modifier.align(Alignment.TopCenter)) {
                Pill(words.dateLabel(it, day))
            }
        }
    }

    private fun stream(
        messages: RevealedRows,
        dots: Boolean,
        narrating: Boolean,
    ): Timeline<Item?> {
        graphics.warm(messages.items)
        val stream = Stream(messages, dots || narrating, earlier)
        val slot = if (narrating) RELEASING else TYPING
        val type = if (narrating) RowKind.NARRATION else RowKind.TYPING
        return Timeline(stream, { it?.seq?.toLong() ?: slot }, { kind(it, type) })
    }

    @Composable
    private fun standaloneTyping(signal: Typing?): TypingPresence {
        val group = thread.kind == ThreadKind.GROUP
        val enabled = LocalChatSkin.current.typing && (group || thread.kind == ThreadKind.CHAT)
        return remember(this, signal, enabled) {
            TypingPresence(thread.id, group, host.lex).also {
                it.update(signal.takeIf { enabled }, host.title.cast::typingSpeaker)
            }
        }
    }

    @Composable
    private fun typing(presence: TypingPresence) {
        val playback = visit.playback
        val pill = PillStyle(Studio.colors.bubbleIn, Studio.type.label.copy(color = Studio.colors.accent))
        val style = TypingStyle(pill, Studio.colors.accent, words.typing)
        if (playback != null && swap != null) {
            typingSlot(playback, swap, style)
        } else {
            typingRows(presence, style, still = Studio.reduceMotion)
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
        if (item.endsCall(previous, thread.id)) return quoted.submittedRow(item.seq)
        val outgoing = ((item as? Item.Bubble)?.from ?: (item as? Item.Deleted)?.from) == graphics.cast.player
        val from = (item as? Item.Bubble)?.from
        val first = differentSender(from, previous)
        val last = differentSender(from, next)
        val gap = if (last) Studio.dimens.space8 + Studio.dimens.space2 else Studio.dimens.space2
        Column(
            Modifier.fillMaxWidth().padding(bottom = gap),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            graphics.unknownStrip(host, index)
            val date = items.dayBreak(index)
            if (date != null) {
                Pill(
                    words.dateLabel(date, day),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Studio.dimens.space8),
                )
            }
            if (divider != null && item.seq.toLong() == divider.first) {
                unreadDivider(divider, words::divider, Studio.type.label.copy(color = Studio.colors.accent))
            }
            visibleReplacement(item, outgoing) { shown ->
                if (shown is Item.Bubble) {
                    graphics.groupRow(shown, first, last) {
                        gestures.bubble(shown, outgoing) { enter(shown, first, last, batch, previous.typedAt()) }
                    }
                } else {
                    quoted.event(shown, previous, next, events)
                }
            }
            quoted.submittedRow(item.seq)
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
        val message: @Composable () -> Unit = {
            val key = item.seq.toLong()
            val source = layer.evidenceSource(thread.id, item.seq)
            if (item.body is Body.Text) {
                val modifier = source.selectMessage(key, selection.state, menu)
                val input = remember(item, first, typed) { graphics.cast.input(item, first, typed) }
                graphics.drawMessage(item, input, last, modifier, selection)
            } else {
                Box(source) { liveAttachment(host, thread.id, item, width) { selection.state.longPress(key) } }
            }
        }
        if (!item.meta.forwarded) return message()
        Column {
            val label = host.lex.text(LexKeys.CHAT_FORWARDED)
            messageDecoration(label, Studio.type.meta.copy(color = Studio.colors.onSurfaceLow), false)
            message()
        }
    }
}

private fun List<Item>.dateFor(seq: Long): StoryDate? = getOrNull(binarySearchBy(seq) { it.seq.toLong() })?.at?.date

private fun differentSender(
    from: ContactId?,
    neighbour: Item?,
): Boolean = from == null || (neighbour as? Item.Bubble)?.from != from

private fun kind(
    item: Item?,
    slot: RowKind,
): RowKind =
    when (item) {
        null -> slot
        is Item.Bubble -> if (item.body is Body.Text) RowKind.BUBBLE else RowKind.MEDIA
        is Item.Narration -> RowKind.NARRATION
        is Item.PlayerAction -> RowKind.ACTION
        is Item.PinDrop -> RowKind.PIN
        is Item.CardEarned -> RowKind.CARD
        is Item.Deleted -> RowKind.DELETED
        is Item.Pill, is Item.SceneHeader -> RowKind.PILL
    }
