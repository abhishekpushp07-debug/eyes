package studio.ui.phone

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.engine.director.Pace
import studio.engine.query.mediaPreview
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.kernel.Lexicon
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.notify.NoticeTarget
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.shell.shadeGroups
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class RevealedNoticeTest {
    private val photo = Op.Say(sender, Body.Media("photo", caption = "Harbour", transcript = "Hidden"))
    private val actions = listOf(Op.Enter(chat), photo)

    @Test
    fun attentionNeverGrantsAccessToThePendingCaption() {
        NoticePlayback(actions, follow = true, locked = true).use { fixture ->
            val pending = fixture.select().notices.single()
            assertEquals("Image", pending.preview)
            assertNull(pending.glyph)
        }
    }

    @Test
    fun revealedListBannerShadeAndQuoteUseOneCaptionAndGlyph() =
        runBlocking {
            NoticePlayback(actions).use { fixture ->
                fixture.session().use { time ->
                    val session = time.director
                    session.intent(Intent.SetPace(Pace.INSTANT))
                    session.intent(Intent.Unlock())
                    time.advanceUntilIdle()
                    val frame = session.state.value
                    val selection = fixture.source.select(frame.director, fixture.source.prefix(frame.view))
                    val center = NotificationCenter<NoticeTarget>().advance(selection, START)
                    val banner = assertNotNull(center.banner)
                    val groups = shadeGroups(selection.notices, selection.focus, { it.seq }, { it.context })
                    val row =
                        session.selectors.conversationRows
                            .first()
                            .single()
                    val item = frame.view.items(chat).single()
                    val words: Lexicon = Lexicons.defaults
                    val quote = assertNotNull(frame.view.mediaPreview(chat.id, item, words))
                    assertEquals("Photo — Harbour", quote.text)
                    assertEquals("photo", quote.glyph)
                    assertEquals(quote.text, row.row.preview)
                    assertEquals(quote.glyph, row.glyph)
                    assertEquals(quote.text, banner.preview)
                    assertEquals(quote.glyph, banner.glyph)
                    assertEquals(banner, groups.single().single())
                }
            }
        }

    private companion object {
        const val START = 0L
    }
}
