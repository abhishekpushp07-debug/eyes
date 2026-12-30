package studio.engine

import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.notice
import studio.engine.query.mediaPreview
import studio.engine.query.mediaThreadRows
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@Suppress("MagicNumber") // Synthetic durations, album size and exact reveal positions in the VM run.
internal class MediaPreviewQueryTest {
    private val sample = sample()
    private val title = sample.first.copy(lexicon = mapOf(LexKeys.NOTICE_PHOTO to "Image"))
    private val words = Lexicons.layered(mapOf(LexKeys.MEDIA_PHOTOS to "{count} fotos")).value
    private val start = World.start(title, sample.second)
    private val sender =
        start.cast.contacts
            .first { it.id != start.player }
            .id
    private val thread =
        start.cast.threads
            .first { sender in it.members }
            .id
    private val context = OpContext.InThread(thread)
    private val ops =
        listOf(
            Op.Enter(context),
            Op.Say(sender, Body.Media("photo", count = 2, caption = "Blue\r\nsky")),
            Op.Say(sender, Body.Media("voice", seconds = 38, transcript = "Private")),
            Op.Sys(SysEvent("ride.update", mapOf("status" to "Waiting"))),
            Op.Say(sender, Body.Media("future", caption = "Unsupported")),
            Op.Say(sender, Body.Text("Plain")),
            Op.Lock("End", true),
        )
    private val pack = EpisodePack(sample.second.header, ops)
    private val world = deliver()
    private val items =
        world.threads
            .getValue(thread)
            .items
            .filter { it.seq > 0 }

    private fun deliver() = CheckedVm.run(pack, World.start(title, pack)).world

    @Test
    fun visibleQuotesAndProjectedListRowsShareTheGlyphAndLocalizedSingleLine() {
        val expected =
            listOf(
                "photo" to "2 fotos — Blue sky",
                "voice" to "Voice note 0:38",
                "ride" to "Ride · Waiting",
                "attachment" to "Attachment",
            )
        for ((index, value) in expected.withIndex()) {
            val item = items[index]
            val state = DirectorState(revealed = item.seq)
            val view = RevealedWorld(world, state.revealed, pack)
            val preview = checkNotNull(view.mediaPreview(thread, item, words))
            val row = view.mediaThreadRows(title, state, emptyMap(), words).single { it.id == thread }
            assertEquals(value, preview.glyph to preview.text)
            assertEquals(preview.text, row.activity.preview?.text)
            assertEquals(preview.glyph, row.activity.preview?.glyph)
            assertFalse(preview.toString().contains(preview.text))
        }
        assertEquals("Image", title.notice(context, items.first()).preview)
        val last = RevealedWorld(world, world.seq, pack)
        assertNull(last.mediaPreview(thread, items.last(), words))
        val state = DirectorState(revealed = world.seq)
        val text = last.mediaThreadRows(title, state, emptyMap(), words).single { it.id == thread }
        assertEquals("Plain", text.activity.preview?.text)
    }

    /** The banner and the shade show the notice, which comes before its row and never tells a caption. */
    @Test
    fun aFilmHasItsNameAndLengthInTheListTheNoticeTheShadeAndAQuote() {
        val films = listOf(Body.Media("video", seconds = 10), Body.Media("video", seconds = 84, caption = "The gate"))
        val said = listOf(Op.Enter(context)) + films.map { Op.Say(sender, it) } + Op.Lock("End", true)
        val pack = EpisodePack(sample.second.header, said)
        val world = CheckedVm.run(pack, World.start(title, pack)).world
        val sent =
            world.threads
                .getValue(thread)
                .items
                .filter { it.seq > 0 }
        for ((item, text) in sent.zip(listOf("Video 0:10", "Video 1:24 — The gate"))) {
            val state = DirectorState(revealed = item.seq)
            val view = RevealedWorld(world, item.seq, pack)
            val quote = checkNotNull(view.mediaPreview(thread, item, words))
            val row = view.mediaThreadRows(title, state, emptyMap(), words).single { it.id == thread }
            assertEquals("video" to text, quote.glyph to quote.text)
            assertEquals(text, row.activity.preview?.text)
            assertEquals(text.substringBefore(" —"), title.notice(context, item).preview)
        }
        val other = title.copy(lexicon = mapOf(LexKeys.CHAT_VIDEO to "Film"))
        assertEquals("Film 0:10", other.notice(context, sent.first()).preview)
    }

    @Test
    fun aReplayedOrFutureItemCannotReadTheCaptionThroughThePublicQuery() {
        val first = items.first()
        val before = RevealedWorld(world, first.seq.dec(), pack)
        val visible = RevealedWorld(world, first.seq, pack)
        val retry = deliver()
        assertNull(before.mediaPreview(thread, first, words))
        assertNull(visible.mediaPreview(thread, items[1], words))
        assertNull(visible.mediaPreview(ThreadId("elsewhere"), first, words))
        assertNull(RevealedWorld(retry, retry.seq, pack).mediaPreview(thread, first, words))
        val state = DirectorState(revealed = before.revealed)
        val rows = before.mediaThreadRows(title, state, emptyMap(), words)
        assertFalse(
            rows.any {
                it.activity.preview
                    ?.text
                    ?.contains("Blue") == true
            },
        )
    }
}
