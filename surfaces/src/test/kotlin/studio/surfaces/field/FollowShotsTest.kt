package studio.surfaces.field

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FollowShotsTest {
    @Test
    fun crossing() = shot("field-walk-crossing", StreetSample.walk().also { it.take("lamps") })

    @Test
    fun near() = shot("field-walk-near", StreetSample.walk("lamps.near").also { it.keep(near = true) })

    @Test
    fun lost() = shot("field-walk-lost", StreetSample.walk("lamps.near", "over.far"))

    @Test
    fun noticed() = shot("field-walk-noticed", StreetSample.walk("lamps.near", "steps.near"))

    @Test
    fun gone() = shot("field-walk-gone", StreetSample.walk("cloth.near", "over.far"))

    private fun shot(
        name: String,
        walk: Walk,
    ) = fieldShots(name) { followScene(walk, StreetSample.plan, "Stay behind the umbrella. Nobody may turn round.") }
}
