package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.thread.HEADER_AVATAR_DP
import studio.apps.chat.thread.HeaderActions
import studio.apps.chat.thread.HeaderState
import studio.apps.chat.thread.UnreadDivider
import studio.apps.chat.thread.threadHeader
import studio.apps.chat.thread.unreadDivider
import studio.apps.chat.timeline.ConversationSelection
import studio.apps.chat.timeline.MessageGraphics
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.conversationViewport
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.messageDecoration
import studio.apps.chat.timeline.newMessagesChip
import studio.apps.chat.timeline.rememberMessageGraphics
import studio.apps.chat.timeline.rememberTimelineState
import studio.apps.chat.timeline.typingRow
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Pill
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/** Production direct and group frames plus isolated mini cases on the same phone palette. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TimelineShotsTest {
    private enum class Scene {
        DIRECT,
        GROUP,
        RUN,
        EVENTS,
        NARRATION,
        DELETED,
        FORWARDED,
        EMOJI,
        TYPING,
        UNREAD,
        NEW_MESSAGES,
        SELECTED,
    }

    private val lines = listOf("Ready?", "Yes, in a moment.", "See you soon.", "Here.", "Thanks.")
    private val episode by lazy { EpisodeShotHost() }
    private val cast by lazy { episode.title.cast }
    private val player by lazy { cast.contacts.single { it.kind == ContactKind.ME }.id }
    private val thread by lazy { cast.threads.first { it.kind == ThreadKind.CHAT } }
    private val sender by lazy { thread.members.first { it != player } }
    private val words by lazy { ChatStrings(episode.lex) }
    private val registry by lazy { PillRegistry.standard(episode.lex) }
    private val stamp = StoryInstant(540L)
    private val narration = listOf("The room grows quiet.")
    private val latest by lazy { "↓ " + words.divider(2) }

    private val configs =
        listOf(
            ShotConfig.PhoneTall,
            ShotConfig.PhoneTall.copy(dark = true),
            ShotConfig.PhoneSmall.copy(fontScale = ShotConfig.LARGE_FONT),
        )

    @Test
    fun verifyMiniConversations() {
        var count = 0
        for (config in configs) {
            val scenes = if (config.fontScale > 1f) Scene.entries.take(6) else Scene.entries
            for (scene in scenes.drop(2)) {
                Shot.capture("timeline-${scene.name.lowercase()}", config) {
                    StudioTheme(dark = config.dark, reduceMotion = true) {
                        page(scene)
                    }
                }
                count++
            }
        }
        assertEquals(24, count)
    }

    @Test
    fun verifyEpisodeConversations() {
        for (config in configs) {
            episode.capture(Scene.DIRECT.name, ThreadKind.CHAT, config)
            episode.capture(Scene.GROUP.name, ThreadKind.GROUP, config)
        }
    }

    @Composable
    private fun page(scene: Scene) {
        val selection =
            remember(scene) {
                ConversationSelection {}.also { if (scene == Scene.SELECTED) it.state.longPress(2L) }
            }
        Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
            heading(scene)
            conversationViewport { width, content ->
                val graphics = rememberMessageGraphics(episode, thread, width, player, selection)
                val size = if (scene == Scene.RUN) 5 else 3
                val rows = Timeline((1..size).toList(), { it.toLong() }, { RowKind.BUBBLE })
                val list = rememberTimelineState(rows, null)
                val margin = if (scene == Scene.NEW_MESSAGES) Studio.dimens.space12 * 4 else Studio.dimens.space2
                Box(content) {
                    conversationTimeline(rows, list, Modifier.padding(bottom = margin)) { index ->
                        row(scene, index, graphics, selection)
                    }
                    if (scene == Scene.NEW_MESSAGES) {
                        val style =
                            PillStyle(Studio.colors.surface3, Studio.type.label.copy(color = Studio.colors.accent))
                        newMessagesChip(latest, style, {}, Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
    }

    @Composable
    private fun heading(scene: Scene) {
        val lex = episode.lex
        val style = rememberChatStyle(cast, lex, HEADER_AVATAR_DP)
        val data =
            remember(scene) {
                val title = ThreadLabel(thread.id, thread.kind, thread.title)
                mutableStateOf(HeaderState(title, typing = scene == Scene.TYPING))
            }
        val actions =
            HeaderActions(
                lex.text(LexKeys.CHAT_BACK),
                {},
                {},
                lex.text(LexKeys.CHAT_CALL_DISABLED),
                lex.text(LexKeys.CHAT_VIDEO_DISABLED),
            )
        threadHeader(data, style.row, words.header, actions)
    }

    @Composable
    private fun row(
        scene: Scene,
        index: Int,
        graphics: MessageGraphics,
        selection: ConversationSelection,
    ) {
        val outgoing = scene.outgoing(index)
        val last = scene.lastInRun(index)
        val gap = if (last) Studio.dimens.space8 + Studio.dimens.space2 else Studio.dimens.space2
        Column(
            Modifier.fillMaxWidth().padding(bottom = gap),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            if (index == 1) {
                val modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = Studio.dimens.space8)
                Pill(words.dateLabel(stamp.date, stamp.date), modifier = modifier)
            }
            if (index == 2) adornment(scene)
            if (index != 2 || scene != Scene.DELETED) {
                val bubble = message(scene, index, outgoing)
                val input = graphics.cast.input(bubble, index == 1 || outgoing)
                graphics.drawMessage(bubble, input, last, Modifier, selection)
            }
            if (scene == Scene.TYPING && outgoing) {
                val pill = PillStyle(Studio.colors.bubbleIn, Studio.type.label.copy(color = Studio.colors.accent))
                typingRow(
                    null,
                    TypingStyle(pill, Studio.colors.accent, words.typing),
                    Modifier.align(Alignment.Start),
                    true,
                )
            }
        }
    }

    private fun Scene.outgoing(index: Int): Boolean = this != Scene.RUN && index == 3

    private fun Scene.lastInRun(index: Int): Boolean = if (this == Scene.RUN) index == 5 else index != 1

    @Composable
    private fun ColumnScope.adornment(scene: Scene) {
        val ink = Studio.colors
        val label = Studio.type.label.copy(color = ink.accent)
        when (scene) {
            Scene.EVENTS -> {
                val reminder = SysEvent("reminder", mapOf("label" to "Break"))
                Column(
                    Modifier.align(Alignment.CenterHorizontally),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    eventRow(Item.Pill(6, stamp, reminder), episode, registry, thread.id)
                    eventRow(Item.Pill(7, stamp, SysEvent("call.missed")), episode, registry, thread.id)
                }
            }

            Scene.NARRATION -> {
                eventRow(Item.Narration(6, stamp, narration), episode, registry, thread.id)
            }

            Scene.DELETED -> {
                eventRow(Item.Deleted(2, stamp, sender), episode, registry, thread.id)
            }

            Scene.FORWARDED -> {
                val meta = Studio.type.meta.copy(color = ink.onSurfaceLow)
                messageDecoration(episode.lex.text(LexKeys.CHAT_FORWARDED), meta, false)
            }

            Scene.UNREAD -> {
                unreadDivider(UnreadDivider(2L, 2), words::divider, label)
            }

            else -> {
                return
            }
        }
    }

    private fun message(
        scene: Scene,
        index: Int,
        outgoing: Boolean,
    ): Item.Bubble {
        val text = if (scene == Scene.EMOJI && index == 2) "🙂🙂" else lines[index - 1]
        val meta = SayMeta(forwarded = scene == Scene.FORWARDED && index == 2)
        return Item.Bubble(index, stamp + index.toLong(), if (outgoing) player else sender, Body.Text(text), meta)
    }
}
