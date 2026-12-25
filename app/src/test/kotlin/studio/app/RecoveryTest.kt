package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.TitleId
import studio.platform.CrashGuard
import studio.platform.Settings
import studio.testkit.FakeWallClock
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RecoveryTest {
    @get:Rule
    val files = TemporaryFolder()

    @Test
    fun anEarlyCrashLoopRestrictsThisLaunchWithoutReopeningThePromptOnRecreation() =
        runTest {
            val guard = CrashGuard({ files.root }, FakeWallClock(), "test")
            val title = TitleId("fixture")
            guard.enter(title, EPISODE)
            repeat(TWO_FAILURES) { guard.uncaughtException(Thread.currentThread(), IllegalStateException()) }

            val recovery = Recovery(guard, debug = false)
            val report = assertNotNull(recovery.load())
            assertEquals(title, report.title)
            assertEquals(EPISODE, report.episode)
            assertTrue(recovery.rendering.lowQuality)
            assertFalse(recovery.rendering.effectsEnabled)
            assertFalse(recovery.rendering.scene3dEnabled)
            val player = Settings(objects3d = true)
            assertFalse(recovery.rendering.allows3d(player))
            recovery.prompt.value = null
            assertNull(recovery.load())
            assertFalse(recovery.rendering.allows3d(player))
            assertNull(guard.previous())
            val next = Recovery(CrashGuard({ files.root }, FakeWallClock(), "test"), debug = false)
            assertNull(next.load())
            assertTrue(next.rendering.effectsEnabled)
            assertFalse(next.rendering.allows3d(null))
            assertTrue(next.rendering.allows3d(player))
            assertFalse(next.rendering.allows3d(player.copy(objects3d = false)))
            recovery.normalExit()
            assertNull(guard.previous())
        }

    private companion object {
        const val EPISODE = 3
        const val TWO_FAILURES = 2
    }
}
