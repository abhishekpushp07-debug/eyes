package studio.apps.chat.composer

import studio.engine.FirstRight
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.sample
import studio.engine.query.replyLine
import studio.engine.query.interactionView
import studio.engine.validStep
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.EngineDriver
import java.io.File
import kotlin.test.Test

// Synthetic fixture indices, animation boundaries and episode ordinal.
@Suppress("MagicNumber")
class B08VisibleRetryTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val header = fixture.second.header
    private val world = World.start(title, fixture.second)
    private val thread =
        world.cast.threads
            .first()
            .id
    private val posted = mutableListOf<Input.Choose>()

    private fun pack(mode: Presentation = Presentation.REPLY): EpisodePack {
        val spoken = "Just these words."
        val choices =
            listOf(
                OptionDef("Quiet action", null, ChoiceResult.WRONG),
                OptionDef(
                    "Say something",
                    spoken,
                    ChoiceResult.WRONG,
                    outcome = listOf(Op.Say(world.player, Body.Text(spoken))),
                ),
                OptionDef("Continue"),
            )
        val ask = InteractionDef(mode, null, Resolution.RETRY, "", null, choices)
        val ops = listOf(Op.Enter(OpContext.InThread(thread)), Op.Ask(0), Op.Lock("", true))
        return EpisodePack(header, ops, listOf(ask))
    }

    private fun EpisodePack.open(): Step = Vm.run(this, World.start(title, this))

    private val pack = pack()
    private var step = pack.open()

    private fun tray(complete: Boolean = true): OptionTray? {
        val current = step.world
        val scope = InteractionScope(thread, complete, current.seq)
        val control = BottomRequest(thread).projectInteraction(scope, { current.interactionView(pack, 0) }) {
            if (step.world !== current) return@projectInteraction null
            val line = current.replyLine(pack, it.interaction, it.option)
            posted.add(it)
            step = validStep(pack, current, it)
            ConfirmedReply(line)
        }
        return control.tray
    }

    @Test
    fun realRetryDisablesBothSilentAndSpokenAttemptsAfterPlayback() {
        val first = checkNotNull(tray())
        check(first.pick(0, 0))
        check(first.chosen?.ready == null && first.flight(150, 1) == null)
        val emitted = step.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
        check(emitted.none { it is Item.Bubble })
        check(emitted.count { it is Item.PlayerAction } == if (world.showActions) 1 else 0)
        check(tray(complete = false) == null)
        val second = checkNotNull(tray())
        check(!second.pick(0, 0))
        check(second.pick(1, 0))
        val active = step.emits.filterIsInstance<Emit.ItemAdded>().single().item as Item.Bubble
        val text = (active.body as Body.Text).text
        check(text == second.chosen?.ready?.text && text != second.options[1].label)
        check(second.flight(149, 1) == null && second.flight(150, 1)?.text == text)
        check(step.world.replyLine(pack, 0, 1) == null)
        val third = checkNotNull(tray())
        check(!third.pick(0, 0) && !third.pick(1, 0))
        check(third.pick(2, 0))
        check(posted.size == 3)
        check(step.block == Block.Ended && tray() == null)
    }

    @Test
    fun oldVersionCannotReplayItsChoiceAfterAnotherWindowActs() {
        val stale = checkNotNull(tray())
        val active = checkNotNull(tray())
        check(active.pick(0, 0))
        check(!stale.pick(1, 1))
        check(stale.chosen == null && posted.size == 1)
    }
}
