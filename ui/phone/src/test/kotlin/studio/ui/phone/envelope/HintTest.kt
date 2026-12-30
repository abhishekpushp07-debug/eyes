package studio.ui.phone.envelope

import androidx.compose.runtime.saveable.SaverScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
internal class HintTest {
    private fun waiting(
        hint: Hint = Hint(),
        check: TestScope.(Hint) -> Unit,
    ) = runTest {
        val wait = launch { hint.wait() }
        check(hint)
        wait.cancel()
    }

    @Test
    fun `the word comes after eight seconds and goes with his finger`() =
        waiting { hint ->
            testScheduler.advanceTimeBy(Hint.LATE_MS)
            assertFalse(hint.shown)
            testScheduler.runCurrent()
            assertTrue(hint.shown)
            hint.touch()
            assertFalse(hint.shown)
        }

    @Test
    fun `whoever touched it before is told nothing, and not after a new start either`() {
        val touched = Hint().apply { touch() }
        val stored =
            with(Hint.saver) {
                androidx.compose.runtime.saveable
                    .SaverScope { true }
                    .save(touched)
            }
        for (hint in listOf(touched, Hint.saver.restore(checkNotNull(stored)))) {
            waiting(checkNotNull(hint)) {
                testScheduler.advanceUntilIdle()
                assertFalse(it.shown)
            }
        }
    }
}
