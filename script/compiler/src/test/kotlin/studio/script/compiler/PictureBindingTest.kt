package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.ArtBinding
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.Region
import studio.script.compiler.emit.pictureMetadata
import studio.script.model.CanonicalJson
import studio.script.model.ir.PictureMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // Normalized synthetic rectangle and source line.
internal class PictureBindingTest {
    private val ref = SourceRef("sample.bind.toml", 1)
    private val fields = mapOf("assets" to JsonArray(listOf(JsonPrimitive("sample"))))
    private val message = Item.Event("Marker", ref)

    @Test
    fun onlyExplicitlyBoundPictureReceivesPlayerFacingGeometryAndDescription() {
        val data = fields + mapOf("alt" to JsonPrimitive("Shape"), "device" to JsonPrimitive("Discard me"))
        val area = Region("edge", "rect", listOf(0.1, 0.2, 0.3, 0.4), "Left edge")
        val binding = ArtBinding(message, BindingBlock(JsonObject(data), ref), listOf(area))
        assertNull(binding.pictureMetadata("other"))
        val output = assertNotNull(binding.pictureMetadata("sample"))
        assertEquals("Shape", output.alt)
        val region = output.regions.single()
        assertEquals(area.id, region.id)
        assertEquals(area.coords, region.coords)
        assertEquals(area.altLabel, region.altLabel)
        val json = CanonicalJson.encode(PictureMetadata.serializer(), output)
        assertFalse("Discard me" in json.decodeToString())
    }

    @Test
    fun absentMetadataKeepsPriorEncoding() {
        val binding = ArtBinding(message, BindingBlock(JsonObject(fields), ref), emptyList())
        assertNull(binding.pictureMetadata("sample"))
    }
}
