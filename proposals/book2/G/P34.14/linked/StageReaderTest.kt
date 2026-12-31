package studio.script.compiler

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.StageSleep
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.LockStageBinding as Lock

class StageReaderTest {
    private fun read(body: String, enabled: Boolean = true) =
        Files.createTempFile("stage", ".toml").let { path ->
            try {
                Files.writeString(path, body)
                if (enabled) BindingFile.readWithStageLocks(path) else BindingFile.read(path)
            } finally {
                Files.deleteIfExists(path)
            }
        }

    @Test fun outcomeStaysDarkUntilFreshWake() {
        val input = "[[stage]]\nat = 'end'\nlock = true\nsettle = 1.2501"
        assertNull(read(input, enabled = false).getOrNull())
        val stage = requireNotNull(read(input).getOrNull()).blocks("stage").single()
        val outcome = SourceRef("e6", 181)
        val schedule = Lock.episode(listOf(Lock.Stage(outcome, Lock.Kind.OUTCOME, read = stage::get)))
        assertNull(schedule.error)
        val sleep = StageSleep(schedule.locks)
        val opening = requireNotNull(sleep.afterItem(outcome))
        assertTrue(sleep.dark(opening, 90))
        assertFalse(sleep.wake(opening, 1340))
        assertFalse(sleep.canReveal)
        assertTrue(sleep.wake(opening, 1341))
        assertTrue(sleep.canReveal)
    }

    @Test fun invalidSecondBlockCannotReturnAPartialFile() {
        for (bad in listOf("lock = 1", "settle = true", "settle = [1]", "lock = 'true'", "settle = '1'")) {
            val result = read("[[stage]]\nlockKeeps = true\n[[stage]]\n$bad")
            assertNull(result.getOrNull())
            val problem = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_INVALID, problem.code)
            assertEquals(3, requireNotNull(problem.ref).line)
        }
    }

    @Test fun neverExtendsUnrelatedTables() {
        assertNull(read("[[pin]]\nlock = true").getOrNull())
        assertNull(read("[[choice]]\nsettle = 1").getOrNull())
        assertNotNull(read("[[stage]]\nhold = 1\nlockKeeps = false").getOrNull())
    }
}
