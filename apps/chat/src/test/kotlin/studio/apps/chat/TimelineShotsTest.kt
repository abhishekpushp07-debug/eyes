package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import java.io.File
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Synthetic visual diagnostics only. No title text, no automatic update of golden baselines. */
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
        dark: Boolean,
    ) {
        val backdrop = if (dark) Color(0xFF111D22) else Color(0xFFE5EDE9)
        val panel = if (dark) Color(0xFF23353C) else Color.White
        val outgoing = if (dark) Color(0xFF104A40) else Color(0xFFC8F1D5)
        val body = if (dark) Color(0xFFF6F8FA) else Color(0xFF18282A)
        val accent = if (dark) Color(0xFF61E6C9) else Color(0xFF14685B)
        val label = TextStyle(color = body, fontSize = 13.sp)
        val pill = PillStyle(panel, label)
    }

    private val lines = listOf("Ready?", "Yes, in a moment.", "See you soon.", "Here.", "Thanks.")
    private val active = mutableStateOf(Scene.DIRECT)
    private val output = File("build/reports/chat/timeline")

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

    @Test
    fun renderThirtySyntheticDiagnosticsInTheNativeHost() {
        output.mkdirs()
        val tall = ChatViewport(width = 412, height = 915)
        val small = ChatViewport(scale = 1.3f)
        val files = capture(tall, false) + capture(tall, true) + capture(small, false)
        assertEquals(30, files.distinct().size)
        assertTrue(files.all { it.length() > 0 })
        Logger.getLogger("TimelineImages").info("synthetic_png_bytes=${files.sumOf { it.length() }}")
    }

    private fun capture(
        viewport: ChatViewport,
        dark: Boolean,
    ): List<File> {
        val palette = Palette(dark)
        val scenes = if (viewport.scale > 1f) Scene.entries.take(6) else Scene.entries
        val files = mutableListOf<File>()
        val prefix = "${viewport.width}-${if (dark) "night" else "day"}"
        withConversation(viewport, content = {
            key(active.value) { page(active.value, palette, viewport.width) }
        }) { view ->
            for (scene in scenes) {
                active.value = scene
                view.layoutChat()
                val image = view.captureChat()
                assertEquals(viewport.width, image.width)
                assertEquals(viewport.height, image.height)
                val file = File(output, "$prefix-${scene.name}.png")
                file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                files.add(file)
                image.recycle()
            }
        }
        return files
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
        val text = palette.body.value.toLong()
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
