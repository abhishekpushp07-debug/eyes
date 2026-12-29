package check

import org.junit.Test
import studio.apps.chat.media.WaitingPhoto
import studio.apps.chat.media.WaitingPhoto.Effect
import studio.engine.director.DeadlineState
import studio.engine.director.DeadlineTimer
import studio.engine.vm.Input
import studio.sim.WaitPolicyTest
import studio.sim.policy.Expiry

internal class WaitBindingTest {
    @Test fun acceptedExpiriesAdvanceAtTheBoundaryThroughExistingControllers() {
        WaitPolicyTest().campaign(::elapse)
    }

    private fun elapse(site: Expiry) {
        when (site) {
            is Expiry.Deadline -> {
                val inputs = mutableListOf<Input>()
                val timer = DeadlineTimer(DeadlineState(site.interaction, 25_000, 25_000, null)) { _, input ->
                    inputs.add(input)
                }
                timer.lifecycle(0, emptySet())
                val run = timer.run
                timer.tick(24_999, run)
                check(inputs.isEmpty())
                timer.tick(25_000, run)
                timer.tick(25_001, run)
                check(inputs == listOf(Input.Timeout(site.interaction)))
            }
            is Expiry.Fallback -> {
                val due = 1_000L + site.event
                val photo = WaitingPhoto(WaitingPhoto.MediaOpen(200, due, 100))
                photo.handle(WaitingPhoto.Input.ARRIVE, 0)
                check(Effect.TIMEOUT !in photo.handle(WaitingPhoto.Input.TICK, due - 1))
                check(photo.handle(WaitingPhoto.Input.TICK, due) == listOf(Effect.TIMEOUT, Effect.SHOW_VIEWER))
                check(photo.handle(WaitingPhoto.Input.TICK, due + 100) == listOf(Effect.CONTINUE))
            }
        }
    }
}
