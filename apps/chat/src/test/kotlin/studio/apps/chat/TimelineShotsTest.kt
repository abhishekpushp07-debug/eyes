package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.NarrationInk
import studio.apps.chat.timeline.NarrationProgress
import studio.apps.chat.timeline.PillContent
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.TextRole
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.dateChip
import studio.apps.chat.timeline.messageDecoration
import studio.apps.chat.timeline.newMessagesChip
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.rememberTimelineState
import studio.apps.chat.timeline.storyNarration
import studio.apps.chat.timeline.systemPill
import studio.apps.chat.timeline.typingRow
import studio.kernel.Lexicon
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.ColorTokens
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

    private class Palette(
        ink: ColorTokens,
    ) {
        val backdrop = ink.surface0
        val panel = ink.bubbleIn
        val outgoing = ink.bubbleOut
        val body = ink.onBubbleIn
        val sent = ink.onBubbleOut
        val accent = ink.accent
        val label = TextStyle(color = body, fontSize = 13.sp)
        val pill = PillStyle(panel, label)
    }

    private val lines = listOf("Ready?", "Yes, in a moment.", "See you soon.", "Here.", "Thanks.")
    private val episode by lazy { EpisodeShotHost() }

    private val labels =
        Lexicon(
            mapOf(
                "new" to "↓ 2 new messages",
                "joined" to "Member joined",
                "call" to "Missed call",
                "narration" to "The room grows quiet.",
                "deleted" to "Message deleted",
                "removedGlyph" to "× ",
                "unread" to "Unread messages",
                "guest" to "Guest {index}",
            ),
        )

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
                        page(scene, Palette(Studio.colors), config.widthDp)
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
    private fun page(
        scene: Scene,
        palette: Palette,
        width: Int,
    ) {
        val size = if (scene == Scene.RUN) 5 else 3
        val rows = Timeline((1..size).toList(), { it.toLong() }, { RowKind.BUBBLE })
        val state = rememberTimelineState(rows, null)
        Box(Modifier.fillMaxSize().background(palette.backdrop).padding(12.dp)) {
            val space = if (scene == Scene.NEW_MESSAGES) 48.dp else 0.dp
            conversationTimeline(rows, state, Modifier.padding(bottom = space)) { index ->
                row(index, scene, palette, index == size, width - 24)
            }
            if (scene == Scene.NEW_MESSAGES) {
                newMessagesChip(labels.text("new"), palette.pill, {}, Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    @Composable
    private fun row(
        index: Int,
        scene: Scene,
        palette: Palette,
        last: Boolean,
        width: Int,
    ) {
        val outgoing = last && scene != Scene.RUN
        val alignment = if (outgoing) Alignment.End else Alignment.Start
        val gap = if (scene == Scene.RUN) 1.dp else 5.dp
        Column(Modifier.fillMaxWidth().padding(vertical = gap), horizontalAlignment = alignment) {
            if (index ==
                1
            ) {
                dateChip("Today", palette.pill, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp))
            }
            if (index == 2) Box(Modifier.align(Alignment.CenterHorizontally)) { adornment(scene, palette) }
            if (scene != Scene.DELETED || index != 2) message(index, scene, palette, outgoing, width)
            if (last && scene == Scene.TYPING) {
                typingRow(
                    null,
                    TypingStyle(palette.pill, palette.accent, "Typing"),
                    Modifier.align(Alignment.Start).padding(top = 10.dp),
                )
            }
        }
    }

    @Composable
    private fun adornment(
        scene: Scene,
        palette: Palette,
    ) {
        when (scene) {
            Scene.EVENTS -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    systemPill(PillContent(labels.text("joined")), palette.pill)
                    systemPill(PillContent(labels.text("call")), palette.pill, Modifier.padding(vertical = 6.dp))
                }
            }

            Scene.NARRATION -> {
                val ink = NarrationInk(palette.label, palette.label, palette.panel, palette.accent)
                storyNarration(NarrationProgress(listOf(labels.text("narration")), true, false), ink, "Continue") {}
            }

            Scene.DELETED -> {
                Box(Modifier.background(palette.panel, RoundedCornerShape(18.dp)).padding(10.dp)) {
                    messageDecoration(labels.text("deleted"), palette.label, true) {
                        BasicText(labels.text("removedGlyph"), style = palette.label)
                    }
                }
            }

            Scene.FORWARDED -> {
                messageDecoration("Forwarded", palette.label, false) { BasicText("→", style = palette.label) }
            }

            Scene.UNREAD -> {
                systemPill(PillContent(labels.text("unread")), palette.pill)
            }

            else -> {
                return
            }
        }
    }

    @Composable
    private fun message(
        index: Int,
        scene: Scene,
        palette: Palette,
        outgoing: Boolean,
        width: Int,
    ) {
        val emoji = scene == Scene.EMOJI && index == 2
        val selected = scene == Scene.SELECTED && index == 2
        val name = if (scene == Scene.GROUP && !outgoing) labels.text("guest", "index" to index.toString()) else null
        val body = if (emoji) "🙂🙂" else lines[index - 1]
        val input = BubbleInput(index.toLong(), body, name, "09:0$index")
        val cache =
            rememberRowLayouts(width, 0L, RowCacheBudget(2, 6), style = { key ->
                style(key.role, palette, emoji)
            })
        val color = if (outgoing) palette.outgoing else palette.panel
        val accent = palette.accent.value.toLong()
        val text = (if (outgoing) palette.sent else palette.body).value.toLong()
        val ink =
            BubbleInk(
                color.value.toLong(),
                accent,
                text,
                palette.body
                    .copy(alpha = 0.72f)
                    .value
                    .toLong(),
                accent,
            )
        val tail = scene != Scene.RUN || index == 5
        val style = BubbleStyle(BubbleSpec.corners(outgoing, tail, 1f), ink, body, background = !emoji)
        conversationBubble(cache.prepare(input), style, rememberBubblePaths(), tint = { if (selected) 0.27f else 0f })
    }

    private fun style(
        role: TextRole,
        palette: Palette,
        emoji: Boolean,
    ): TextStyle =
        when (role) {
            TextRole.NAME -> palette.label.copy(fontWeight = FontWeight.Bold)
            TextRole.META -> palette.label
            TextRole.BODY -> TextStyle(fontSize = if (emoji) 34.sp else 16.sp)
        }
}
