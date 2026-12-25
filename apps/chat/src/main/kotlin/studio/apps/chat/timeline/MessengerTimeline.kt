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
import studio.apps.chat.earlierEvent
import studio.apps.chat.earlierText
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.live.typingSpeaker
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.liveAttachment
import studio.apps.chat.rememberEarlierEpisodes
import studio.apps.chat.thread.unreadDivider
import studio.engine.director.Typing
import studio.engine.world.Item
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
import studio.ui.phone.shell.reportHistory

private const val BOTTOM = 0
private const val HISTORY_WEIGHT = 1f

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
    reportHistory(remember(state) { state::canScrollBackward })
    val playback = host.chatPlayback()
    val earlier = rememberEarlierEpisodes(playback, thread) ?: return
    val swap =
        shared?.let { presence ->
            playback?.let { rememberTypingSwap(it, thread, presence, Studio.reduceMotion) }
        }
    val visit = remember(playback, route, swap, state) { ConversationVisit(route, playback, swap, state) }
    val cues = rememberChatCues(host)
    val selected = remember(cues) { ConversationSelection { cues.request(ChatEvent.SELECT) } }
    conversationViewport { width, content ->
        val painter = rememberMessageGraphics(host, definition, width, player.id, selected)
        val messages = remember(current.timeline.items, earlier) { RevealedRows(current.timeline, earlier) }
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
    private val state = visit.state
    private val unread = divider?.let { NewRows(it.first, it.count) }
    val thread = graphics.cast.thread
    val words = ChatStrings(host.lex)
    val events = PillRegistry.standard(host.lex)
    val menu = host.lex.text(LexKeys.LIVE_MENU_INFO)
    private val dates = InlineDates()
    private val earlier = words.earlier(host.title.seeds, thread.id)

    @Composable
    fun body(
        frame: TimelineSlot,
        messages: RevealedRows,
        gestures: QuoteGestures,
        batch: ArrivalBatch,
        covered: Boolean,
    ) {
        val presence = swap?.presence ?: standaloneTyping(frame.typing)
        val dots = swap?.showsSlot ?: presence.preview.value
        val narrating = frame.releasing != null
        val rows =
            remember(graphics, messages, dots, narrating) {
                graphics.warm(messages)
                messages.stream(dots, narrating, earlier)
            }
        visit.position(rows, selection.jump, Studio.reduceMotion)
        quoted.listen(rows, state, selection.jump)
        val follow = rememberFollowLatest(state, rows, graphics.cast.player, covered, unread)
        val clock by host.session.storyClock.collectAsStateWithLifecycle(initialValue = host.session.currentClock)
        val day = clock?.date
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                val watch = follow.watch()
                val placement = if (visit.route.at == null) watch else with(selection.jump) { watch.listFade() }
                timelineRows(rows, state, placement.weight(HISTORY_WEIGHT), follow.rowAlignment(covered)) { index ->
                    val item = rows[index]
                    if (item == null) {
                        val prefix = frame.releasing
                        observeTimelineRow(rows.key(index)) {
                            if (prefix == null) typing(presence) else activeNarration(host, prefix)
                        }
                    } else {
                        val model = messages.row(rows.size.dec() - index)
                        val arrival = remember(visit, item.seq) { batch }
                        val today = day.takeIf { model.date != null }
                        row(model, rows.key(index), today, gestures, arrival)
                    }
                }
                if (follow.footer(covered)) follow.chip(words, Modifier.align(Alignment.CenterHorizontally))
            }
            if (follow.overlay(covered)) follow.chip(words, Modifier.align(Alignment.BottomCenter))
            floatingDateChip(state, messages::dateFor, Modifier.align(Alignment.TopCenter), dates) {
                Pill(words.dateLabel(it, day))
            }
        }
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
        row: MessageRow,
        key: Long,
        day: StoryDate?,
        gestures: QuoteGestures,
        batch: ArrivalBatch,
    ) {
        val (index, item, previous, next, date) = row
        val archived = key < Int.MIN_VALUE
        val width = Modifier.fillMaxWidth().observedRow(key)
        if (item.endsCall(previous, thread.id)) {
            if (!archived) quoted.submittedRow(item.seq)
            return
        }
        val outgoing = row.outgoing(graphics.cast.player)
        val first = row.first
        val last = row.last
        val gap = if (last) Studio.dimens.space8 + Studio.dimens.space2 else Studio.dimens.space2
        val joined = if (first) null else Studio.dimens.space8
        Column(
            width.growFromDots(swap, key, gap, joined).padding(bottom = gap),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            graphics.unknownStrip(host, index)
            if (date != null) {
                val marker = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Studio.dimens.space8)
                Pill(words.dateLabel(date, day), modifier = marker.then(dates.track(key)))
            }
            if (archived) return@Column earlierRow(row, key)
            if (divider?.first == key) {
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
    private fun earlierRow(
        row: MessageRow,
        key: Long,
    ) {
        val item = row.item
        item.earlierEvent(host.lex)?.let { return Pill(it) }
        if (item !is Item.Bubble) return eventRow(item, host, events, thread.id, row.next)
        val shown = remember(item, host) { item.copy(body = Body.Text(item.body.earlierText(host.lex))) }
        graphics.groupRow(shown, row.first, row.last) {
            val input =
                remember(row, key) { graphics.cast.input(shown, row.first, row.previous.typedAt()).copy(key = key) }
            forwardedPanel(shown, Modifier) { body ->
                graphics.drawMessage(shown, input, row.last, body, selection)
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
        val replacesDots = remember(swap, key) { swap?.replacementFor(key) != null }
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
        forwardedPanel(item, layer.evidenceSource(thread.id, item.seq)) { source ->
            if (item.body is Body.Text) {
                val modifier = source.selectMessage(key, selection.state, menu)
                val input = remember(item, first, typed) { graphics.cast.input(item, first, typed) }
                graphics.drawMessage(item, input, last, modifier, selection)
            } else {
                graphics.attachmentBubble(item, selection.state, menu, source) {
                    liveAttachment(host, thread.id, item, width) { selection.state.longPress(key) }
                }
            }
        }
    }

    @Composable
    private fun forwardedPanel(
        item: Item.Bubble,
        source: Modifier,
        draw: @Composable (Modifier) -> Unit,
    ) {
        if (!item.meta.forwarded) return draw(source)
        val label = host.lex.text(LexKeys.CHAT_FORWARDED)
        forwardedMessage(label, item.from == graphics.cast.player, source) { draw(Modifier) }
    }
}
