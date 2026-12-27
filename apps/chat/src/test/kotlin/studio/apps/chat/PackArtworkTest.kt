package studio.apps.chat

import studio.apps.chat.media.PackArtwork
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PackHeader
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
