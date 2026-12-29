package studio.surfaces.field

import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.RadioCall

/** What is said, in each of the scenes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes of the run, and calls.
internal class CallShotsTest {
    private val calls = HouseSample.run(HouseSample.late).calls()

    @Test
    fun threeCallsUnderThePlan() =
        fieldShots("field-call-raid") {
            val draft = HouseSample.sent(HouseSample.late, minute = 6, said = 3)
            runStage(draft, HouseSample.run(HouseSample.late), HouseSample.plan)
        }

    @Test
    fun aCallOnTheWay() =
        fieldShots("field-call-walk") {
            val view = StreetSample.walk("lamps.near", "over.far").view
            val call = RadioCall("lost.bridge", "Desk", "Stay where you are. Somebody else takes him from the ferry.")
            val last = view.run.moments.last()
            val moments =
                view.run.moments.replacingAt(
                    view.run.moments.lastIndex,
                    last.copy(calls = persistentListOf(call)),
                )
            followScene(
                Walk(view.copy(run = view.run.copy(moments = moments)), StreetSample::next),
                StreetSample.plan,
                "Stay behind the umbrella.",
            )
        }

    @Test
    fun aCallAfterTheWatch() =
        fieldShots("field-call-watch") {
            val watch =
                GateSample.scene(
                    GateSample.watch.sights
                        .map { it.frame }
                        .take(1),
                    41_000,
                )
            watch.give()
            watchScene(watch, "Watch the gate.", GateSample.stills, calls) {}
        }
}
