package studio.engine

import studio.engine.query.ListPreviewKind
import studio.engine.query.ListReceipt
import studio.engine.query.MediaDetails
import studio.engine.query.MediaPreview
import studio.engine.query.MediaProjection
import studio.engine.query.threadPreview
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // Authored counts and duration use the compiler's wire units.
class MediaProjectionTest {
    private val translations =
        Lexicons.layered(
            mapOf(
                LexKeys.CHAT_PHOTO to "Foto",
                LexKeys.MEDIA_PHOTOS to "{count} fotos",
                LexKeys.MEDIA_SCREENSHOT to "Captura",
                LexKeys.MEDIA_SCAN to "Escaneo",
                LexKeys.MEDIA_VIDEO_LOOP to "Vídeo",
                LexKeys.MEDIA_VOICE_DURATION to "Voz {duration}",
                LexKeys.CHAT_LOCATION to "Lugar",
                LexKeys.MEDIA_RIDE_STATUS to "Viaje {status}",
                LexKeys.CHAT_DOCUMENT to "Documento",
                LexKeys.MEDIA_FORWARD_COUNT to "{count} mensajes",
                LexKeys.CHAT_FORWARDED to "Reenvío",
                LexKeys.MEDIA_ATTACHMENT to "Adjunto",
            ),
        )
    private val query = MediaProjection(translations.value)

    @Test
    fun hiddenOperationsDoNotReadStoryOrBindingsAndUnknownKindsAreOpaque() {
        assertEquals(emptyList(), translations.warnings)
        assertNull(query.revealed(false, { error("hidden metadata") }) { error("hidden operation") })
        assertNull(query.revealed(true) { message(Body.Text("Ordinary")) })
        val future = Body.Media("future", caption = "unrecognized", transcript = "unavailable")
        val result = query.revealed(true, { error("unknown metadata") }) { message(future) }
        assertEquals(MediaPreview("attachment", "Adjunto"), result)
        assertNull(query.revealed(true) { Op.Sys(SysEvent("other")) })
    }

    @Test
    fun officialBodyUsesCompilerUnitsLocalizedWordsAndSafeLiteralCaptions() {
        val cases =
            mapOf(
                Body.Media("photo", count = 2) to "2 fotos",
                Body.Media("photo", assets = listOf(AssetId("a"), AssetId("b"))) to "2 fotos",
                Body.Media("photo", caption = "क्षेत्र {name}") to "Foto — क्षेत्र {name}",
                Body.Media("screenshot") to "Captura",
                Body.Media("scan") to "Escaneo",
                Body.Media("voice", seconds = 38, transcript = "Dialogue") to "Voz 0:38",
                Body.Media("video.loop", caption = "Luz") to "Vídeo — Luz",
                Body.Media("location.pin", caption = "京都") to "Lugar 京都",
                Body.Doc("ملاحظات.txt") to "Documento ملاحظات.txt",
                Body.Forward("Uno, dos") to "Reenvío Uno, dos",
            )
        for ((body, text) in cases) {
            assertEquals(text, query.revealed(true) { message(body) }?.text)
        }
    }

    @Test
    fun explicitForwardAndPlaceBindingsOverrideDefaults() {
        val forward = message(Body.Forward("Group"))
        val bundle = query.revealed(true, { MediaDetails(forwardCount = 14) }) { forward }
        val items = query.revealed(true, { MediaDetails(itemTitles = listOf("A", "B")) }) { forward }
        val location =
            query.revealed(true, { MediaDetails(place = "港") }) {
                message(Body.Media("location.pin", caption = "Llegada"))
            }
        assertEquals("14 mensajes", bundle?.text)
        assertEquals("Reenvío A · B", items?.text)
        assertEquals("Lugar 港 — Llegada", location?.text)
    }

    @Test
    fun eventsAndListRowsShareTheSameRevealedText() {
        val ride = query.revealed(true) { Op.Sys(SysEvent("ride.update", mapOf("status" to "En ruta"))) }
        assertEquals(MediaPreview("ride", "Viaje En ruta"), ride)
        val fields = mapOf("kind" to "document", "desc" to "x.txt")
        val event = checkNotNull(query.revealed(true) { Op.Sys(SysEvent("msg.media", fields)) })
        assertEquals(query.revealed(true) { message(Body.Doc("x.txt")) }, event)
        val row = event.threadPreview("Sender", ListReceipt.READ)
        assertEquals(ListPreviewKind.MEDIA, row.kind)
        assertEquals(event.glyph, row.glyph)
        assertEquals(event.text, row.text)
        assertEquals("Sender", row.sender)
        assertEquals(ListReceipt.READ, row.playerReceipt)
    }

    private fun message(body: Body): Op = Op.Say(ContactId("sample"), body)
}
