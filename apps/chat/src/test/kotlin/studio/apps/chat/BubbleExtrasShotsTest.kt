package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.senderColor
import studio.apps.chat.timeline.PillRegistry
import studio.apps.chat.timeline.QuotedLine
import studio.apps.chat.timeline.deletionFade
import studio.apps.chat.timeline.eventRow
import studio.apps.chat.timeline.messageDecoration
import studio.apps.chat.timeline.quoteBlock
import studio.apps.chat.timeline.visibleReplacement
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pill
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The accent bar is sampled inside its three-pixel width.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class BubbleExtrasShotsTest {
    @Test
    fun builtInMarksMatchTheReferencesWithoutRepeatingTheLabels() {
        val reference = mutableStateOf(true)
        val labelStyle = TextStyle(color = Color.DarkGray)
        withConversation(content = {
            Column {
                if (reference.value) {
                    messageDecoration("Forwarded", labelStyle, false) { BasicText("→", style = labelStyle) }
                    messageDecoration("Deleted", labelStyle, true) {
                        Icon(Icons.Close, null, Modifier.size(14.dp), labelStyle.color)
                    }
                } else {
                    messageDecoration("Forwarded", labelStyle, false)
                    messageDecoration("Deleted", labelStyle, true)
                }
            }
        }) { view ->
            val expected = view.captureChat()
            reference.value = false
            view.layoutChat()
            val actual = view.captureChat()
            assertTrue(expected.sameAs(actual))
            assertEquals(listOf("Forwarded", "Deleted"), view.chatTexts())
            expected.recycle()
            actual.recycle()
        }
    }

    @Test
    fun aWiderDeletionLabelPaintsInFullWhileTheOldSizeIsHeld() {
        val deleted = mutableStateOf(false)
        var width = 0
        withConversation(content = {
            Box {
                deletionFade(deleted.value, Modifier.onSizeChanged { width = it.width }) { removed ->
                    BasicText(if (removed) "Message deleted" else "A")
                }
            }
        }) { view ->
            val before = width
            deleted.value = true
            view.settleChat(8)
            assertEquals(before, width)
            val frame = view.captureChat()
            assertTrue((0 until 32).any { y -> (before + 20 until 112).any { x -> frame.getPixel(x, y) != 0 } })
            frame.recycle()
            view.settleChat(8)
            assertTrue(width > before)
        }
    }

    @Test
    fun replacementDropsPriorTextAndRestoredDeletionsSkipTheTransition() {
        val peer = ContactId("sender")
        val deleted = Item.Deleted(1, null, peer)
        val row = mutableStateOf<Item>(Item.Bubble(1, null, peer, Body.Text("Earlier")))
        var earlier = 0
        withConversation(content = {
            visibleReplacement(row.value, outgoing = false) { shown ->
                if (shown is Item.Bubble) earlier++
                BasicText(if (shown is Item.Bubble) "Earlier" else "Removed")
            }
        }) { view ->
            val before = earlier
            row.value = deleted
            view.settleChat(4)
            assertTrue(earlier > before)
            view.settleChat(16)
            assertEquals(listOf("Removed"), view.chatTexts())
        }
        withConversation(content = {
            visibleReplacement(deleted, outgoing = true) { shown ->
                assertEquals(deleted, shown)
                BasicText("Removed")
            }
        }) { view -> assertEquals(listOf("Removed"), view.chatTexts()) }
    }

    @Test
    fun aDeletionTakesAwayTheLastWords() {
        val peer = ContactId("sender")
        val row = mutableStateOf<Item>(Item.Bubble(1, null, peer, Body.Text("Earlier")))
        val gone = mutableSetOf<String>()
        withConversation(content = {
            visibleReplacement(row.value, outgoing = false) { shown ->
                if (row.value is Item.Deleted && shown is Item.Bubble) gone += (shown.body as Body.Text).text
            }
        }) { view ->
            row.value = Item.Bubble(1, null, peer, Body.Text("Later"))
            view.settleChat(4)
            row.value = Item.Deleted(1, null, peer)
            view.settleChat(16)
            assertEquals(setOf("Later"), gone)
        }
    }

    @Test
    fun replyHasASenderBarAndDeletionReplacesTheLiveContent() {
        val quote = QuotedLine(23L, "Guest", "A quoted line", Color.Red)
        val deleted = mutableStateOf(false)
        var displayed = false
        withConversation(content = {
            Column {
                quoteBlock(quote, TextStyle.Default, Color.White, {}) { Pill("Delivery docket", Icons.Pin) }
                quoteBlock(quote, TextStyle.Default, Color.White, {})
                messageDecoration("Forwarded", TextStyle.Default, false) { BasicText("→") }
                deletionFade(deleted.value) { removed ->
                    if (removed) {
                        displayed = true
                        messageDecoration("Deleted", TextStyle(color = Color.Black), true)
                    } else {
                        BasicText("Sample")
                    }
                }
            }
        }) { view ->
            assertEquals(Color.Red.toArgb(), view.captureChat().getPixel(1, 5))
            deleted.value = true
            repeat(4) { view.layoutChat() }
            assertTrue(displayed)
        }
    }

    @Test
    fun quotedRepliesShowTheRealChipOnlyInTheAttachedSlot() {
        reference("bubble-extras-quoted", 280, { quoteReplies() }) { view ->
            val labels = view.chatTexts()
            assertEquals(1, labels.count { it == ATTACHED_TITLE })
            assertTrue(ATTACHED_PREVIEW in labels)
            assertTrue(PLAIN_PREVIEW in labels)
        }
    }

    @Test
    fun deletedBubblesUseTheSameDecorationOnBothSides() {
        val fixture = MediaSessionFixture()
        fixture.playing().use { time ->
            fixture.unlock(time)
            InstalledChat(time.director, fixture.title, fixture.pack).host.use { host ->
                val incoming = fixture.cast.contacts.single { it.kind != ContactKind.ME }
                val outgoing = fixture.cast.contacts.single { it.kind == ContactKind.ME }
                val registry = PillRegistry.standard(host.lex)
                val label = host.lex.text(LexKeys.CHAT_DELETED)
                reference("bubble-extras-deleted", 160, {
                    Box(Modifier.align(Alignment.Start)) {
                        eventRow(Item.Deleted(1, null, incoming.id), host, registry, fixture.thread)
                    }
                    Box(Modifier.align(Alignment.End)) {
                        eventRow(Item.Deleted(2, null, outgoing.id), host, registry, fixture.thread)
                    }
                }) { view ->
                    assertEquals(listOf(label, label), view.chatTexts())
                }
            }
        }
    }

    @Test
    fun aStandaloneDeletionDoesNotReplaceTheForwardedMessage() {
        val fixture = MediaSessionFixture()
        val player =
            fixture.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val guest =
            fixture.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val body = "The gallery closes at six."
        val ops =
            listOf(
                Op.Enter(fixture.context),
                Op.Say(guest, Body.Text(body), meta = SayMeta(forwarded = true)),
                Op.Sys(SysEvent("msg.deleted")),
                Op.Say(player, Body.Text("Understood.")),
                Op.Lock("Done", true),
            )
        val pack = EpisodePack(fixture.pack.header, ops).withAssets(false, emptyList()).withHashes()
        fixture.capturePassage(pack, "bubble-extras-forwarded", 1) { view ->
            val labels = view.visibleLabels()
            assertEquals(1, labels.count { it == fixture.words.text(LexKeys.CHAT_DELETED) })
            view.assertVisibleForwardingMark(body, fixture.words.text(LexKeys.CHAT_FORWARDED))
        }
    }

    @Composable
    private fun quoteReplies() {
        val ink = Studio.colors
        val style = Studio.type.bodySmall.copy(color = ink.onSurfaceHigh)
        val accent = ink.senderColor(ContactId("courier"), null)
        val size = Studio.dimens
        val replies =
            listOf(
                QuotedLine(1L, "Nora", ATTACHED_PREVIEW, accent) to ATTACHED_REPLY,
                QuotedLine(2L, "Nora", PLAIN_PREVIEW, accent) to PLAIN_REPLY,
            )
        for ((quote, reply) in replies) {
            Column(
                Modifier.background(ink.bubbleOut, Studio.shapes.card).padding(size.space8),
                verticalArrangement = Arrangement.spacedBy(size.space4),
            ) {
                quoteBlock(quote, style, ink.bubbleIn, {}) {
                    if (quote.key == 1L) Pill(ATTACHED_TITLE, Icons.Pin, Modifier.padding(top = size.space4))
                }
                Text(reply, color = ink.onSurfaceHigh)
            }
        }
    }

    private fun reference(
        name: String,
        height: Int,
        content: @Composable ColumnScope.() -> Unit,
        verify: (ComposeView) -> Unit,
    ) {
        val config = ShotConfig(360, height)
        lateinit var frame: Bitmap
        withConversation(ChatViewport(config.widthDp, config.heightDp), content = {
            StudioTheme(reduceMotion = true) {
                val space = Studio.dimens.space12
                Column(
                    Modifier.fillMaxSize().background(Studio.colors.surface0).padding(space),
                    verticalArrangement = Arrangement.spacedBy(space, Alignment.CenterVertically),
                    content = content,
                )
            }
        }) { view ->
            verify(view)
            frame = view.captureChat()
        }
        frame.captureInstalled(name, config)
    }

    private companion object {
        const val ATTACHED_TITLE = "Delivery docket"
        const val ATTACHED_PREVIEW = "Pick it up at the loading bay."
        const val PLAIN_PREVIEW = "The front desk closes at six."
        const val ATTACHED_REPLY = "I have the docket here."
        const val PLAIN_REPLY = "I’ll arrive before then."
    }
}
