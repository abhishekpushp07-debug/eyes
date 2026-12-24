package studio.script.model

import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PictureDetails
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber") // The fixture keeps its still at operation 1.
internal class PictureDetailsTest {
    private val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "Open", StoryDate(2028, 1, 1), "Test")
    private val sender = ContactId("sender")
    private val expected = PackExpectation(header.title, header.season, 1, Cast(listOf(Contact(sender, "Sender"))))
    private val details = PictureDetails(StoryClock(1439), StoryClock(2), "Rear camera")
    private val still = AssetRef("sample", "image", true, op = 1, details = details)

    @Test
    fun explicitDetailsRoundTripSeparatelyFromPictureGeometry() {
        for (kind in listOf("photo", "screenshot", "scan")) assertEquals(still, read(still, kind))
        val device = still.copy(details = PictureDetails(device = "Camera"))
        assertEquals(device, read(device))
        val absent = still.copy(details = null)
        assertEquals(absent, read(absent))
        assertNull(still.picture)
    }

    @Test
    fun detailsRequireAStillMediaOperationAndAUsableField() {
        assertNull(read(still.copy(op = null)))
        assertNull(read(still.copy(op = 0)))
        assertNull(read(still.copy(kind = "voice")))
        assertNull(read(still, "voice"))
        assertNull(read(still.copy(details = PictureDetails())))
        assertNull(read(still.copy(details = PictureDetails(device = "  "))))
        assertNull(read(still.copy(details = PictureDetails(device = "one\ntwo"))))
    }

    private fun read(
        ref: AssetRef,
        kind: String = "photo",
    ): AssetRef? {
        val operations = listOf(Op.Enter(OpContext.InScene), Op.Say(sender, Body.Media(kind)), Op.Lock("End", true))
        val pack = EpisodePack(header, operations).withAssets(false, listOf(ref))
        return PackReader
            .read(PackCodec.V1.encode(pack), expected)
            .getOrNull()
            ?.header
            ?.assetRefs
            ?.single()
    }
}
