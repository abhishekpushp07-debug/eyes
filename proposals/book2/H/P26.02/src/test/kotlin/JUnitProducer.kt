import org.junit.runner.Description
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener

/** One JUnit 4 request per task. An assumption still receives testFinished. */
internal class JUnitProducer<T : Any>(
    private val task: T,
    private val events: TestEvents<T, Description>,
) : RunListener() {
    override fun testStarted(test: Description) {
        events.before(task, test)
    }

    override fun testFinished(test: Description) {
        events.after(task, test, true)
    }

    // Retire even on class-level failure without an active leaf.
    override fun testIgnored(test: Description) = events.close()
    override fun testAssumptionFailure(failure: Failure) = events.close()
    override fun testFailure(failure: Failure) = events.close()
}
