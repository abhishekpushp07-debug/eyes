package studio.ui.phone

import studio.engine.query.interactionView
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.phone.plugin.SurfaceStyle
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.SurfaceRequest
import studio.ui.phone.shell.interactionSurface
import kotlin.test.Test

internal class BoundInteractionProbeTest {
    private var state = PhoneUiState<String>(locked = false)

    @Test
    fun aRejectedProofCanBeCorrectedOnTheSameSheet() {
        val episode = AttemptEpisode(1)
        val (index, opened) = episode.open { it.present == Presentation.PROOF }
        val original = checkNotNull(opened.world.interactionView(episode.pack, index))
        val missing = PinId("probeAbsent")
        check(missing !in opened.world.inventory)
        val held = episode.pack.interactions[index].options
            .filter { it.result == ChoiceResult.RIGHT }
            .flatMap { it.pins }
            .first { it in opened.world.inventory }
        var step = opened
        val inputs = mutableListOf<Input>()
        val sheet = SurfaceRequest("proof", original, SurfaceStyle.Sheet, required = false, canPin = true)
            .interactionSurface({ state.overlay }, { state = PhoneReducer.reduce(state, it) }) { view, input ->
                check(view === original && step.world.interactionView(episode.pack, index) == view)
                inputs.add(input)
                val next = Vm.apply(episode.pack, step.world, input).getOrNull() ?: return@interactionSurface false
                step = next
                step.world.interactionView(episode.pack, index) == null
            }
        sheet.present()
        val before = checkNotNull(state.overlay)
        sheet.submit(Target.Pin(missing))
        check(state.overlay === before && step === opened)
        sheet.submit(Target.Pin(held))
        check(state.overlay == null && step.emits.any { it is Emit.Closed && it.interaction == index })
        sheet.submit(Target.Pin(held))
        check(inputs == listOf(Input.Present(index, missing), Input.Present(index, held)))
    }

    @Test
    fun toolMissKeepsTheSheetAndTheDeliveredMessageClosesItOnce() {
        val episode = AttemptEpisode(1)
        val index = 0
        val player = World.start(episode.title, episode.pack).player
        val thread = episode.title.cast.threads.first { entry -> entry.members.any { it != player } }
        val sender = thread.members.first { it != player }
        val target = Target.Message(thread.id, "delivered")
        val option = OptionDef("select", targets = listOf(target))
        val interaction = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "select", null, listOf(option))
        val pack = EpisodePack(
            episode.pack.header,
            listOf(
                Op.Enter(OpContext.InThread(thread.id)),
                Op.Say(sender, Body.Text(target.fragment)),
                Op.Ask(index),
                Op.Lock("end", true),
            ),
            listOf(interaction),
        )
        val opened = Vm.run(pack, World.start(episode.title, pack))
        val original = checkNotNull(opened.world.interactionView(pack, index))
        check(original.options.isEmpty())
        val miss = Target.Text("probe miss")
        var step = opened
        val inputs = mutableListOf<Input>()
        val sheet = SurfaceRequest("search", original, SurfaceStyle.Sheet, required = false, canPin = false)
            .interactionSurface({ state.overlay }, { state = PhoneReducer.reduce(state, it) }) { view, input ->
                check(view === original)
                inputs.add(input)
                step = pack.accept(step, input)
                step.world.interactionView(pack, index) == null
            }
        sheet.present()
        val before = checkNotNull(state.overlay)
        sheet.submit(miss)
        check(state.overlay === before && step.emits.single() is Emit.ToolMiss)
        step.checkSilent()
        sheet.submit(target)
        check(state.overlay == null && step.emits.any { it is Emit.Closed && it.interaction == index })
        sheet.submit(miss)
        check(inputs == listOf(Input.Submit(index, miss), Input.Submit(index, target)))
    }
}
