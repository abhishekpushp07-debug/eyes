import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CheckReleaseContentsTaskTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        project.tasks.register("inspectArchive", CheckReleaseContentsTask::class.java).get().apply {
            packages.set(temp.newFolder("packages"))
            mapping.set(temp.newFile("mapping"))
            seed.set(temp.newFile("seed").apply { writeText("harbour") })
            template.set(temp.newFile("template").apply { writeText("id = \"starter\"") })
            requestedTitles.set(setOf("harbour", "island"))
        }
    }

    private fun inspect(vararg assets: Pair<String, String>) {
        val apk =
            task.packages
                .get()
                .file("test.apk")
                .asFile
        ZipOutputStream(apk.outputStream()).use { zip ->
            for ((name, text) in assets) {
                zip.putNextEntry(ZipEntry("assets/titles/$name"))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        task.inspect()
    }

    @Test
    fun acceptsOnlyTheSortedExactCatalog() {
        inspect("catalog" to "harbour\nisland\n")
        for (wrong in listOf("island\n", "island\nisland\n", "island\nextra\n", "island\nharbour\n")) {
            assertThrows(GradleException::class.java) { inspect("catalog" to wrong) }
        }
    }

    @Test
    fun checksDirectoryAndEveryOtherIndexField() {
        val path = "harbour/index.json"
        val file = """{"path":"title.pack","sha256":"abcd","size":24}"""
        val valid = """{"engineApi":1,"files":[$file],"title":"harbour","version":1}"""
        inspect(path to valid)
        for (invalid in listOf(
            valid.replace("harbour", "island"),
            "{bad-index",
            valid.replace("title.pack", "HARBOUR.pack"),
            valid.replace("title.pack", "harbour"),
            valid.replace("\"title\":", "\"title\":\"island\",\"title\":"),
            """{"files":[{"title":"harbour"}]}""",
        )) {
            assertThrows(GradleException::class.java) { inspect(path to invalid) }
        }
        assertThrows(GradleException::class.java) { inspect("extra/index.json" to """{"title":"extra"}""") }
    }

    @Test
    fun keepsFixturesAndOtherLocationsProtected() {
        assertThrows(GradleException::class.java) { inspect("mini/label" to "clean") }
        assertThrows(GradleException::class.java) { inspect("harbour/copy/index.json" to """{"title":"harbour"}""") }
        assertThrows(GradleException::class.java) { inspect("catalog.json" to "harbour\n") }
    }
}
