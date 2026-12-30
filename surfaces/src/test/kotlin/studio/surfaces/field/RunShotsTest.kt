package studio.surfaces.field

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of the run.
internal class RunShotsTest {
    @Test
    fun minuteOne() = shot("field-run-one", 1)

    @Test
    fun theOpenDoor() = shot("field-run-open", 3)

    @Test
    fun theEnd() = shot("field-run-end", 6)

    private fun shot(
        name: String,
        minute: Int,
    ) = fieldShots(name) {
        runStage(HouseSample.sent(HouseSample.late, minute), HouseSample.run(HouseSample.late), HouseSample.plan)
    }
}
