package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.NoticeKind
import studio.engine.director.clearing
import studio.engine.director.notice
import studio.engine.query.MediaProjection
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.Graphemes
import studio.script.model.AppDef
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class NoticeTest {
    private val title = sample(referenceId).first
    private val contact =
        title.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    private val thread =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val app = title.manifest.apps.first()

    private fun bubble(body: Body) = Item.Bubble(FIRST, null, contact, body)

    @Test
    fun mediaUsesTheTitleLexiconAndOnlyRelevantMetadata() {
        val phrases =
            mapOf(
                LexKeys.NOTICE_PHOTO to "Image",
                LexKeys.NOTICE_VOICE to "Audio {length}",
                LexKeys.NOTICE_DOCUMENT to "File {name}",
                LexKeys.NOTICE_FORWARDED to "{count} messages",
            )
        val custom = title.copy(lexicon = phrases)

        fun preview(body: Body) = custom.notice(thread, bubble(body)).preview
        assertEquals("Image", preview(Body.Media("photo", caption = "Hidden")))
        assertEquals("Audio 1:02", preview(Body.Media("voice", seconds = DURATION, transcript = "Hidden")))
        assertEquals("File record", preview(Body.Doc("record")))
        assertEquals("3 messages", preview(Body.Forward("3 notes")))
    }

    /** The list and the quote ask MediaProjection, the notice and the shade ask Notice. Nobody may call it an attachment. */
    @Test
    fun aFilmSaysItsLengthWhereverItIsPreviewed() {
        val film = Body.Media("video", seconds = DURATION, caption = "The gate")
        val row = MediaProjection(Lexicons.defaults).revealed(true) { Op.Say(contact, film) }
        assertEquals("video", row?.glyph)
        assertEquals("Video 1:02 — The gate", row?.text)
        assertEquals("Video 1:02", title.copy(lexicon = emptyMap()).notice(thread, bubble(film)).preview)
    }

    @Test
    fun previewEndsAtAWholeGraphemeAndFocusClearsOnlyThatContext() {
        val cluster = "👩🏿‍💻"
        val text = "a".repeat(LIMIT.dec()) + cluster + "b".repeat(LENGTH - LIMIT)
        assertEquals(LENGTH, Graphemes.count(text))
        val message = bubble(Body.Text(text))
        val notice = title.notice(thread, message)
        assertEquals(contact, notice.sender)
        assertEquals(LIMIT, Graphemes.count(notice.preview))
        assertTrue(notice.preview.endsWith(cluster))
        val other = title.notice(OpContext.InApp(app.id), message)
        assertEquals(NoticeKind.APP, other.kind)
        assertEquals(app.label, other.preview)
        val all = persistentListOf(notice, other, notice)
        assertEquals(listOf(other), all.clearing(thread).toList())
        assertEquals(all, all.clearing(null))
    }

    /** The notice of [item] in an app of this [kind] with the name Halt. */
    private fun preview(
        kind: String,
        item: Item,
    ): String {
        val halt = AppDef(AppId("halt"), kind, "Halt")
        val named =
            title.manifest.run { TitleManifest(id, name, version, engineApi, seasons = seasons, apps = listOf(halt)) }
        return title.copy(manifest = named).notice(OpContext.InApp(halt.id), item).preview
    }

    private fun pill(
        kind: String,
        what: Pair<String, String>,
    ) = Item.Pill(FIRST, null, SysEvent(kind, mapOf("app" to "Halt", what)))

    /** A chat app and one from outside speak for themselves. In every other app the line is the narrator's. */
    @Test
    fun theNoticeOfAnAppHasItsFirstWordsAndNeverTheNarrators() {
        val told = Item.Narration(FIRST, null, listOf("Your account is open in 2 places", "this phone"))
        val sent = pill("app.notice", "text" to "Your ticket · track 2")
        val asks = pill("perm.request", "perms" to "read your texts")
        assertEquals("Your account is open in 2 places", preview("chat", told))
        assertEquals("Your ticket · track 2", preview("external", sent))
        assertEquals("Wants permission: read your texts", preview("external", asks))
        assertEquals("Halt", preview("files", told))
        assertEquals("Halt", preview("external", told), "on its page this line stands as the narrator's")
    }

    private companion object {
        const val FIRST = 1
        const val LIMIT = 80
        const val LENGTH = 300
        const val DURATION = 62
    }
}
