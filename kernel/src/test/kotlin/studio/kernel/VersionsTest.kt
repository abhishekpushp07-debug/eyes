package studio.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VersionsTest {
    @Test
    fun firstReleaseSupportsItsOwnAndEarlierContracts() {
        assertEquals(FIRST, EngineApi.CURRENT)
        assertEquals(FIRST, PackFormat.CURRENT)
        assertEquals(SAVE, SaveFormat.CURRENT)
        assertEquals(Outcome.Ok(Unit), Compat.checkTitle(FIRST))
        assertEquals(Outcome.Ok(Unit), Compat.checkTitle(LEGACY))
    }

    @Test
    fun newerContractReportsBothVersions() {
        val problem = assertIs<Outcome.Err>(Compat.checkTitle(NEXT)).problems.single()
        assertEquals(ProblemCode.PACK_ENGINE_TOO_OLD, problem.code)
        assertTrue(problem.message.contains(NEXT.toString()))
        assertTrue(problem.message.contains(EngineApi.CURRENT.toString()))
    }

    private companion object {
        const val LEGACY = 0
        const val FIRST = 1
        const val NEXT = 2
        const val SAVE = 3
    }
}
