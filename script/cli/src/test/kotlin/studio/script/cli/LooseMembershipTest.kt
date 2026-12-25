package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

internal class LooseMembershipTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun aSilentGroupMemberNeedsNoDialogueAndOtherDiagnosticsSurvive() {
        val folder = temporary.newFolder().toPath()
        val file = Files.createDirectory(folder.resolve("e01")).resolve("e01.txt")
        val chapter =
            """
            = EP 1 | Demo | 1 Jan 2030 | Demo
            @ GROUP · Studio
            09:00 Jo: Hello.
            * Jo added Rae
            """.trimIndent()
        Files.writeString(file, "$chapter\n! Done")
        assertEquals(emptyList(), checkLoose(folder).single().problems)
        Files.writeString(file, chapter)
        val missing = LooseProblem(ProblemCode.SEMANTIC_EPISODE_NO_ENDING.name, chapter.lines().size)
        assertEquals(listOf(missing), checkLoose(folder).single().problems)
    }
}
