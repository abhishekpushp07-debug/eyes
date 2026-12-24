package studio.script.compiler

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.infoTarget
import studio.script.compiler.emit.AssetFacts
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.model.CanonicalJson
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.FileContent
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FilesSeedsCompatibilityTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val thread = ThreadId("seed-example")
    private val id = AssetId("paper")

    private fun source(
        directory: String = DIRECTORY,
        seeds: String = SEEDS,
    ): TitleSource {
        val root = temp.newFolder().toPath()
        Files.writeString(root.resolve("seeds.toml"), seeds)
        Files.writeString(root.resolve("files.toml"), directory)
        val manifest = TitleManifest(TitleId("sample"), "Sample", ONE, ONE, seasons = emptyList())
        val app = manifest.apps.first().id
        val earlier = ThreadDef(thread, "Earlier", ThreadKind.CHAT, "Earlier", app, preexisting = true)
        val contact = Contact(ContactId("self"), "Self", kind = ContactKind.ME)
        val cast = Cast(listOf(contact), listOf(earlier))
        return TitleSource(root, manifest, cast, emptyMap(), TitleWalker.files(root))
    }

    private fun prepare(input: TitleSource) =
        Emitter.prepare(
            input,
            CompileOptions(),
            AssetManifest(
                listOf(AssetFile("img/item.webp", "image", SIZE, "x", AssetFacts())),
                emptySet(),
                emptyList(),
            ),
        )

    @Test
    fun bothCatalogsSurviveCompilationAndRoundTrip() {
        val result = prepare(source())
        val bytes =
            assertNotNull(
                result.files["title.pack"],
                result.compilation.problems
                    .map { it.code }
                    .toString(),
            )
        val pack = assertNotNull(TitlePack.decode(bytes).getOrNull())
        assertEquals(COUNT, assertNotNull(pack.seeds).earlier[thread])
        val file = assertNotNull(pack.files).files.single()
        assertEquals(id, file.id)
        assertIs<FileContent.Image>(file.source)
        assertTrue(bytes.contentEquals(pack.copy().encode()))
        assertTrue(pack.seeds == pack.copy(files = null).seeds)
        assertEquals(pack.files, pack.copy(seeds = null).files)
    }

    @Test
    fun missingOptionalSectionsAreOmittedInEveryCombination() {
        val result = prepare(source())
        val pack = assertNotNull(TitlePack.decode(result.files.getValue("title.pack")).getOrNull())
        for (seeds in listOf(pack.seeds, null)) {
            for (files in listOf(pack.files, null)) {
                val variant = pack.copy(seeds = seeds, files = files)
                val encoded = CanonicalJson.encode(TitlePack.serializer(), variant)
                val keys = Json.parseToJsonElement(encoded.decodeToString()).jsonObject.keys
                assertEquals(seeds != null, "seeds" in keys)
                assertEquals(files != null, "files" in keys)
                val restored = assertNotNull(TitlePack.decode(variant.encode()).getOrNull())
                assertEquals(files, restored.files)
                assertTrue(seeds == restored.seeds)
                assertTrue(variant.encode().contentEquals(restored.encode()))
            }
        }
    }

    @Test
    fun neitherCatalogCanHideErrorsInTheOther() {
        val broken = source(DIRECTORY.replace("image='item'", "image='other'"), SEEDS.replace("seed-example", "absent"))
        val result = prepare(broken)
        val codes = result.compilation.problems.map { it.code }
        assertTrue(ProblemCode.BIND_FILE_TARGET_MISSING in codes)
        assertTrue(ProblemCode.BIND_SEED_THREAD_UNKNOWN in codes)
        assertTrue(result.files.isEmpty())
    }

    @Test
    fun infoAndFileLineTargetsShareTheSealedCodec() {
        val path = Files.writeString(temp.newFile().toPath(), INFO)
        val binding = assertNotNull(BindingFile.read(path).getOrNull())
        val info = assertNotNull(infoTarget(binding, "seed-example, created"))
        assertEquals(InfoTarget(thread, "created"), info)
        assertNull(infoTarget(binding, "seed-example, other"))
        val sequence = Target.Sequence(listOf(info, Target.File(id), Target.Line(id, LINE)))
        val encoded = CanonicalJson.encode(Target.serializer(), sequence)
        val decoded = Json.decodeFromString(Target.serializer(), encoded.decodeToString())
        assertEquals(sequence, decoded)
    }

    private companion object {
        const val COUNT = 4
        const val ONE = 1
        const val SIZE = 1L
        const val LINE = 1
        const val SEEDS = "[[seed]]\nthread='seed-example'\ncount=4\n"
        const val INFO = "[[info]]\nthread='seed-example'\ncreatedBy='owner'\ncreatedOn='1 Jan 2024'\n"
        const val DIRECTORY = """[[folder]]
id='a'
name='A'
[[file]]
id='paper'
folder='a'
name='Paper'
kind='image'
date='1 Jan 2024'
image='item'
visibleFrom='always'
"""
    }
}
