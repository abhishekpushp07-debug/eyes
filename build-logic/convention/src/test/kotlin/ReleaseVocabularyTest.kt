import ReleaseArchiveFixture.archive
import ReleaseArchiveFixture.payloads
import ReleaseArchiveFixture.writeArchive
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.Charset

/** An honest longer word may hold a forbidden one. Nothing else may. */
class ReleaseVocabularyTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val packagesDir by lazy { temp.newFolder("packages") }
    private val assets = archive(mapOf("island" to payloads("island"))).mapKeys { "assets/titles/${it.key}" }
    private val list by lazy { temp.newFile("harmless.txt").apply { writeText("harbouring # to hide somebody\n") } }
    private val task by lazy {
        val project = ProjectBuilder.builder().withProjectDir(temp.root).build()
        project.tasks.register("inspectApk", CheckReleaseContentsTask::class.java).get().apply {
            packages.set(packagesDir)
            mapping.set(temp.newFile("mapping"))
            seed.set(temp.root.resolve("seed").apply { writeText("harbour\nisle\n") })
            requestedTitles.set(setOf("island"))
        }
    }

    /** What the check says about an app that holds this text somewhere in its code. */
    private fun verdict(
        text: String,
        written: Charset = Charsets.UTF_8,
    ): String? {
        writeArchive(packagesDir.resolve("app.apk"), assets + ("strings.bin" to text.toByteArray(written)))
        return runCatching { task.inspect() }.exceptionOrNull()?.message
    }

    @Test
    fun onlyAPlaceInsideAWholeHarmlessWordPasses() {
        for (written in listOf(Charsets.UTF_8, Charsets.UTF_16LE)) {
            task.harmless.set(null as File?)
            assertEquals(REFUSED, verdict("harbouring", written))
            task.harmless.set(list)
            // The letters on both sides are what a DEX file puts there.
            for (fine in listOf("harbouring", "Harbouring", "Kharbouringz", "harbouring harbouring")) {
                assertEquals(fine, null, verdict(fine, written))
            }
            val beside = listOf("harbouring harbour", "harbour harbouring", "harbouring isle", "harbouringharbour")
            val otherEndings = listOf("harbour", "harbours", "harbourin", "harbour ing", "harbourinharbouring")
            for (word in beside + otherEndings) assertEquals(word, REFUSED, verdict(word, written))
        }
    }

    @Test
    fun theListCannotGrowIntoAHole() {
        task.harmless.set(list)
        for (line in listOf(
            "lantern # nice",
            "harbour # the word itself",
            "harbour lights # two words",
            "harbouring",
        )) {
            list.writeText("$line\n")
            assertTrue(
                line,
                verdict("lantern").orEmpty().startsWith(
                    if ('#' in
                        line
                    ) {
                        "Harmless word"
                    } else {
                        "harmless.txt:1"
                    },
                ),
            )
        }
    }

    @Test
    fun theListOfThisRepositoryIsInOrder() {
        val folder = File("../../config/genericity")
        val seed =
            folder
                .resolve(
                    "seed.txt",
                ).readLines()
                .map { it.substringBefore('#').trim() }
                .filter(String::isNotEmpty)
        val harmless = explainedWords(folder.resolve("harmless.txt"))
        val vocabulary = ReleaseVocabulary(seed, harmless)
        for (word in harmless) assertTrue(word, !vocabulary.isIn(word.encodeToByteArray()))
        for (word in seed) assertTrue(word, vocabulary.isIn(word.encodeToByteArray()))
    }

    private companion object {
        const val REFUSED = "Release contains title vocabulary outside a pack"
    }
}
