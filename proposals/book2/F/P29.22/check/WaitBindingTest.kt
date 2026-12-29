package check

import org.junit.Test
import studio.apps.chat.media.WaitingPhoto
import studio.apps.chat.media.WaitingPhoto.Effect
import studio.engine.director.DeadlinePause
import studio.engine.director.DeadlineSave
import studio.engine.director.DeadlineState
import studio.engine.director.DeadlineStore
import studio.engine.director.DeadlineTimer
import studio.engine.vm.Input
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.sim.Bot
import studio.sim.Moves
import studio.sim.OptionKey
import studio.sim.Stop
import studio.sim.WaitPolicyTest
import studio.sim.policy.Expiry
import studio.sim.policy.WaitCoverage
import studio.sim.policy.WaitPolicy
import studio.sim.policy.withExpiry

internal class WaitBindingTest {
    @Test fun acceptedExpiriesAdvanceAtTheBoundaryThroughExistingControllers() {
        WaitPolicyTest().campaign(::elapse)
    }

    private val closes = StoryInstant(120)
    private val site = Expiry.Deadline(0, 0)
    private val timeout = Input.Timeout(0)
    private val manual = Input.Choose(0, 0)

    private fun expiry(input: Input) = site.takeIf { input == timeout }

    private inner class Store : DeadlineStore {
        override var current = DeadlineSave(1, 0, DeadlineState(0, 25_000, 25_000, closes))
        val accepted = mutableListOf<Input>()
        var refuse = false

        override fun commit(expected: DeadlineSave, next: DeadlineSave, at: StoryInstant?, input: Input?): Boolean {
            if (expected != current || (refuse && input != null)) return false
            check(at == closes.takeIf { input == timeout })
            if (input != null) accepted.add(input)
            current = next
            return true
        }
    }

    private fun play(store: Store, percent: Int) = Bot<Boolean, Input>(
        terminal = { done -> if (done) Stop.ENDED else null },
        valid = { _, rng ->
            val left = checkNotNull(store.current.wait).remainingMs
            val moves = Moves<Input>(rng)
            moves.option(OptionKey(0, 0), false, true, manual)
            moves.valid().withExpiry(timeout, left, ::expiry)
        },
        apply = { _, input, _ ->
            val save = store.current
            val timer = checkNotNull(DeadlineTimer.restore(save, store))
            val now = 3_600_000L
            timer.lifecycle(now, emptySet())
            if (input is Input.Choose) {
                timer.choose(now, timer.run, input.option)
            } else {
                check(input == timeout)
                timer.tick(now + checkNotNull(save.wait).remainingMs, timer.run)
            }
            true.takeIf { store.accepted.singleOrNull() == input }
        },
    ).play(false, WaitPolicy(percent, expiry = ::expiry), Rng(8))

    @Test fun restoredLastMillisecondStillAllowsManualZeroAndCountsOnlyAcceptedTimeouts() {
        for (percent in listOf(0, 100)) {
            val store = Store()
            val old = checkNotNull(DeadlineTimer.restore(store.current, store))
            old.lifecycle(0, emptySet())
            val run = old.run
            old.lifecycle(24_999, setOf(DeadlinePause.APP))
            check(store.current.wait?.remainingMs == 1L && store.accepted.isEmpty())
            val trace = play(store, percent)
            old.tick(3_600_001, run)
            val chosen = if (percent == 0) manual else timeout
            check(trace.stop == Stop.ENDED && trace.journal == listOf(chosen))
            check(store.accepted == trace.journal && store.current.wait == null)
            check(trace.picks == mapOf(OptionKey(0, 0) to 1))
            val coverage = WaitCoverage(setOf(site), ::expiry)
            coverage.record(trace)
            check(coverage.report()[site] == if (percent == 0) 0 else 1)
        }
    }

    @Test fun refusedExpiryRestoresAtZeroWithoutOfferingAManualAnswerOrDoubleCounting() {
        val store = Store()
        store.refuse = true
        val rejected = play(store, 100)
        check(rejected.stop == Stop.FAULTED && rejected.journal.isEmpty() && rejected.picks.isEmpty())
        check(store.current.wait?.remainingMs == 0L && store.accepted.isEmpty())
        store.refuse = false
        val retried = play(store, 0)
        check(retried.stop == Stop.ENDED && retried.journal == listOf(timeout))
        check(store.accepted == retried.journal && retried.picks == mapOf(OptionKey(0, 0) to 1))
        check(DeadlineTimer.restore(store.current, store) == null)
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
