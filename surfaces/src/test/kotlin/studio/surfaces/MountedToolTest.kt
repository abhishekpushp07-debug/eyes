package studio.surfaces

import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.surfaces.tool.ToolPrompt
import kotlin.test.Test

internal class MountedToolTest {
    @Test
    fun closingTheClockInvalidatesRetainedControlsEvenWhenTheQuestionIsStillOpen() {
        ClockFixture().use { run ->
            val old = checkNotNull(run.open(run.info))
            check(old.question != null)
            old.close()
            check(old.question == null && !old.choose(ONE))
            run.drain()
            check(run.inputs.isEmpty())
            val next = checkNotNull(run.open(run.info))
            check(next.choose(ONE))
            run.assertOnly(Input.Choose(ZERO, ONE))
        }
    }

    @Test
    fun theBarOutlivesThreeFocusChangesAndOldControlsCannotAnswer() {
        ClockFixture().use { run ->
            val owner = run.mount()
            check(owner.prompt == ToolPrompt.INITIAL && owner.present() == null)
            owner.start()
            val thread = OpContext.InThread(GROUP)
            for (destination in listOf(thread, null, thread)) {
                val prior = checkNotNull(owner.present())
                run.session.intent(Intent.Focus(destination))
                run.drain()
                check(run.session.state.value.director.focus == destination)
                check(owner.refresh() != null)
                prior.choose(ZERO)
                owner.expand()
                check(owner.prompt == ToolPrompt.EXPANDED && owner.back())
                check(owner.prompt == ToolPrompt.PINNED && !owner.back())
            }
            run.drain()
            check(
                run.inputs
                    .isEmpty() && run.results.isEmpty(),
            )
            val active = checkNotNull(owner.present())
            active.choose(ONE)
            active.choose(TWO)
            check(owner.present() == null)
            run.assertOnly(Input.Choose(ZERO, ONE))
            check(owner.prompt == ToolPrompt.CLOSED && run.results == listOf(true))
        }
    }

    @Test
    fun twoIndistinguishablePauseRejectionsEachRequireANewTicket() {
        ClockFixture().use { run ->
            val owner = run.mount()
            owner.start()
            repeat(TWO) {
                val token = checkNotNull(owner.present())
                run.session.intent(Intent.Pause)
                token.choose(ONE)
                token.choose(ONE)
                run.drain()
                check(owner.present() == null && run.session.state.value.lastRejection == null)
                run.resume()
                token.choose(ONE)
                run.drain()
                check(
                    run.inputs
                        .isEmpty(),
                )
            }
            check(run.results == listOf(false, false))
            checkNotNull(owner.present()).choose(TWO)
            run.assertOnly(Input.Choose(ZERO, TWO))
            check(run.results == listOf(false, false, true))
        }
    }

    @Test
    fun aWrongRetryStaysPinnedThenTheAcceptedOptionClosesThePrompt() {
        ClockFixture(policy = ClockPolicy(retry = true)).use { run ->
            val owner = run.mount()
            owner.start()
            val first = checkNotNull(owner.present())
            first.choose(ZERO)
            run.drain()
            check(owner.prompt == ToolPrompt.PINNED)
            check(checkNotNull(owner.refresh()).options.first().tried)
            val next = checkNotNull(owner.present())
            first.choose(ONE)
            next.choose(ZERO)
            next.choose(THREE)
            run.drain()
            check(
                run.inputs
                    .single() == Input.Choose(ZERO, ZERO),
            )
            next.choose(ONE)
            run.drain()
            val expected = listOf(Input.Choose(ZERO, ZERO), Input.Choose(ZERO, ONE))
            check(
                run.inputs
                    .toList() == expected && run.results == listOf(true, true),
            )
            check(owner.prompt == ToolPrompt.CLOSED)
        }
    }

    @Test
    fun replacingTheTicketDuringAuthorizationCancelsTheOldAttempt() {
        val target = InfoTarget(GROUP, "a")
        ClockFixture(target).use { run ->
            val owner = run.mount()
            owner.start()
            val control =
                checkNotNull(
                    owner.present {
                        owner.back()
                        true
                    },
                )
            control.submit(target)
            val denied = checkNotNull(owner.present())
            denied.submit(target)
            denied.dismiss()
            denied.choose(ZERO)
            run.drain()
            check(
                run.inputs
                    .isEmpty() && run.results.isEmpty(),
            )
            val active = checkNotNull(owner.present { it is InfoTarget })
            active.submit(Target.Pick(ZERO))
            active.submit(target)
            active.submit(target)
            run.assertOnly(Input.Submit(ZERO, target))
            check(run.results == listOf(true))
        }
    }

    @Test
    fun anAcceptedActorMissStaysOpenAndCannotBeClassifiedAsARejection() {
        val absent = InfoTarget(GROUP, "b")
        ClockFixture(InfoTarget(GROUP, "a")).use { run ->
            val owner = run.mount()
            owner.start()
            val active = checkNotNull(owner.present { it is InfoTarget })
            active.submit(absent)
            active.submit(absent)
            run.drain()
            check(owner.prompt == ToolPrompt.PINNED && run.results == listOf(true))
            check(
                run.inputs
                    .single() == Input.Submit(ZERO, absent),
            )
            check(
                run.session.state.value.interaction
                    ?.index == ZERO,
            )
        }
    }

    @Test
    fun authorizationCannotDispatchAnotherChoiceThroughTheSameControl() {
        ClockFixture().use { run ->
            val owner = run.mount()
            owner.start()
            var attempt: () -> Unit = {}
            val control =
                checkNotNull(
                    owner.present {
                        attempt()
                        false
                    },
                )
            attempt = { control.choose(TWO) }
            control.submit(InfoTarget(GROUP, "a"))
            run.drain()
            check(
                run.inputs
                    .isEmpty() && run.results.isEmpty(),
            )
            control.choose(ONE)
            run.assertOnly(Input.Choose(ZERO, ONE))
        }
    }

    @Test
    fun oldPlaybackCannotAcknowledgeAgainstTheNewPrompt() {
        ClockFixture().use { run ->
            val owner = run.mount()
            owner.start()
            val first = checkNotNull(owner.present())
            run.session.intent(Intent.StartEpisode(ONE))
            first.choose(ONE)
            run.resume()
            check(owner.refresh() == null && owner.prompt == ToolPrompt.CLOSED)
            check(
                run.inputs
                    .isEmpty() && run.results.isEmpty(),
            )
        }
    }
}
