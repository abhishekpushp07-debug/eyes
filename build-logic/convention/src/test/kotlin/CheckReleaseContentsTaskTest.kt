import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CheckReleaseContentsTaskTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val project by lazy { ProjectBuilder.builder().withProjectDir(temp.root).build() }
    private val apkDir by lazy { temp.newFolder("packages") }
    private val bundleFile by lazy { temp.root.resolve("release.aab") }
    private val apkTask by lazy { inspector("inspectApk").apply { packages.set(apkDir) } }
    private val bundleTask by lazy { inspector("inspectBundle").apply { bundle.set(bundleFile) } }

    private val valid =
        mapOf(
            "catalog" to "harbour\nisland\n",
            "harbour/index.json" to index("harbour"),
            "island/index.json" to index("island"),
            "harbour/title.pack" to pack("harbour"),
            "island/title.pack" to pack("island"),
        )

    @Test
    fun acceptsCompleteApkAndBundleMetadata() {
        inspectBundle(valid)
        inspectApk(valid)
    }

    @Test
    fun requiresACatalogAndAnIndexForEveryApprovedId() {
        for (path in valid.keys) rejectBoth("missing $path", valid - path)
    }

    @Test
    fun bothRootIdsAndEachEpisodeMustBelongToTheDirectory() {
        val path = "island/title.pack"
        rejectBoth("wrong manifest", valid + (path to pack("harbour", "island")))
        rejectBoth("wrong catalog", valid + (path to pack("island", "harbour")))
        rejectBoth("development pack", valid + (path to pack("island").replace("true", "false")))
        val episode = """{"header":{"title":"island","release":true}}"""
        val file = "island/episode.pack"
        inspectBundle(valid + (file to episode))
        rejectBoth("wrong episode", valid + (file to episode.replace("island", "harbour")))
    }

    @Test
    fun fixedCompilerKeysAreNotSecondIdValues() {
        val ids = setOf("files", "pack", "title", "version")
        bundleTask.requestedTitles.set(ids)
        val assets = ids.associate { "$it/index.json" to index(it) } + ids.associate { "$it/title.pack" to pack(it) }
        inspectBundle(assets + ("catalog" to "files\npack\ntitle\nversion\n"))
    }

    @Test
    fun theSeasonMayStartWithADigitAndShareItsIdWithTheTitle() {
        bundleTask.requestedTitles.set(setOf("2-east"))
        inspectBundle(
            mapOf(
                "catalog" to "2-east\n",
                "2-east/index.json" to index("2-east").replace("title.pack", "2-east/e01.pack"),
                "2-east/title.pack" to pack("2-east"),
            ),
        )
    }

    @Test
    fun unrelatedPathPropertiesCannotHideASecondTitleId() {
        val metadata = index("island").replace("\"size\":24", "\"size\":24,\"note\":{\"path\":\"island/e01.pack\"}")
        rejectBoth("repeated ID in another path", valid + ("island/index.json" to metadata))
    }

    @Test
    fun eachApkMustHaveItsOwnCompleteMetadata() {
        inspectApk(valid)
        val partial = (valid - "island/index.json").mapKeys { "assets/titles/${it.key}" }
        writeArchive(apkDir.resolve("partial.apk"), partial)
        assertThrows(GradleException::class.java) { apkTask.inspect() }
    }

    @Test
    fun acceptsOnlyTheSortedExactCatalog() {
        val invalid =
            listOf(
                "island\n",
                "island\nisland\n",
                "island\nextra\n",
                "island\nharbour\n",
                "harbour\nisland/extra\n",
            )
        for (catalog in invalid) rejectBoth("invalid catalog $catalog", valid + ("catalog" to catalog))
    }

    @Test
    fun checksTheRootIndexIdAndEveryOtherIndexField() {
        for (id in listOf("harbour", "island")) {
            val path = "$id/index.json"
            val original = valid.getValue(path)
            val otherId = if (id == "harbour") "island" else "harbour"
            val invalid =
                listOf(
                    index(otherId),
                    index("extra"),
                    "{bad-index",
                    original.replace("title.pack", "${id.uppercase()}.pack"),
                    original.replace("title.pack", id),
                    original.replace("\"title\":", "\"title\":\"$otherId\",\"title\":"),
                    original.replace("\"size\":24", "\"size\":24,\"note\":{\"title\":\"$id\"}"),
                    """{"files":[{"title":"$id"}]}""",
                )
            for (body in invalid) rejectBoth("invalid index at $path: $body", valid + (path to body))
        }
    }

    @Test
    fun rejectsUnapprovedDirectoriesAndIndexesAtAlternatePaths() {
        val unexpected =
            listOf(
                "mini/label" to "clean",
                "extra/label" to "clean",
                "extra/index.json" to index("extra"),
                "harbour/copy/index.json" to index("harbour"),
                "island/copy/index.json" to index("island"),
                "catalog.json" to "harbour\n",
            )
        for ((path, content) in unexpected) rejectBoth("unexpected $path", valid + (path to content))
    }

    @Test
    fun rejectsMisplacedBundleMetadataEvenWithAValidApkPresent() {
        inspectApk(valid)
        assertThrows("catalog outside the base module", GradleException::class.java) {
            inspectBundle(valid - "catalog", mapOf("extra/assets/titles/catalog" to valid.getValue("catalog")))
        }
        assertThrows("duplicate catalog outside the base module", GradleException::class.java) {
            inspectBundle(valid, mapOf("extra/assets/titles/catalog" to "island\n"))
        }
        assertThrows("duplicate index outside the base module", GradleException::class.java) {
            inspectBundle(valid, mapOf("extra/assets/titles/island/index.json" to index("island")))
        }
    }

    private fun inspector(name: String): CheckReleaseContentsTask =
        project.tasks.register(name, CheckReleaseContentsTask::class.java).get().apply {
            mapping.set(temp.root.resolve("mapping").apply { writeText("") })
            seed.set(temp.root.resolve("seed").apply { writeText("harbour") })
            template.set(temp.root.resolve("template").apply { writeText("id = \"starter\"") })
            requestedTitles.set(setOf("harbour", "island"))
        }

    private fun rejectBoth(
        reason: String,
        assets: Map<String, String>,
    ) {
        assertThrows("APK $reason", GradleException::class.java) { inspectApk(assets) }
        assertThrows("AAB $reason", GradleException::class.java) { inspectBundle(assets) }
    }

    private fun inspectApk(assets: Map<String, String>) {
        writeArchive(apkDir.resolve("release.apk"), assets.mapKeys { "assets/titles/${it.key}" })
        apkTask.inspect()
    }

    private fun inspectBundle(
        assets: Map<String, String>,
        extraEntries: Map<String, String> = emptyMap(),
    ) {
        writeArchive(bundleFile, assets.mapKeys { "base/assets/titles/${it.key}" } + extraEntries)
        bundleTask.inspect()
    }

    private fun writeArchive(
        file: File,
        entries: Map<String, String>,
    ) {
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((name, text) in entries) {
                zip.putNextEntry(ZipEntry(name))
                if (name.endsWith(".pack")) zip.writePack(text) else zip.write(text.encodeToByteArray())
                zip.closeEntry()
            }
        }
    }

    private fun ZipOutputStream.writePack(text: String) {
        write("STPK".encodeToByteArray())
        write(PACK_VERSION)
        val buffer = ByteArrayOutputStream()
        GZIPOutputStream(buffer).use { it.write(text.encodeToByteArray()) }
        buffer.writeTo(this)
    }

    private fun pack(
        manifest: String,
        catalog: String = manifest,
    ): String = """{"manifest":{"id":"$manifest"},"catalog":{"id":"$catalog"},"release":true}"""

    private fun index(id: String): String =
        """{"engineApi":1,"files":[{"path":"title.pack","sha256":"abcd","size":24}],"title":"$id","version":1}"""

    private companion object {
        const val PACK_VERSION = 1
    }
}
