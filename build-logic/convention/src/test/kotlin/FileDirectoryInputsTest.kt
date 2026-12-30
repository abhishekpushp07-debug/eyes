import org.gradle.api.tasks.InputFiles
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileDirectoryInputsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun directoryChangesInvalidateTheSelectedTitle() {
        val title = title()
        val task = compileTitles()
        val directory = title.resolve("files.toml")
        assertFalse(directory in task.inputsForTitle.files)
        directory.writeText("[[folder]]\nid = \"papers\"\nname = \"Papers\"\n")
        assertTrue(directory in task.inputsForTitle.files)
        val stray = title.resolve("other.toml").apply { writeText("") }
        assertFalse(stray in task.inputsForTitle.files)
        assertTrue(directory.renameTo(title.resolve("files.local")))
        assertFalse(directory in task.inputsForTitle.files)
    }

    /** A new or a changed one compiles the title anew. Else a writer looks for his change and does not find it. */
    @Test
    fun aBookAClipAPlaceAndABenchFileBelongToTheTitle() {
        val title = title()
        val task = compileTitles()
        for (path in taken + left) {
            val file = title.resolve(path)
            assertFalse(path, file in task.inputsForTitle.files)
            file.parentFile.mkdirs()
            file.writeText(path)
            assertEquals(path, path in taken, file in task.inputsForTitle.files)
        }
        // Gradle compares what stands in these files, and not only which there are.
        val inputs = CompileTitles::class.java.getMethod("getInputsForTitle")
        assertTrue(inputs.isAnnotationPresent(InputFiles::class.java))
    }

    private fun title(): File =
        temp.newFolder("titles", "demo").apply { resolve("title.toml").writeText("id = \"demo\"\n") }

    private fun compileTitles(): CompileTitles {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        val script =
            ProjectBuilder
                .builder()
                .withParent(project)
                .withName("script")
                .build()
        ProjectBuilder
            .builder()
            .withParent(script)
            .withName("cli")
            .build()
        StudioTitlePackPlugin().apply(project)
        return project.tasks.getByName("compileTitles") as CompileTitles
    }

    private companion object {
        val taken =
            listOf(
                "book/desk.toml",
                "assets/clip/e1/gate.mp4",
                "assets/place/room.glb",
                "assets/place/room.json",
                "assets/place/room-door.webp",
                "assets/audio/bench/e1/street.ogg",
                "assets/audio/bench/e1/street.bench.json",
            )

        /** What the compiler does not read, by a name or a folder that it does not take. */
        val left =
            listOf(
                "book/.desk.toml",
                "book/old/desk.toml",
                "assets/clip/extra/gate.mp4",
                "assets/audio/bench/extra/street.ogg",
                "assets/place/_room.glb",
            )
    }
}
