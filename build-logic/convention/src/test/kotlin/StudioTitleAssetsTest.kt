import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StudioTitleAssetsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val source by lazy { temp.newFolder("source") }
    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        project.tasks.register("stage", StudioTitleAssets::class.java).get().apply {
            compiled.set(source)
            assets.set(temp.root.resolve("assets"))
        }
    }
    private val open = listOf("index.json", "title.pack")
    private val whole = open + listOf("seal.json", "seal.sig", "s1/e01.pack")

    @Test
    fun aSealedFolderIsStagedAndItsKeysGoToTheApp() {
        write("harbour", whole)
        source.resolve("keys.txt").writeText("a key")
        task.sealed.set(true)
        task.stage()
        val expected = whole.map { "titles/harbour/$it" } + listOf("titles/catalog", "seal/keys.txt")
        assertEquals(expected.toSet(), staged())
        assertEquals("a key", temp.root.resolve("assets/seal/keys.txt").readText())
        assertEquals("harbour\n", temp.root.resolve("assets/titles/catalog").readText())
    }

    @Test
    fun whatTheCompilerWroteIsStagedAsBefore() {
        write("harbour", open)
        task.stage()
        assertEquals(setOf("titles/harbour/index.json", "titles/harbour/title.pack", "titles/catalog"), staged())
    }

    @Test
    fun aFolderWithoutASealIsRefused() {
        task.sealed.set(true)
        source.resolve("keys.txt").writeText("a key")
        assertEquals("studio.sealedTitles holds no sealed title []", refusal())
        write("harbour", whole)
        write("island", whole - "seal.sig")
        assertEquals("studio.sealedTitles holds no sealed title [island]", refusal())
    }

    @Test
    fun theKeysLieBesideTheTitlesAndNothingElseDoes() {
        task.sealed.set(true)
        write("harbour", whole)
        val rule = "studio.sealedTitles must hold keys.txt beside the titles and nothing else, not "
        assertEquals("$rule[]", refusal())
        source.resolve("keys.txt").writeText("a key")
        source.resolve("doors.txt").writeText("private")
        assertEquals("$rule[doors.txt, keys.txt]", refusal())
        assertEquals(emptySet<String>(), staged())
    }

    private fun refusal() = assertThrows(GradleException::class.java) { task.stage() }.message

    private fun write(
        id: String,
        files: List<String>,
    ) {
        for (path in files) source.resolve("$id/$path").apply { parentFile.mkdirs() }.writeText(path)
    }

    private fun staged(): Set<String> {
        val root = temp.root.resolve("assets")
        return root
            .walkTopDown()
            .filter(File::isFile)
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .toSet()
    }
}
