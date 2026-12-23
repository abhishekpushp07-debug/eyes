import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileDirectoryInputsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun directoryChangesInvalidateTheSelectedTitle() {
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
        val title = temp.newFolder("titles", "demo")
        title.resolve("title.toml").writeText("id = \"demo\"\n")
        StudioTitlePackPlugin().apply(project)
        val task = project.tasks.getByName("compileTitles") as CompileTitles
        val directory = title.resolve("files.toml")
        assertFalse(directory in task.inputsForTitle.files)
        directory.writeText("[[folder]]\nid = \"papers\"\nname = \"Papers\"\n")
        assertTrue(directory in task.inputsForTitle.files)
        val stray = title.resolve("other.toml").apply { writeText("") }
        assertFalse(stray in task.inputsForTitle.files)
        assertTrue(directory.renameTo(title.resolve("files.local")))
        assertFalse(directory in task.inputsForTitle.files)
    }
}
