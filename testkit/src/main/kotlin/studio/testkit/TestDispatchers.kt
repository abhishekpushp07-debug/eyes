package studio.testkit

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import studio.kernel.AppDispatchers

/** Pass runTest's testScheduler to drive the host and the code under test with the same clock. */
public class TestDispatchers(
    public val scheduler: TestCoroutineScheduler = TestCoroutineScheduler(),
) {
    public val dispatchers: AppDispatchers =
        AppDispatchers(
            main = StandardTestDispatcher(scheduler, "main"),
            default = StandardTestDispatcher(scheduler, "default"),
            io = StandardTestDispatcher(scheduler, "io"),
        )
}
