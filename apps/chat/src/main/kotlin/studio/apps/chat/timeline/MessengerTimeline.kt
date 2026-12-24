package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.apps.chat.ChatRoute
import studio.apps.chat.ChatStrings
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.chatPlayback
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.media.liveAttachment
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.thread.unreadDivider
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.phone.plugin.AppPluginHost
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
    val definition =
        host.title.cast.threads
            .firstOrNull { it.id == thread } ?: return
    val player =
        host.title.cast.contacts
            .singleOrNull { it.kind == ContactKind.ME } ?: return
    val state = rememberLazyListState()
    val playback = host.chatPlayback()
    val swap =
        if (shared != null && playback != null) {
            rememberTypingSwap(playback, thread, shared, Studio.reduceMotion)
        } else {
            null
        }
    val divider = remember(playback, thread) { playback?.divider(thread) }
    val cues = rememberChatCues(host)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val arrivals = remember(host, playback, thread) { ArrivalWindow() }
    val selection = remember(cues) { ConversationSelection { cues.request(ChatEvent.SELECT) } }
    liveConversation(host, thread, scrollToBottom = { state.requestScrollToItem(BOTTOM) }) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Studio.dimens.space12)) {
            val width = constraints.maxWidth
            val graphics = rememberMessageGraphics(host, definition, width, player.id, selection)
            val gestures = rememberQuoteGestures(cues)
            val display =
                remember(
                    host,
                    graphics,
                    selection,
                    width,
                    divider,
                    swap,
                ) { Display(host, graphics, width, selection, divider, swap) }
            val messages = remember(current.items) { RevealedRows(current) }
            messageActions(host, selection, graphics, messages) { modal ->
                if (playback != null && !covered && !modal) observeViewport(playback, state, thread)
                val reduced = Studio.reduceMotion
                val batch =
                    remember(arrivals, messages) {
                        val visible = !covered && !modal && !reduced && playback?.visibleHere(thread) == true &&
                            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                        arrivals.prepare(messages.items, player.id, visible, DisplayClock.monotonicMs())
                    }
                SideEffect(batch.commit)
                display.body(current, messages, state, gestures, route.at, batch)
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
    val divider: UnreadDivider?,
    val swap: TypingSwap?,
) {
    val thread = graphics.cast.thread
    val words = ChatStrings(host.lex)
    val events = PillRegistry.standard(host.lex)
    val menu = host.lex.text(LexKeys.LIVE_MENU_INFO)

    @Composable
    fun body(
        frame: Frame,
        messages: RevealedRows,
        state: LazyListState,
        gestures: QuoteGestures,
        at: Long?,
        batch: ArrivalBatch,
    ) {
        val speaker =
            frame.typing?.contact?.let { id ->
                host.title.cast.contacts
                    .singleOrNull { it.id == id }
            }
        val dots =
            if (swap == null) {
                LocalChatSkin.current.typing && speaker?.kind == ContactKind.PERSON &&
                    speaker.typing.indicator && thread.kind in listOf(ThreadKind.CHAT, ThreadKind.GROUP)
            } else {
                swap.showsSlot
            }
        val rows =
            remember(graphics, messages, dots) {
                graphics.warm(frame.items)
                Timeline(Stream(messages, dots), { it?.seq?.toLong() ?: TYPING }, ::kind)
            }
        jumpTarget(at, rows, state, selection.jump, Studio.reduceMotion)
        val follow = rememberFollowLatest(state, rows, graphics.cast.player)
        val clock by host.session.storyClock.collectAsStateWithLifecycle(initialValue = null)
        val day = clock?.date
        Box(Modifier.fillMaxSize()) {
            val placement = with(selection.jump) { follow.watch().listFade() }
            conversationTimeline(rows, state, placement, follow.followBottom) { item ->
                if (item == null) {
                    val playback = host.chatPlayback()
                    val label = speaker?.name?.takeIf { thread.kind == ThreadKind.GROUP }
                    val pill = PillStyle(Studio.colors.bubbleIn, Studio.type.label.copy(color = Studio.colors.accent))
                    val style = TypingStyle(pill, Studio.colors.accent, words.typing)
                    if (playback != null && swap != null) {
                        typingSlot(playback, swap, style)
                    } else {
                        typingRow(label, style, still = Studio.reduceMotion)
                    }
                } else {
                    val index = frame.items.binarySearchBy(item.seq) { it.seq }
                    if (index >= BOTTOM) row(messages, index, day, gestures, batch)
                }
            }
            follow.chip(words, Modifier.align(Alignment.BottomCenter))
            floatingDateChip(state, { seq ->
                frame.items
                    .forSeq(seq)
                    ?.at
                    ?.date
            }, Modifier.align(Alignment.TopCenter)) {
                Pill(dateLabel(it, day))
            }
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
        val outgoing = ((item as? Item.Bubble)?.from ?: (item as? Item.Deleted)?.from) == graphics.cast.player
        val from = (item as? Item.Bubble)?.from
        val first = from == null || (previous as? Item.Bubble)?.from != from
        val last = from == null || (next as? Item.Bubble)?.from != from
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
            if (item is Item.Bubble) {
                gestures.bubble(item, outgoing) {
                    val key = item.seq.toLong()
                    val replacesDots = remember(swap, key) { swap?.exit?.row == key }
                    if (swap != null && replacesDots) {
                        val label = Studio.type.label.copy(color = Studio.colors.accent)
                        val pill = PillStyle(Studio.colors.bubbleIn, label)
                        val style = TypingStyle(pill, Studio.colors.accent, words.typing)
                        typingArrival(swap, key, style) { bubble(item, first, last, it) }
                    } else {
                        arrivalLayer(batch, key, DisplayClock::monotonicMs) { bubble(item, first, last, it) }
                    }
                }
            } else {
                eventRow(item, host, events, thread.id)
            }
        }
    }

    @Composable
    private fun bubble(
        item: Item.Bubble,
        first: Boolean,
        last: Boolean,
        layer: Modifier,
    ) {
        val key = item.seq.toLong()
        if (item.meta.forwarded) {
            messageDecoration(
                host.lex.text(LexKeys.CHAT_FORWARDED),
                Studio.type.meta.copy(color = Studio.colors.onSurfaceLow),
                false,
            )
        }
        if (item.body is Body.Text) {
            val modifier = layer.selectMessage(key, selection.state, menu)
            graphics.drawMessage(item, first, last, modifier, selection)
        } else {
            Box(layer) { liveAttachment(host, thread.id, item, width) { selection.state.longPress(key) } }
        }
    }
}

private fun List<Item>.forSeq(seq: Long): Item? = getOrNull(binarySearchBy(seq) { it.seq.toLong() })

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
