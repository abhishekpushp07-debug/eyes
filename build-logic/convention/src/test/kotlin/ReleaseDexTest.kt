import ReleaseArchiveFixture.archive
import ReleaseArchiveFixture.payloads
import ReleaseArchiveFixture.writeArchive
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ReleaseDexTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val project by lazy { ProjectBuilder.builder().withProjectDir(temp.root).build() }
    private val mappingFile by lazy { temp.newFile("mapping") }
    private val packagesDir by lazy { temp.newFolder("packages") }
    private val bundleFile by lazy { temp.root.resolve("release.aab") }
    private val apk by lazy { inspector("apk").apply { packages.set(packagesDir) } }
    private val bundle by lazy { inspector("bundle").apply { bundle.set(bundleFile) } }
    private val assets = archive(mapOf("island" to payloads("island")))
    private val primary = dex(listOf("studio.app.StudioActivity"))
    private val forbidden =
        listOf(
            "studio.app.CompareActivity",
            "studio.app.ChatScrollActivity\$Companion",
            "studio.app.StudioDebugApp",
            "studio.app.playtest.Tools",
            "studio.ui.PlaceholderBrief",
            "studio.ui.BriefRenderer",
            "studio.app.BenchmarkActivity",
            "studio.app.PickerBenchmarkActivity",
            "studio.app.debug.DoctorMenu",
            "studio.app.gallery.GalleryKt",
        )

    @Test
    fun rejectsDirectDefinitionsInSecondApk() = rejectDefinitions(apk, renamed = false)

    @Test
    fun rejectsRenamedDefinitionsInSecondApk() = rejectDefinitions(apk, renamed = true)

    @Test
    fun rejectsDirectDefinitionsInBundleFeature() = rejectDefinitions(bundle, renamed = false)

    @Test
    fun rejectsRenamedDefinitionsInBundleFeature() = rejectDefinitions(bundle, renamed = true)

    @Test
    fun permitsReferencesAndUnrelatedNamesInBothFormats() {
        val allowed =
            listOf(
                "studio.app.debugger.Tool",
                "studio.app.gallery2.View",
                "studio.app.CompareActivityGuide",
                "external.CompareActivity",
                "external.SampleBenchmarkActivity",
                "external.BriefRenderer",
                "x.regular",
            )
        mappingFile.writeText("studio.app.Regular -> x.regular:\nstudio.app.CompareActivity -> x.other:\n")
        writePackages(dex(allowed, forbidden + "x.other"))
        apk.inspect()
        bundle.inspect()
    }

    private fun rejectDefinitions(
        task: CheckReleaseContentsTask,
        renamed: Boolean,
    ) {
        for (name in forbidden) {
            val actual = if (renamed) "x.y" else name
            mappingFile.writeText(if (renamed) "$name -> $actual:\n" else "")
            writePackages(dex(listOf("a.First", actual)))
            assertThrows(name, GradleException::class.java) { task.inspect() }
        }
    }

    private fun writePackages(secondary: ByteArray) {
        val clean = assets.mapKeys { "assets/titles/${it.key}" } + ("classes.dex" to primary)
        writeArchive(packagesDir.resolve("first.apk"), clean)
        writeArchive(packagesDir.resolve("second.apk"), clean + ("classes2.dex" to secondary))
        val base = assets.mapKeys { "base/assets/titles/${it.key}" } + ("base/dex/classes.dex" to primary)
        writeArchive(bundleFile, base + ("feature/dex/classes2.dex" to secondary))
    }

    private fun inspector(name: String): CheckReleaseContentsTask =
        project.tasks.register(name, CheckReleaseContentsTask::class.java).get().apply {
            mapping.set(mappingFile)
            seed.set(temp.root.resolve("seed").apply { writeText("harbour") })
            template.set(temp.root.resolve("template").apply { writeText("id = \"starter\"") })
            requestedTitles.set(setOf("island"))
        }
}

private const val HEADER_SIZE = 112
private const val STRING_TABLE = 56
private const val TYPE_TABLE = 64
private const val CLASS_TABLE = 96
private const val CLASS_SIZE = 32
private const val STRING_TERMINATOR: Byte = 0

/** Synthetic DEX tables only. Every referenced class has a type record, but only definitions have a class record. */
private fun dex(
    definitions: List<String>,
    references: List<String> = emptyList(),
): ByteArray {
    val types = (definitions + references).sorted()
    val strings = listOf("A") + types.map { "L${it.replace('.', '/')};" }
    val typeStart = HEADER_SIZE + strings.size * Int.SIZE_BYTES
    val classStart = typeStart + types.size * Int.SIZE_BYTES
    val dataStart = classStart + definitions.size * CLASS_SIZE
    val size = dataStart + strings.sumOf { it.length + Byte.SIZE_BYTES + Byte.SIZE_BYTES }
    val dex = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
    dex.put("dex\n035\u0000".encodeToByteArray())
    dex.position(STRING_TABLE).putInt(strings.size).putInt(HEADER_SIZE)
    dex.position(TYPE_TABLE).putInt(types.size).putInt(typeStart)
    dex.position(CLASS_TABLE).putInt(definitions.size).putInt(classStart)
    dex.position(dataStart)
    for ((index, value) in strings.withIndex()) {
        require(value.length <= Byte.MAX_VALUE)
        dex.putInt(HEADER_SIZE + index * Int.SIZE_BYTES, dex.position())
        dex.put(value.length.toByte()).put(value.encodeToByteArray()).put(STRING_TERMINATOR)
    }
    for (index in types.indices) dex.putInt(typeStart + index * Int.SIZE_BYTES, index.inc())
    for ((index, name) in definitions.sorted().withIndex()) {
        dex.putInt(classStart + index * CLASS_SIZE, types.indexOf(name))
    }
    return dex.array()
}
