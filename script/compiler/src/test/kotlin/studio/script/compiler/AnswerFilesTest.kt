package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** An answer that names a clip or a file nobody has is told at its line, before a player looks for it in vain. */
internal class AnswerFilesTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root: Path by lazy {
        temporary.newFolder().toPath().also {
            check(
                Fixtures
                    .repoRoot()
                    .resolve("titles/_fixtures/mini")
                    .toFile()
                    .copyRecursively(it.toFile(), true),
            )
        }
    }

    /** What the compiler says about line [row] when [answer] stands there. */
    private fun told(
        answer: String,
        release: Boolean = false,
    ): List<Problem> {
        val file = root.resolve("seasons/s1/e1.bind.toml")
        val lines = Files.readAllLines(file)
        val row = lines.indexOfFirst { it.startsWith("targets = ") }
        Files.write(file, lines.toMutableList().also { it[row] = "targets = ['$answer']" })
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        return Emitter
            .prepare(source, CompileOptions(release = release))
            .compilation.problems
            .filter { it.ref?.line == row.inc() && it.ref?.file?.endsWith("e1.bind.toml") == true }
    }

    private fun put(path: String) {
        val file = root.resolve(path)
        Files.createDirectories(file.parent)
        Files.writeString(file, "nothing to see")
    }

    @Test
    fun aClipNobodyHasWarnsAtItsLineAndStopsARelease() {
        put("assets/clip/e1/gate-cam.mp4")
        for (answer in listOf(
            "moment(gate-kam, 310)",
            "sequence(pin(P01), stretch(gate-kam, 3, 9))",
            "thing(gate-kam, door, 3)",
        )) {
            val warning = told(answer).single()
            assertEquals(Severity.WARNING to ProblemCode.ASSET_MISSING, warning.severity to warning.code, answer)
            assertContains(warning.message, "Did you mean 'gate-cam'?")
            val stop = told(answer, release = true).single { it.severity == Severity.ERROR }
            assertEquals(ProblemCode.ASSET_MISSING, stop.code, answer)
            assertContains(stop.message, "gate-kam")
        }
        assertEquals(emptyList(), told("moment(gate-cam, 310)"))
        assertEquals(emptyList(), told("""phrase(text("early"), "moment(gate-kam, 3)")"""))
    }

    @Test
    fun aFileNobodyHasIsRefusedAsInFile() {
        val fault = told("detail(return-gat, made)").single()
        assertEquals(Severity.ERROR to ProblemCode.BIND_INVALID, fault.severity to fault.code)
        assertContains(fault.message, "Did you mean 'return-gate'?")
        assertEquals(emptyList(), told("detail(return-gate, made)"))
    }
}
