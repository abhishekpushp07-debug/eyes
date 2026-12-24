package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.compiler.assets.GlbInspector
import studio.script.compiler.assets.Inspection
import studio.script.compiler.bind.CameraBinding
import studio.script.compiler.bind.ModelBinding
import studio.script.compiler.bind.ModelIssue
import studio.script.compiler.bind.ModelPart
import studio.script.compiler.bind.ModelSource
import studio.script.compiler.bind.validate

internal class ModelBindingTest {
    private fun asset(raw: String): AssetId = requireNotNull(AssetId.of(raw).getOrNull())

    private val camera = CameraBinding(YAW, PITCH, HOME, CLOSE..FAR)
    private val images = mapOf(asset("a") to setOf("front-part"), asset("b") to setOf("back-part"))
    private val binding =
        ModelBinding(
            ModelSource(requireNotNull(PinId.of("box").getOrNull()), asset("box"), "desk"),
            camera,
            listOf(
                ModelPart("front", "front-part", RADIUS_MM, "Front"),
                ModelPart("back", "back-part", RADIUS_MM, "Back"),
            ),
            images.keys.toList(),
        )
    private val model = GlbInspector.inspect(modelBytes()) as Inspection.Model
    private val supported = setOf("KHR_texture_basisu")

    @Test
    fun twoPartsAcrossTwoDistinctStills() {
        assertTrue(binding.validate(model, images, supported).isEmpty())
        val missing = binding.copy(parts = listOf(binding.parts.first().copy(node = "missing")))
        assertEquals(setOf(ModelIssue.BIND_MODEL_NODE_MISSING), missing.validate(model, images, supported))
        val incomplete = images + (asset("a") to emptySet())
        assertEquals(setOf(ModelIssue.BIND_MODEL_REGION_MISSING), binding.validate(model, incomplete, supported))
    }

    @Test
    fun stillsAreMandatoryEvenWhenNoPartsExist() {
        for (stills in listOf(emptyList(), listOf(asset("a")), listOf(asset("b"), asset("b")))) {
            val invalid = binding.copy(stills = stills, parts = emptyList())
            assertEquals(setOf(ModelIssue.BIND_MODEL_NO_STILLS), invalid.validate(model, images, supported))
        }
    }

    @Test
    fun respectsBothTitleAndViewerCeilings() {
        val limit =
            model.copy(
                size = model.size.copy(bytes = MAX_BYTES),
                mesh = model.mesh.copy(triangles = MAX_TRIANGLES),
                surface = model.surface.copy(materials = MAX_MATERIALS),
            )
        assertTrue(binding.validate(limit, images, supported).isEmpty())
        val oversize =
            listOf(
                GlbInspector.inspect(modelBytes(triangles = OVERSIZE)),
                GlbInspector.inspect(modelBytes(width = MAX_SIDE.inc())),
                limit.copy(mesh = limit.mesh.copy(triangles = MAX_TRIANGLES.inc())),
                limit.copy(size = limit.size.copy(bytes = MAX_BYTES.inc())),
                limit.copy(surface = limit.surface.copy(materials = MAX_MATERIALS.inc())),
            )
        oversize.forEach { assertEquals(setOf(ModelIssue.ASSET_MODEL_BUDGET), binding.validate(it, images, supported)) }
    }

    @Test
    fun rejectsNonFiniteCameraAndPartAndUnsupportedFormat() {
        val broken =
            binding.copy(
                camera = camera.copy(distance = Double.NaN),
                parts = listOf(binding.parts.first().copy(radiusMm = Double.POSITIVE_INFINITY)),
            )
        val expected =
            setOf(
                ModelIssue.BIND_MODEL_CAMERA_INVALID,
                ModelIssue.BIND_MODEL_PART_INVALID,
                ModelIssue.ASSET_MODEL_EXTENSION,
            )
        assertEquals(expected, broken.validate(model, images, emptySet()))
    }

    private companion object {
        const val YAW = 0.0
        const val PITCH = 20.0
        const val HOME = 3.0
        const val CLOSE = 1.5
        const val FAR = 7.0
        const val RADIUS_MM = 8.0
        const val MAX_BYTES = 700_000
        const val MAX_TRIANGLES = 20_000L
        const val MAX_MATERIALS = 3
        const val MAX_SIDE = 1024
        const val OVERSIZE = 45_000
    }
}
