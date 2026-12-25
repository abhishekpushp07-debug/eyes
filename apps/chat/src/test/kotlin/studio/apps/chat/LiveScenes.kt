package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.apps.chat.composer.BottomKind
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ComposerActions
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.DraftGhost
import studio.apps.chat.composer.PendingArea
import studio.apps.chat.composer.PendingKind
import studio.apps.chat.composer.ReplyOption
import studio.apps.chat.composer.bottomArea
import studio.apps.chat.composer.composer
import studio.apps.chat.composer.draftKeyboard
import studio.apps.chat.composer.replyChips
import studio.apps.chat.composer.storyStrip
import studio.apps.chat.live.UnknownLabels
import studio.apps.chat.live.unknownHeader
import studio.apps.chat.live.unknownStrip
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.HeaderWords
import studio.apps.chat.thread.threadHeader
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.ConversationSelection
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.TextRole
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.dateChip
import studio.apps.chat.timeline.newMessagesChip
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.rememberTimelineState
import studio.apps.chat.timeline.selectionActions
import studio.apps.chat.timeline.typingRow
import studio.ui.kit.tokens.ColorTokens
import studio.ui.phone.shell.GhostKeys

internal enum class LiveScene {
    COMPOSING,
    READY,
    OPTIONS,
    RETRY,
    GHOST,
    TYPING,
    NEW_MESSAGES,
    SELECTED,
    READ_ONLY,
    UNKNOWN,
}

