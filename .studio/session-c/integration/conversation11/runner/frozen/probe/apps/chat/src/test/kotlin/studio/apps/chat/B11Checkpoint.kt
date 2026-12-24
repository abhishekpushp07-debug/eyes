package studio.apps.chat.composer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import android.os.SystemClock
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import studio.apps.chat.UiCheckpoint
import studio.apps.chat.VisibleMessage
import studio.apps.chat.chatNodes
import studio.apps.chat.chatLabel
import studio.apps.chat.chatTexts
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.timeline.*
import studio.engine.director.DirectorMode
import studio.engine.director.RevealedWorld
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.ui.phone.OpeningNotices
import studio.ui.phone.StatusHarness

/** A real three-row window on a public reveal; the second VM is used only for the assertions. */
internal class B11Checkpoint(
    private val observed: SessionState,
    private val focus: OpContext.InThread,
    private val shadow: World,
    private val pack: EpisodePack,
    private val notices: OpeningNotices,
    cast: Cast,
) {
    private val expected = RevealedWorld(shadow, observed.director.revealed, pack)
    private val thread = cast.threads.single { it.id == focus.id }
    private val people = cast.contacts.associateBy { it.id }
    private val player = cast.contacts.single { it.kind == ContactKind.ME }.id
    private val messages = observed.view.items(focus).takeLast(3)
    private var actualBottom: BottomKind? = null
    private var list: LazyListState? = null
    private val black = Color.Black.value.toLong()
    private val ink = BubbleInk(Color.White.value.toLong(), black, black, black, 0)
    private val style = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "")
    private var control: String? = null
    private lateinit var dots: TypingPresence
    var projectedTurn: ProjectedBottom? = null
        private set
    fun shows(frame: SessionState): Boolean =
        frame.view === observed.view && frame.director.focus == focus && frame.interaction == observed.interaction

    @Composable
    fun render(controls: SessionControls, palette: ComposerStyle, words: Lexicon, guard: InputGuard) {
        key(observed) {
            val time = checkNotNull(observed.storyClock)
            val request = BottomRequest(focus.id)
            val projected = remember(controls, observed) { controls.project(observed, request, focus.id) }
            SideEffect { projectedTurn = projected }
            val dispatch = remember(projected) { GuardedControls(guard, guard.drawn()) }
            Column {
                StatusHarness.render(time, time)
                bottomArea(projected.request, true, timeline = { tail(words) }) { kind ->
                    SideEffect { actualBottom = kind }
                    when (kind) {
                        BottomKind.COMPOSER -> {
                            val selector = DirectorComposer(focus.id, words)
                            selector.update(observed.director)
                            control = words.text(LexKeys.LIVE_SEND)
                            val state = projected.tray?.chosen?.ready ?: selector.field.value
                            composer(rememberUpdatedState(state), words, palette, ComposerActions({ error("Non-interactive checkpoint") }, true))
                        }
                        BottomKind.OPTIONS -> {
                            val tray = checkNotNull(projected.tray)
                            val count = tray.options.size
                            control = if (count == 1) words.text(LexKeys.LIVE_TRAY_ONE)
                                else words.text(LexKeys.LIVE_TRAY_COUNT, "count" to count.toString())
                            replyChips(tray.options, palette, words) {
                                check(dispatch.option(tray, it, SystemClock.uptimeMillis()))
                            }
                        }
                        BottomKind.PROOF -> {
                            control = checkNotNull(observed.interaction).prompt
                            storyStrip(checkNotNull(control), palette.text)
                        }
                        else -> error("Unexpected checkpoint component")
                    }
                }
            }
        }
    }

    @Composable
    private fun tail(words: Lexicon) {
        dots = remember(observed, words) {
            val presence = TypingPresence(focus.id, thread.kind == ThreadKind.GROUP, words)
            presence.update(observed.director, true) { id ->
                people[id]?.let { TypingSpeaker(id, it.name, it.typing) }
            }
            presence
        }
        val tail = (messages + if (dots.preview.value) listOf(null) else emptyList()).takeLast(3)
        val rows = Timeline(tail, { it?.seq?.toLong() ?: -1L }, { if (it == null) RowKind.TYPING else RowKind.BUBBLE })
        val state = rememberTimelineState(rows, null)
        SideEffect { list = state }
        val paths = rememberBubblePaths()
        val cache = rememberRowLayouts(360, 0, RowCacheBudget(4, 12), style = { TextStyle(fontSize = 16.sp) })
        conversationTimeline(rows, state) { item ->
            if (item == null) typingRows(dots, style)
            else {
                val row = item as Item.Bubble
                val sender = people.getValue(row.from).name
                val text = (row.body as Body.Text).text
                val time = row.at?.clock?.format().orEmpty()
                val input = BubbleInput(row.seq.toLong(), text, sender.takeIf { thread.kind == ThreadKind.GROUP }, time)
                val shape = BubbleSpec.corners(row.from == player, true, 1f)
                val bubble = BubbleStyle(shape, ink, "$sender, $text")
                conversationBubble(cache.prepare(input), bubble, paths)
            }
        }
    }

    fun bottom() = actualBottom

    fun verify(view: ComposeView): Pair<UiCheckpoint, UiCheckpoint> {
        val expectedRows = expected.items(focus).takeLast(3).map { it as Item.Bubble }
        val typing = observed.director.typing[focus]?.contact?.takeIf { people.getValue(it).typing.indicator }
        val visible = checkNotNull(list).layoutInfo.visibleItemsInfo.sortedByDescending { it.index }
        check(visible.size == 3)
        val labels = view.chatNodes().mapNotNull { node ->
            node.chatLabel()?.takeIf { node.boundsInRoot.width > 0 && node.boundsInRoot.height > 0 }
        }
        val messages = expectedRows.takeLast(if (typing == null) 3 else 2)
        for ((index, row) in messages.withIndex()) {
            val shown = visible[index]
            check(shown.contentType == RowKind.BUBBLE && shown.key == row.seq.toLong())
            val name = people.getValue(row.from).name
            check("$name, " + (row.body as Body.Text).text in labels)
        }
        if (typing != null) {
            check(visible.last().contentType == RowKind.TYPING)
            check(dots.frame.value.speakers.single().id == typing && dots.frame.value.subtitle in labels)
        }
        check(checkNotNull(expected.storyClock).clock.format() in view.chatTexts())
        val presentation = expected.interaction?.present.takeIf { observed.director.mode == DirectorMode.IDLE }
        val anchor = expected.interaction?.anchor
        val bottom = when (presentation) {
            Presentation.PROOF -> if (anchor?.thread == focus.id) BottomKind.PROOF else BottomKind.COMPOSER
            Presentation.REPLY -> BottomKind.OPTIONS
            else -> BottomKind.COMPOSER
        }
        // The next proof belongs to another conversation. It must not displace this caller's composer.
        if (observed.view.revealed == 62) {
            check(presentation == Presentation.PROOF && anchor != null && anchor.thread != focus.id)
            check(focus != shadow.context && actualBottom == BottomKind.COMPOSER)
        }
        check(actualBottom == bottom) {
            "seq=${observed.view.revealed} actual=$actualBottom expected=$bottom anchor=${anchor != null} same=${anchor?.thread == focus.id} routed=${focus == shadow.context}"
        }
        check(checkNotNull(control) in labels + view.chatTexts())
        val expectedRowsSnapshot = messages.map { VisibleMessage(RowKind.BUBBLE, it.from) }.toMutableList()
        if (typing != null) expectedRowsSnapshot.add(VisibleMessage(RowKind.TYPING, typing))
        val rows = visible.map { shown ->
            val kind = shown.contentType as RowKind
            val speaker = if (kind == RowKind.TYPING) dots.frame.value.speakers.single().id
                else (this.messages.single { it.seq.toLong() == shown.key } as Item.Bubble).from
            VisibleMessage(kind, speaker)
        }
        val goal = UiCheckpoint(focus.id, expectedRowsSnapshot, bottom, checkNotNull(expected.storyClock).clock, verifyBadges())
        val actual = UiCheckpoint(thread.id, rows, checkNotNull(actualBottom), checkNotNull(observed.storyClock).clock, notices.appBadges().toMap())
        return goal to actual
    }

    private fun verifyBadges(): Map<AppId, Int> {
        val totals = mutableMapOf<AppId, Int>()
        for (definition in shadow.cast.threads) {
            val prefix = expected.items(OpContext.InThread(definition.id))
            if (prefix.isEmpty() && !definition.preexisting) continue
            val read = observed.readThrough[definition.id] ?: Int.MIN_VALUE
            val count = if (definition.kind == ThreadKind.ARCHIVE) 0 else prefix.count { row ->
                row.seq >= 0 && row.seq > read && when (row) {
                    is Item.Bubble -> row.from != shadow.player
                    is Item.Deleted -> row.from != shadow.player
                    else -> false
                }
            }
            totals[definition.host] = totals.getOrDefault(definition.host, 0) + count
            check(notices.badges()[definition.id] == count)
        }
        check(totals == notices.appBadges())
        return totals
    }
}
