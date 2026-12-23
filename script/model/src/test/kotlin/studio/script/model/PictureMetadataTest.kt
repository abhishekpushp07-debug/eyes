package studio.script.model

import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.ImageRegion
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PictureMetadata
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // Fixed synthetic operation indexes, geometry and historical V1 encoding.
internal class PictureMetadataTest {
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Open", StoryDate(2028, 1, 1), "Test")
    private val sender = ContactId("sender")
    private val cast = Cast(listOf(Contact(sender, "Sender")))
    private val expect = PackExpectation(header.title, header.season, 1, cast)
    private val say = Op.Say(sender, Body.Media("photo"))
    private val pack = EpisodePack(header, listOf(Op.Enter(OpContext.InScene), say, Op.Lock("End", true)))
    private val ref = AssetRef("sample", "image", true, op = 1)

    @Test
    fun legacyAssetRefCanonicalBytesStayIdentical() {
        val bytes = CanonicalJson.encode(AssetRef.serializer(), ref)
        val legacy =
            """{"aspect":"4:3","brief":null,"hash":null,""" +
                """"id":"sample","kind":"image","op":1,"placeholder":true}"""
        assertEquals(legacy, bytes.decodeToString())
        assertEquals(ref, read(ref))
    }

    @Test
    fun packRoundTripFreezesBothCollectionsAndRejectsWrongOperationOrKind() {
        val coords = mutableListOf(0.25, 0.5, 0.1)
        val regions = mutableListOf(ImageRegion("dot", "circle", coords, "Dot"))
        val data = PictureMetadata("Shapes", regions)
        val image = ref.copy(picture = data)
        coords.clear()
        regions.clear()
        val actual = assertNotNull(read(image)?.picture)
        assertEquals(listOf(0.25, 0.5, 0.1), actual.regions.single().coords)
        assertEquals("Shapes", actual.alt)
        assertNull(read(image.copy(op = 0)))
        assertNull(read(image.copy(kind = "voice")))
    }

    @Test
    fun invalidRectanglesCirclesPolygonsAndDuplicateNamesFailReaderValidation() {
        val area = ImageRegion("a", "rect", listOf(0.0, 0.0, 0.2, 0.2), null)
        val invalid =
            listOf(
                listOf(area, area),
                listOf(ImageRegion("b", "rect", listOf(0.75, 0.0, 0.5, 0.3), null)),
                listOf(ImageRegion("b", "circle", listOf(0.8, 0.4, 0.3), null)),
                listOf(ImageRegion("b", "polygon", listOf(0.1, 0.2, 0.3), null)),
                listOf(ImageRegion("b", "unknown", emptyList(), null)),
            )
        for (bad in invalid) assertNull(read(ref.copy(picture = PictureMetadata(null, bad))))
    }

    private fun read(asset: AssetRef): AssetRef? {
        val bytes = PackCodec.V1.encode(pack.withAssets(false, listOf(asset)))
        return PackReader
            .read(bytes, expect)
            .getOrNull()
            ?.header
            ?.assetRefs
            ?.single()
    }
}
