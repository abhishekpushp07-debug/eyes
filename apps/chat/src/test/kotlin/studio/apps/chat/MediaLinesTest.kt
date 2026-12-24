package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.ThreadRowData
import studio.apps.chat.list.threadRow
import studio.apps.chat.media.MediaLines
import studio.apps.chat.timeline.quoteBlock
import studio.engine.director.RevealedWorld
import studio.engine.vm.Block
import studio.engine.vm.Vm
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Synthetic album, recording duration and reveal boundaries.
class MediaLinesTest {
    private val fixture = ArtworkEpisode()
    private val sender =
        fixture.start.cast.contacts
            .first { it.id != fixture.start.player }
    private val thread = fixture.thread
    private val context = OpContext.InThread(thread)
    private val words = Lexicons.layered(mapOf(LexKeys.MEDIA_PHOTOS to "{count} fotos")).value
    private val row = ThreadRowData(ThreadLabel(thread, ThreadKind.CHAT, "Studio"), "", "12:30", 1)
    private val ops =
        listOf(
            Op.Enter(context),
            Op.Say(sender.id, Body.Media("photo", count = 2, caption = "Blue\nsky")),
            Op.Narrate(listOf("Break")),
            Op.Say(sender.id, Body.Media("voice", seconds = 38, transcript = "Unspoken")),
            Op.Say(sender.id, Body.Text("Later")),
            Op.Lock("End", true),
        )
    private val pack = EpisodePack(fixture.pack.header, ops).withAssets(false, emptyList())
    private val world = runEpisode()
    private val items = world.threads.getValue(thread).items
    private val photo = items.first()

    private fun runEpisode() = Vm.run(pack, fixture.start).also { check(it.block == Block.Ended) }.world

    private fun lines(through: Int) = MediaLines(RevealedWorld(world, through, pack), world.cast, words)

    @Test
    fun quoteAndListUseTheSameTranslatedCaptionAndBothClearOnRewind() {
        val shown = mutableStateOf(lines(photo.seq))
        val typing = mutableStateOf(false)
        val style = sampleStyle()
        val jumps = mutableListOf<Long>()
        val caption = "2 fotos — Blue sky"
        withConversation(content = {
            val model = shown.value
            Column {
                model.row(row)?.let { threadRow(it.model, typing, style, RowActions({})) }
                model.quote(thread, photo, Color.Blue)?.let {
                    quoteBlock(it.model, TextStyle.Default, Color.White, jumps::add)
                }
            }
        }) { view ->
            assertTrue(style.describe(row, caption) in view.mediaLabels(merged = true))
            val jump =
                view.mediaNodes(merged = true).firstNotNullOf { node ->
                    val text =
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            .orEmpty()
                            .map { it.text }
                    node.config
                        .getOrNull(SemanticsActions.OnClick)
                        ?.action
                        ?.takeIf { caption in text }
                }
            assertTrue(jump())
            assertEquals(listOf(photo.seq.toLong()), jumps)
            shown.value = lines(photo.seq.dec())
            view.layoutChat()
            for (merged in listOf(false, true)) {
                assertFalse(view.mediaLabels(merged).any { caption in it })
            }
            assertFalse(jump())
            assertEquals(listOf(photo.seq.toLong()), jumps)
        }
    }

    @Test
    fun laterTextSupersedesMediaButTheQuoteStillTargetsItsOriginalItem() {
        val album = lines(items[1].seq)
        val group = row.copy(label = row.label.copy(kind = ThreadKind.GROUP))
        val decorated = checkNotNull(album.row(group))
        assertEquals("photo", decorated.glyph)
        assertEquals("Artist: 2 fotos — Blue sky", decorated.model.preview)
        assertEquals(row.unread, decorated.model.unread)
        val voice = checkNotNull(lines(items[2].seq).row(row))
        assertEquals("voice", voice.glyph)
        assertEquals("Voice note 0:38", voice.model.preview)
        val complete = lines(world.seq)
        assertNull(complete.row(row))
        val quote = checkNotNull(complete.quote(thread, photo, Color.Blue))
        assertEquals("photo", quote.glyph)
        assertEquals("2 fotos — Blue sky", quote.model.preview)
        val replay = runEpisode()
        val fresh = MediaLines(RevealedWorld(replay, replay.seq, pack), replay.cast, words)
        assertNull(fresh.quote(thread, photo, Color.Blue))
    }
}