// Synthetic visible screen fixtures for the native host.
@Suppress("MagicNumber")
internal class LiveScenes(
    private val dark: Boolean,
    private val width: Int,
) {
    private val row = sampleRow(1)
    private val id = row.label.id
    private val list = sampleStyle(dark)
    private val bar = sampleComposer(dark)
    private val pill = PillStyle(bar.input, list.palette.detail)
    private val colors = if (dark) ColorTokens.Dark else ColorTokens.Light
    private val background = colors.surface0
    private val outgoing = colors.bubbleOut
    private val words =
        HeaderWords("online", { it }, { it.joinToString() }, { title, status -> listOf(title, status).joinToString() })
    private val navigation = HeaderActions("Back", {}, {}, "Call unavailable", "Video unavailable")
    private val actions = ComposerActions({}, true)
    private val draft = DraftGhost("Checking the board", 100, 300) { it }.sample(900)
    private val keyboard =
        GhostKeys("Space", bar.input, GhostKeys.Highlight(bar.accent, bar.onAccent), bar.text.color, false)
    private val unknown = UnknownLabels("Not in your contacts", "Block", "Add")
    private val choices = listOf("Yes, that works.", "Could we try a little later?", "Let me check.")
    private val replies = listOf("Can we meet tomorrow?", "Yes, I have time.", "How about ten in the morning?")
    private val ready = "I can be there by ten."
    private val labels = listOf("Save", "Use as answer", "Info")
    private val readOnly = "You can’t reply to this conversation"
    private val mask = "••• 0123"
    private val newMessages = "↓ 2 new messages"
    private val choose = "Choose a reply, 3 options"
    private val said = "Already said"

    private fun request(scene: LiveScene): BottomRequest {
        val reply =
            if (scene == LiveScene.OPTIONS ||
                scene == LiveScene.RETRY
            ) {
                PendingArea(id, PendingKind.REPLY, true)
            } else {
                null
            }
        return BottomRequest(id, scene == LiveScene.SELECTED, reply, readOnly = scene == LiveScene.READ_ONLY)
    }

    private fun selector(scene: LiveScene): ComposerState =
        when (scene) {
            LiveScene.COMPOSING -> ComposerState.Composing(ready, 12)
            LiveScene.READY -> ComposerState.Ready(ready)
            LiveScene.GHOST -> draft.composer
            else -> ComposerState.Idle
        }

    @Composable
    fun show(
        scene: LiveScene,
        control: (@Composable () -> Unit)? = null,
        passage: (@Composable () -> Unit)? = null,
    ) {
        val header =
            if (scene == LiveScene.UNKNOWN) {
                unknownHeader(id, mask)
            } else {
                HeaderState(row.label, typing = scene == LiveScene.TYPING)
            }
        Column(Modifier.fillMaxSize().background(bar.surface)) {
            threadHeader(remember { mutableStateOf(header) }, list, words, navigation)
            bottomArea(request(scene), reduceMotion = true, timeline = {
                if (passage ==
                    null
                ) {
                    history(scene)
                } else {
                    passage()
                }
            }) { kind ->
                if (control == null) controls(kind, scene) else control()
            }
        }
    }

    @Composable
    private fun controls(
        kind: BottomKind,
        scene: LiveScene,
    ) {
        when (kind) {
            BottomKind.ACTIONS -> {
                val selection = remember { ConversationSelection {}.apply { state.longPress(1) } }
                selectionActions(selection, true, list.palette.title, { labels[it.ordinal] }) { _, _ -> }
            }

            BottomKind.READ_ONLY -> {
                storyStrip(readOnly, list.palette.detail)
            }

            BottomKind.OPTIONS -> {
                val options =
                    choices.mapIndexed { index, value ->
                        ReplyOption(
                            value,
                            value,
                            scene != LiveScene.RETRY || index != 0,
                        )
                    }
                replyChips(options.toPersistentList(), bar, choose, said) {}
            }

            BottomKind.COMPOSER -> {
                Column {
                    composer(remember { mutableStateOf(selector(scene)) }, sampleWords, bar, actions)
                    if (scene == LiveScene.GHOST) draftKeyboard(keyboard, remember { mutableStateOf(draft) })
                }
            }

            BottomKind.PROOF, BottomKind.TOOL -> {
                error("fixture")
            }
        }
    }

    @Composable
    internal fun history(
        scene: LiveScene,
        arriving: Dp = 0.dp,
    ) {
        val rows = Timeline(replies.indices.toList(), { it.toLong() }, { RowKind.BUBBLE })
        val state = rememberTimelineState(rows, null)
        val reserve = if (scene == LiveScene.NEW_MESSAGES) 48.dp else arriving
        Box(Modifier.fillMaxSize().background(background).padding(12.dp)) {
            conversationTimeline(rows, state, Modifier.padding(bottom = reserve)) { index ->
                Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    if (index == 0) {
                        if (scene == LiveScene.UNKNOWN) unknownStrip(unknown, list.palette.detail)
                        dateChip("Today", pill, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
                    }
                    val side = if (index == 1) Alignment.End else Alignment.Start
                    Box(Modifier.align(side)) { line(index, scene == LiveScene.SELECTED && index == 1) }
                    if (index == replies.lastIndex && scene == LiveScene.TYPING) {
                        // Capture the first frame so the static screenshot can reach an idle main looper.
                        typingRow(
                            null,
                            TypingStyle(pill, bar.accent, list.typing),
                            Modifier.padding(top = 10.dp),
                            still = true,
                        )
                    }
                }
            }
            if (scene == LiveScene.NEW_MESSAGES) {
                newMessagesChip(newMessages, pill, {}, Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    @Composable
    private fun line(
        index: Int,
        selected: Boolean,
    ) {
        val text = replies[index]
        val input = BubbleInput(index.toLong(), text, null, "09:0$index")
        val own = index == 1
        val color = if (own) outgoing else colors.bubbleIn
        val ink =
            bar.text.color.value
                .toLong()
        val paint =
            BubbleInk(
                color.value.toLong(),
                ink,
                ink,
                list.palette.meta.color.value
                    .toLong(),
                bar.accent.value.toLong(),
            )
        val style = BubbleStyle(BubbleSpec.corners(own, true, 1f), paint, text)
        val cache =
            rememberRowLayouts(width - 24, 0, RowCacheBudget(2, 4), style = {
                if (it.role == TextRole.BODY) bar.text else list.palette.meta
            })
        conversationBubble(cache.prepare(input), style, rememberBubblePaths(), tint = { if (selected) 0.32f else 0f })
    }
}
