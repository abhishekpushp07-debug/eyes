package studio.apps.chat

import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.apps.chat.media.PackArtwork
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // Synthetic two-page album with one already loaded page.
class PackArtworkTest {
    private val marker = "Synthetic drawing cue"
    private val ref = AssetRef("second", "image", true, "3:4", marker, op = 0)
    private val first = AssetRef("first", "image", false, hash = "sample", op = 0)
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Media", StoryDate(2028, 1, 1), "Test")
    private val op = Op.Say(ContactId("sender"), Body.Media("photo", count = 2))
    private val base = EpisodePack(header, listOf(op))

    @Test
    fun passagePhotosKeepInterleavedAlbumPagesAcrossShots() {
        val voice = Op.Say(ContactId("sender"), Body.Media("voice"))
        val refs =
            listOf(
                ref.copy(id = "wide", aspect = "2:1", op = 2),
                ref.copy(id = "audio", kind = "voice", op = 1),
                ref.copy(id = "square", aspect = "1:1"),
                ref.copy(id = "tall", aspect = "1:2", op = 2),
                ref,
            )
        val photos = EpisodePack(header, listOf(op, voice, op)).withAssets(false, refs).passagePhotos()
        assertEquals(listOf(2, 0, 2, 0), photos.map { it.first })
        assertEquals(
            listOf("wide" to 2f, "square" to 1f, "tall" to 0.5f, "second" to 0.75f),
            photos.map { (_, art) -> art.card.assetId to art.card.ratio },
        )
    }

    @Test
    fun passagePhotosSkipOnlyDeclaredModelStillsAtTheirGrant() {
        val pack = albumWithModel()
        val model = first.copy(id = "statue", kind = "model", aspect = "1:1", op = 1)
        val front = first.copy(id = "front", op = 1)
        val back = front.copy(id = "back")
        val images = listOf(ref.copy(id = "first"), front, back, ref)
        val refs = listOf(model) + images
        val photos = pack.withAssets(false, refs).passagePhotos()
        assertEquals(listOf(0 to "first", 0 to "second"), photos.map { (pc, art) -> pc to art.card.assetId })
        val invalid =
            listOf(
                refs + front.copy(id = "undeclared"),
                refs.map { if (it == back) back.copy(id = "unknown") else it },
                refs - back,
                refs + front,
                images,
                listOf(model.copy(id = "other")) + images,
                listOf(model.copy(op = 0)) + images,
            )
        for (bad in invalid) assertFailsWith<IllegalStateException> { pack.withAssets(false, bad).passagePhotos() }
        val unbound = EpisodePack(header, pack.ops, pins = pack.pins, direction = pack.direction - "model.1")
        assertFailsWith<IllegalStateException> { unbound.withAssets(false, refs).passagePhotos() }
        assertFailsWith<IllegalStateException> { pack.withAssets(true, refs).passagePhotos() }
    }

    private fun albumWithModel(): EpisodePack {
        val pin = PinId("item")
        val model =
            buildJsonObject {
                put("pin", pin.value)
                put("asset", "statue")
                put("nearest", 1)
                put("distance", 2)
                put("farthest", 3)
                putJsonArray("stills") {
                    addJsonObject { put("asset", "front") }
                    addJsonObject { put("asset", "back") }
                }
            }
        return EpisodePack(
            header,
            listOf(op, Op.Grant(pin)),
            pins = listOf(PinDef(pin, "Item", "A statue")),
            direction = mapOf("model.1" to model, "pin.1" to buildJsonObject { put("model", "statue") }),
        )
    }

    @Test
    fun passagePhotosKeepBoundPageBeforeGeneratedPageAndIgnoreVideoWithoutImages() {
        val album = op.copy(body = Body.Media("photo", count = 2, assets = listOf(AssetId("bound"))))
        val pack = EpisodePack(header, listOf(album, op.copy(body = Body.Media("video.loop"))))
        val refs = listOf(ref.copy(id = "bound"), ref.copy(id = "image-e1-l1-2"))
        val photos = pack.withAssets(false, refs).passagePhotos()
        assertEquals(listOf("bound", "image-e1-l1-2"), photos.map { it.second.card.assetId })
        assertFailsWith<IllegalStateException> { pack.withAssets(false, refs.reversed()).passagePhotos() }
    }

    @Test
    fun passagePhotosRejectAnEntirelyMissingAlbum() {
        val scan = op.copy(body = Body.Media("scan", count = 2))
        val pack = EpisodePack(header, listOf(op, scan)).withAssets(false, listOf(ref.copy(id = "first"), ref))
        assertFailsWith<IllegalStateException> { pack.passagePhotos() }
    }

    @Test
    fun passagePhotosRejectMixedShortAndReleaseAlbums() {
        assertFailsWith<IllegalStateException> { base.withAssets(false, listOf(ref, first)).passagePhotos() }
        assertFailsWith<IllegalStateException> { base.withAssets(false, listOf(ref)).passagePhotos() }
        val release = base.withAssets(true, listOf(ref, ref.copy(id = "other")))
        assertFailsWith<IllegalStateException> { release.passagePhotos() }
    }

    @Test
    fun decodedAlbumPreservesPageOrderAspectAndSenderWithoutCopyingBrief() {
        val raw = base.withAssets(false, listOf(first, ref)).encode()
        val pack = assertNotNull(EpisodePack.decode(raw).getOrNull())
        val item = assertNotNull(PackArtwork.resolve(pack, 0, 1, "Sender", "12.30"))
        assertEquals("second", item.card.assetId)
        assertEquals(0.75f, item.card.ratio)
        assertEquals("Sender", item.card.sender)
        assertEquals("12.30", item.card.time)
        assertFalse(marker in item.card.toString())
        assertFalse(marker in item.toString())
        for (page in listOf(-1, 0, 2)) assertNull(PackArtwork.resolve(pack, 0, page, "", ""))
    }

    @Test
    fun releaseMisboundOrMalformedReferencesCannotProduceDevelopmentCards() {
        assertNull(PackArtwork.resolve(base.withAssets(true, listOf(ref)), 0, 0, "", ""))
        val invalid =
            listOf(
                ref.copy(op = null),
                ref.copy(op = 1),
                ref.copy(kind = "voice"),
                ref.copy(hash = "loaded"),
                ref.copy(placeholder = false),
                ref.copy(aspect = "3:0"),
                ref.copy(aspect = "2147483648:2"),
            )
        for (bad in invalid) assertNull(PackArtwork.resolve(base.withAssets(false, listOf(bad)), 0, 0, "", ""))
        val voice = Op.Say(ContactId("sender"), Body.Media("voice"))
        val wrong = EpisodePack(header, listOf(voice)).withAssets(false, listOf(ref))
        assertNull(PackArtwork.resolve(wrong, 0, 0, "", ""))
    }
}
