package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.assets.GlbInspector
import studio.script.compiler.assets.Inspection
import studio.script.compiler.bind.BoundModel
import studio.script.compiler.bind.CameraBinding
import studio.script.compiler.bind.ModelBinding
import studio.script.compiler.bind.ModelFiles
import studio.script.compiler.bind.ModelIssue
import studio.script.compiler.bind.ModelPart
import studio.script.compiler.bind.ModelSource
import studio.script.compiler.bind.diagnostic
import studio.script.compiler.bind.validate
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.digest
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import java.util.Base64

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

    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun episodeBindingReachesTheGrantAndBothSelectableStills() {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val root = temporary.newFolder().toPath()
        val source = checkNotNull(ManifestReader.read(mini).getOrNull())
        for (file in source.scripts + listOf(mini.resolve("title.toml"), mini.resolve("cast.toml"))) {
            val destination = root.resolve(mini.relativize(file))
            Files.createDirectories(destination.parent)
            Files.copy(file, destination)
        }
        val fixtures = mini.resolve("assets/models")
        val model = Files.createDirectories(root.resolve("assets/model")).resolve("box.glb")
        Files.copy(fixtures.resolve("box.glb"), model)
        val stills = Files.createDirectories(root.resolve("assets/img/e1"))
        for (name in listOf("box-front.webp", "box-back.webp")) Files.copy(fixtures.resolve(name), stills.resolve(name))
        val path = root.resolve("seasons/s1/e1.bind.toml")
        Files.writeString(path, BLOCK)
        val title = checkNotNull(ManifestReader.read(root).getOrNull())
        val result = Emitter.prepare(title, CompileOptions())
        val season = title.manifest.seasons.first()
        val expected = PackExpectation(title.manifest.id, season.id, season.episodes.first().number, title.cast)
        val bytes = checkNotNull(result.files["s1/e01.pack"]) { result.compilation.problems.toString() }
        val episode = checkNotNull(PackReader.read(bytes, expected).getOrNull())
        val tree = result.seasons.first().tree
        val episodeTree = tree.episodes.first()
        val bindings = episodeTree.bindings.overrides
        assertGrantStills(episode, bindings.models.values.single())

        fun rejects(
            block: String,
            issue: ModelIssue,
            strict: Boolean = false,
        ) {
            Files.writeString(path, block)
            val errors = bindSeason(title, season, strict).problems
            assertTrue(errors.any { it.message == issue.name })
        }
        rejects(BLOCK.replace("node='front'", "node='missing'"), ModelIssue.BIND_MODEL_NODE_MISSING)
        rejects(BLOCK.replace("rig='desk'", "pitch=91"), ModelIssue.BIND_MODEL_CAMERA_INVALID)
        rejects(BLOCK.substringBefore("[[model.stills]]"), ModelIssue.BIND_MODEL_NO_STILLS, strict = true)
        rejects("[[pin]]\nid='P01'\nmodel='box'\n", ModelIssue.BIND_MODEL_NO_STILLS)

        Files.move(stills.resolve("box-front.webp"), stills.resolve("box.webp"))
        Files.writeString(path, BLOCK.replace("asset='box-front'", "asset='box'"))
        val collision = checkNotNull(ManifestReader.read(root).getOrNull())
        val rejected = Emitter.prepare(collision, CompileOptions())
        assertTrue(rejected.files.isEmpty())
        val problems = rejected.compilation.problems
        assertTrue(problems.any { it.code == ProblemCode.ASSET_DUPLICATE && it.severity == Severity.ERROR })
    }

    private fun assertGrantStills(
        episode: EpisodePack,
        bound: BoundModel,
    ) {
        val pairs = bound.binding.parts.map { it.node to it.region }
        assertEquals(listOf("front" to "front", "back" to "back"), pairs)
        val regions = mapOf(asset("box-front") to listOf("front"), asset("box-back") to listOf("back"))
        assertEquals(regions, bound.regions.mapValues { (_, areas) -> areas.map { it.id } })
        val grant =
            episode.direction.keys
                .single { it.startsWith("model.") }
                .substringAfter('.')
                .toInt()
        assertEquals(bound.binding.source.pin, (episode.ops[grant] as Op.Grant).pin)
        assertEquals(bound.block.data, episode.direction.getValue("model.$grant"))
        val refs = episode.header.assetRefs.filter { it.op == grant }
        val expected = mapOf("box" to "model", "box-front" to "image", "box-back" to "image")
        assertEquals(expected.size, refs.size)
        assertEquals(expected, refs.associate { it.id to it.kind })
        assertTrue(refs.all { !it.placeholder && it.hash != null && it.picture == null && it.details == null })
    }

    @Test
    fun crossEpisodeStillAliasesMustHaveTheSameHash() {
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val source = checkNotNull(ManifestReader.read(mini).getOrNull())
        val original = "first".encodeToByteArray()
        val first =
            AssetFile("assets/img/e1/box-front.webp", "image", original.size.toLong(), digest(original), AssetFacts())
        val alias = first.copy(path = "assets/img/e2/box-front.webp")

        fun prepare(files: List<AssetFile>) =
            Emitter.prepare(source, CompileOptions(), AssetManifest(files, emptySet(), emptyList()))

        val bytes = prepare(listOf(first, alias)).files.getValue("title.pack")
        val pack = checkNotNull(TitlePack.decode(bytes).getOrNull())
        assertEquals(mapOf("box-front" to first.sha256), pack.assets)

        val changed = alias.copy(sha256 = digest("other".encodeToByteArray()))
        for (files in listOf(listOf(first, changed), listOf(changed, first))) {
            val rejected = prepare(files)
            assertTrue(rejected.files.isEmpty())
            val problems = rejected.compilation.problems
            assertTrue(problems.any { it.code == ProblemCode.ASSET_DUPLICATE && it.severity == Severity.ERROR })
        }
    }

    @Test
    @Suppress("MagicNumber") // Byte offsets within the synthetic WebPs.
    fun incompleteWebpCannotSupplyAStillOrItsHotspot() {
        val root = temporary.newFolder().toPath()
        val views = Files.createDirectories(root.resolve("assets/img/e1"))
        val decoder = Base64.getDecoder()
        // Synthetic one-pixel lossless and extended WebPs.
        val front = decoder.decode("UklGRhwAAABXRUJQVlA4TA8AAAAvAAAAAAcQ/Y/+ByKi/wEA")
        val back =
            decoder.decode(
                "UklGRlgAAABXRUJQVlA4WAoAAAAQAAAAAAAAAAAAQUxQSAIAAAAAv1ZQOCAwAAAA" +
                    "EAIAnQEqAQABAAIANCWgAnS6AfgB+AADyAD+5mnf+1oDg1X+Z//774UR26/zFAAA",
            )
        Files.write(views.resolve("a.webp"), front)
        val second = Files.write(views.resolve("b.webp"), back)
        val files = ModelFiles(root)

        fun issues() = binding.validate(model, images.filterKeys { files.still(1, it) }, supported)

        assertTrue(issues().isEmpty())
        val truncated = back.copyOf(back.lastIndex)
        val canvasOnly = decoder.decode("UklGRhYAAABXRUJQVlA4WAoAAAAQAAAAAAAAAAAA")
        val wrongCanvas = back.copyOf().apply { this[16] = 9 }
        val wrongSignature = back.copyOf().apply { this[51] = 0 }
        val shortChunk = front.copyOf(front.size - 2).apply { this[4] = (size - 8).toByte() }
        val duplicate = (front + front.copyOfRange(12, front.size)).apply { this[4] = (size - 8).toByte() }
        val expected = setOf(ModelIssue.BIND_MODEL_NO_STILLS, ModelIssue.BIND_MODEL_REGION_MISSING)
        val malformed = listOf(truncated, canvasOnly, wrongCanvas, wrongSignature, shortChunk, duplicate)
        for (broken in malformed) {
            Files.write(second, broken)
            assertEquals(expected, issues())
        }
    }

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
    fun onlyKtx2TexturesCanBeBoundToAnEpisode() {
        val texture = model.surface.textures.single()
        for (mime in listOf("image/png", "image/jpeg")) {
            val raw = model.surface.copy(textures = listOf(texture.copy(mimeType = mime)))
            val issues = binding.validate(model.copy(surface = raw), images, supported)
            assertEquals(setOf(ModelIssue.ASSET_MODEL_INVALID), issues)
        }
        assertTrue(binding.validate(model, images, supported).isEmpty())
    }

    @Test
    fun gpuSpecificKtx2CanBeInspectedButCannotBeBoundAsBasis() {
        val bytes = modelBytes(extensions = ModelExtensions(vkFormat = ASTC_4X4_SRGB))
        val inspected = GlbInspector.inspect(bytes) as Inspection.Model
        assertEquals(setOf(ModelIssue.ASSET_MODEL_INVALID), binding.validate(inspected, images, supported))
    }

    @Test
    fun onlySelectedWebpOverridesAreUnsupported() {
        val spec = ModelExtensions(optional = "EXT_texture_webp")
        val declared = GlbInspector.inspect(modelBytes(extensions = spec)) as Inspection.Model
        val bytes = modelBytes(extensions = spec.copy(selected = true))
        val selected = GlbInspector.inspect(bytes) as Inspection.Model
        assertTrue(binding.validate(declared, images, supported).isEmpty())
        assertEquals(setOf("EXT_texture_webp"), selected.unsupported(supported))
        assertEquals(setOf(ModelIssue.ASSET_MODEL_EXTENSION), binding.validate(selected, images, supported))
    }

    @Test
    fun bindingDiagnosticNamesTheUnsupportedRequiredExtension() {
        val spec = ModelExtensions(required = "VENDOR_unknown", optional = "KHR_texture_basisu")
        val inspected = GlbInspector.inspect(modelBytes(extensions = spec)) as Inspection.Model
        val issue = binding.validate(inspected, images, supported).single()
        assertEquals(ModelIssue.ASSET_MODEL_EXTENSION, issue)
        assertTrue(issue.diagnostic(inspected).contains(spec.required))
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
        const val BLOCK = """[[model]]
pin='P01'
asset='box'
rig='desk'
distance=3.6
nearest=1.2
farthest=12
hotspots=[
    {node='front',region='front',radiusMm=30,altLabel='Front'},
    {node='back',region='back',radiusMm=30,altLabel='Back'}
]
[[model.stills]]
asset='box-front'
regions=[{id='front',shape='circle',coords=[0.5,0.5,0.07]}]
[[model.stills]]
asset='box-back'
regions=[{id='back',shape='circle',coords=[0.5,0.5,0.07]}]
"""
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
        const val ASTC_4X4_SRGB = 158
        const val OVERSIZE = 45_000
    }
}
