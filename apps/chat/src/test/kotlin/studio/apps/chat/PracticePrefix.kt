package studio.apps.chat

import studio.engine.director.RevealedWorld
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Fold
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** A second, engine-only route continues the opening through the fortieth saved input. */
internal class PracticePrefix(
    plan: ExchangePlan,
) {
    private val pack = plan.pack
    val requests = mutableListOf<Input>()
    val journal: List<Input>
    val terminal: InputPrefix<String>
    lateinit var page: PracticePage
        private set

    init {
        var step = Vm.run(pack, World.start(plan.title, pack))
        var saved = Journal()
        repeat(INPUTS) { position ->
            val world = step.world
            val next =
                when {
                    position < plan.inputs.size -> plan.inputs[position]
                    position == plan.inputs.size -> saveEvidence(world)
                    else -> continueStory(step)
                }
            requests.add(next)
            step = checkNotNull(Vm.apply(pack, world, next).getOrNull()) { "No practice action at $position" }
            saved = saved.append(next, world, step)
        }
        journal = saved.inputs
        check(journal.size == INPUTS)
        terminal = InputPrefix(journal.size, WorldHash.of(step.world))
    }

    private fun saveEvidence(world: World): Input.SavePin {
        val latest =
            world.threads
                .mapNotNull { (thread, data) ->
                    data.items.lastOrNull { it is Item.Bubble && it.body is Body.Text }?.let {
                        Input.SavePin(thread, it.seq)
                    }
                }.maxBy { it.seq }
        return latest
    }

    private fun continueStory(step: Step): Input {
        val world = step.world
        val open = world.pending
        val block = step.block
        open.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        open.optional.firstOrNull()?.let {
            val action = pack.interactions[it].options.single { option -> option.result == ChoiceResult.RIGHT }
            return Input.Submit(it, action.targets.single())
        }
        return when (block) {
            Block.NeedsSend -> Input.Send
            is Block.NeedsChoice -> decide(world, block.interaction)
            is Block.NeedsPage -> fill(world, block.page)
            else -> error("Practice requires forty input opportunities")
        }
    }

    private fun fill(
        world: World,
        index: Int,
    ): Input.Fill {
        val source = pack.pages[index]
        val blanks = source.lines.flatten().filterIsInstance<PagePart.Blank>()
        page = PracticePage(world.seq, index, source.bank, blanks.size)
        return Input.Fill(index, blanks.map { source.bank.indexOf(it.answer) })
    }

    private fun decide(
        world: World,
        index: Int,
    ): Input {
        val question = pack.interactions[index]
        val options = question.options
        val right = options.indexOfFirst { it.result == ChoiceResult.RIGHT }
        check(right in options.indices)
        return when (question.present) {
            Presentation.PROOF -> {
                val held = world.inventory.pins
                val first =
                    world.pending
                        .attempt(index)
                        .tried
                        .isEmpty()
                val trial = options.firstOrNull { it.result != ChoiceResult.RIGHT && it.pins.any(held::containsKey) }
                val choice = if (first && trial != null) trial else options[right]
                Input.Present(index, choice.pins.first(held::containsKey))
            }

            Presentation.TOOL -> {
                val target = options[right].targets.single()
                val answer = if (target is Target.Message) lookup(world, target) else target
                Input.Submit(index, answer)
            }

            else -> {
                Input.Choose(index, right)
            }
        }
    }

    private fun lookup(
        world: World,
        target: Target.Message,
    ): Target.Message {
        val lines = RevealedWorld(world, world.seq, pack).items(OpContext.InThread(target.thread))
        val texts = lines.filterIsInstance<Item.Bubble>().mapNotNull { (it.body as? Body.Text)?.text }
        return target.copy(fragment = texts.first { Fold.normalize(target.fragment) in Fold.normalize(it) })
    }

    private companion object {
        const val INPUTS = 40
    }
}

/** Only the bank and blank count cross the boundary into the temporary page. */
internal data class PracticePage(
    val revealed: Int,
    val index: Int,
    val bank: List<String>,
    val blanks: Int,
)
