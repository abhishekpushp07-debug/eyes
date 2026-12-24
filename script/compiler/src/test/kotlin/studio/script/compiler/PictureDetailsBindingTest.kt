package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.emit.pictureDetails
import studio.script.compiler.emit.pictureMetadata
import studio.script.model.CanonicalJson
import studio.script.model.ir.PictureDetails
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val BINDING_LINE = 1

internal class PictureDetailsBindingTest {
    private val ref = SourceRef("sample.bind.toml", BINDING_LINE)
    private val fields = mapOf("assets" to JsonArray(listOf(JsonPrimitive("sample"))))

    private fun image(vararg values: Pair<String, String>): ArtBinding {
        val data = fields + values.associate { (key, value) -> key to JsonPrimitive(value) }
        return ArtBinding(Item.Event("Marker", ref), BindingBlock(JsonObject(data), ref), emptyList())
    }

    @Test
    fun onlyTheBoundAssetCanExposeAuthoredDetails() {
        val image = image("taken" to "23:58", "sent" to "00:01", "device" to " Rear camera ", "depth" to "private")
        assertNull(image.pictureDetails("other"))
        assertNull(image.pictureMetadata("sample"))
        val details = assertNotNull(image.pictureDetails("sample"))
        assertEquals("23:58", details.taken?.format())
        assertEquals("00:01", details.sent?.format())
        assertEquals("Rear camera", details.device)
        assertFalse("private" in CanonicalJson.encode(PictureDetails.serializer(), details).decodeToString())
    }

    @Test
    fun missingAndInvalidFieldsDoNotInventFileFacts() {
        assertNull(image().pictureDetails("sample"))
        assertNull(image("taken" to "24:00", "device" to " ").pictureDetails("sample"))
        val image = image("taken" to "invalid", "device" to "Camera")
        assertEquals(PictureDetails(device = "Camera"), image.pictureDetails("sample"))
    }
}
