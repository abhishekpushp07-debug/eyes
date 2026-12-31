package studio.script.compiler

import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.WriterTable
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.story.EndingTable
import studio.script.model.story.Photo
import studio.script.model.story.SoundHour
import studio.script.model.story.StoryTable
import studio.testkit.Fixtures
import kotlin.io.path.appendText
import kotlin.io.path.readLines
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Serializable
internal data class EveningTable(
    val evening: List<EveningRow>,
)

/** Fields of real tables, so the types are read as the writer meets them. */
@Serializable
internal data class EveningRow(
    val hour: SoundHour,
    val shot: Photo,
    val holds: EndingTable.Row,
)

/** Everything wrong in a row is told at once, each at its line and with the words to type instead. */
internal class StoryFormsTest {
    @get:Rule val temporary = TemporaryFolder()

    private var start = NONE

    private fun faults(rows: String): List<Problem> {
        val root = temporary.newFolder().toPath()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        check(mini.toFile().copyRecursively(root.toFile(), true))
        val file = root.resolve("seasons/s1/e1.bind.toml")
        start = file.readLines().size
        file.appendText(rows.trimIndent())
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val season = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val table = WriterTable(StoryTable("evening", EveningTable.serializer()))
        val tree = Binder.bind(source, season, StoryTables(listOf(table), emptyList()))
        return Lowering.lower(source, tree, tree.episodes.first()).problemsOrEmpty()
    }

    @Test
    fun everyValueWithAFormOfItsOwnSaysWhatToType() {
        val rows =
            """
            [[evening]]
            [evening.hour]
            id = "chime"
            text = "A clock strikes."
            clock = "25.10"
            source = "pin(P01)"
            [evening.shot]
            asset = "Not An Id"
            phone = "Red Phone"
            made = "28 Feb 2028"
            [evening.holds]
            flags = "kept left"
            """
        val name = "Expected a name in small letters, digits and single hyphens, as in \"gate-cam\""
        val expected =
            mapOf(
                CLOCK to "Expected a time of day, as in \"23.49\"",
                ASSET to name,
                // One word, for the id of a conversation begins with its phone, up to the first hyphen.
                PHONE to "'Red Phone' cannot be the id of a phone. Write one word of small letters from a to z and " +
                    "digits, like 'asha'.",
                MADE to "Expected a moment, as in \"28 Feb 2028, 23.49\"",
                FLAGS to "Expected flags, as in \"LEFT\", \"-LEFT\" for not, or \"LEFT+KEPT\" for both",
            )
        // A moment as a bare number would be a minute of the year 1970.
        for (made in listOf("\"28 Feb 2028\"", "1405")) {
            val told = faults(rows.replace("\"28 Feb 2028\"", made))
            assertEquals(expected, told.associate { checkNotNull(it.ref).line - start to it.message }, made)
        }
        val both = faults(rows.replace("kept left", "KEPT-KEPT")).single { it.ref?.line == start + FLAGS }
        assertEquals("Flag KEPT is both required and forbidden", both.message)
    }

    private companion object {
        const val NONE = 0
        const val CLOCK = 5
        const val ASSET = 8
        const val PHONE = 9
        const val MADE = 10
        const val FLAGS = 12
    }
}
