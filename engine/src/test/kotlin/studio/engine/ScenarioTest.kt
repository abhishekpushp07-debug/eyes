package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.searchableText
import studio.engine.world.Item
import studio.engine.world.Status
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.EngineDriver
import studio.testkit.Scenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import studio.testkit.scenario as play

internal fun scenario(
    title: String,
    episode: Int,
    compile: (String, Int) -> EngineFixture = ::sample,
    story: StoryScenario.() -> Unit,
): StoryScenario = play({ number -> StoryScenario(EngineDriver.forTitle(title, compile), number) }, episode, story)

internal class StoryScenario(
    val driver: StoryDriver,
    episode: Int,
) : Scenario<Target>() {
    init {
        driver.start(episode)
    }

    val world get() = driver.world
    val pack get() = driver.fixture.second
    private val page get() = checkNotNull(world.pending.page) { "No open page" }

    override val blocking get() = world.pending.interaction
    override val awaitingSend get() = driver.block == Block.NeedsSend
    override val ended get() = driver.block == Block.Ended && world.status == Status.ENDED && world.fault == null
    override val flags get() = world.flags.map { it.value }.toSet()
    override val pins get() =
        world.inventory.pins.keys
            .map { it.value }
            .toSet()
    override val prompts get() =
        (listOfNotNull(blocking) + world.pending.optional).associateWith {
            pack.interactions[it].prompt
        }
    override val correctAnswers get() =
        pack.pages[page]
            .lines
            .flatten()
            .filterIsInstance<PagePart.Blank>()
            .map { it.answer }

    override fun labels(index: Int) = pack.interactions[index].options.map { it.label }

    override fun deliveries(thread: String): List<String> {
        val items = world.threads[checkNotNull(ThreadId.of(thread).getOrNull())]?.items.orEmpty()
        return items.flatMap { item ->
            when (item) {
                is Item.Bubble -> listOf(item.searchableText())
                is Item.Narration -> item.beats
                is Item.PlayerAction -> listOf(item.label)
                is Item.Pill -> item.event.fields.values
                is Item.CardEarned -> listOf(item.text)
                else -> emptyList()
            }
        }
    }

    override fun send() = applyInput(Input.Send)

    override fun choose(
        index: Int,
        option: Int,
    ) = applyInput(Input.Choose(index, option))

    override fun present(
        index: Int,
        pinId: String,
    ) = applyInput(Input.Present(index, checkNotNull(PinId.of(pinId).getOrNull())))

    override fun submit(
        index: Int,
        target: Target,
    ) = applyInput(Input.Submit(index, target))

    override fun fill(answers: List<String>) = applyInput(Input.Fill(page, answers.map(pack.pages[page].bank::indexOf)))

    override fun pinIt(id: String) = applyInput(Input.PinIt(checkNotNull(PinId.of(id).getOrNull())))

    override fun act(target: Target) = applyInput(Input.Act(target))

    override fun dismiss(index: Int) = applyInput(Input.Dismiss(index))

    private fun applyInput(input: Input) {
        driver.apply(input)
    }
}

internal class ScenarioTest {
    @Test
    fun sixQuestionsUseEveryVerbAgainstTheMiniVm() {
        scenario("mini", FIRST, { _, _ -> mini() }) {
            expectBlockedOn("What do")
            pinIt("P01")
            choose("What do", "Save")
            expectFlags("KEPT")
            expectNoFlags("LEFT")
            val greeting =
                pack.ops
                    .filterIsInstance<Op.Say>()
                    .first()
                    .body as Body.Text
            expectDelivered("nell", greeting.text.take(PREFIX))
            choose("Reply", "Did you")
            submit("CLOCK", Target.Pick(SECOND_OPTION))
            act(Target.Text("hatch"))
            expectFlags("FOUND")
            choose("FIND", "hatch")
            expectPins("P01", "P02", "P03")
            present("Show", "P01")
            expectBlockedOn("Show")
            dismiss("Show")
            send()
            fill(listOf("unsure", "the hatch"))
            sendAll()
            assertEquals(TWO, world.stats.sends)
            fillCorrect()
            expectEnded()
            assertEquals(
                listOf(ONE, TWO),
                world.pages
                    .toSortedMap()
                    .values
                    .map { it.correct },
            )
        }
    }

    @Test
    fun ambiguousPromptAndLabelListEveryMatchingLine() {
        val fixture = mini(ambiguous = true)
        val error =
            assertFailsWith<AssertionError> {
                scenario("mini", FIRST, { _, _ -> fixture }) { choose("Reply", "Save") }
            }
        assertTrue(error.message.orEmpty().contains("Reply to Nell"))
        assertTrue(error.message.orEmpty().contains("Reply to Kit"))
        assertFailsWith<AssertionError> {
            scenario("mini", FIRST) { choose("What do", "Missing") }
        }
        val labels =
            assertFailsWith<AssertionError> {
                scenario("mini", FIRST) { choose("What do", "") }
            }
        fixture.second.interactions
            .first()
            .options
            .forEach { assertTrue(labels.message.orEmpty().contains(it.label)) }
    }

    /** Exercise manual pins, optional acts and both page verbs across six mini questions. */
    private fun mini(ambiguous: Boolean = false): EngineFixture {
        val (title, base) = sample()
        val choices =
            base.interactions.map { choice ->
                when {
                    choice.prompt.startsWith("DIFF") -> {
                        action()
                    }

                    ambiguous && choice.prompt.startsWith("What do") -> {
                        InteractionDef(
                            Presentation.REPLY,
                            null,
                            Resolution.COMMIT,
                            "Reply to Nell",
                            null,
                            choice.options,
                        )
                    }

                    else -> {
                        choice
                    }
                }
            }
        val ops =
            base.ops
                .map { op ->
                    if (op is Op.Grant && op.pin == base.pins.first().id) Op.Grant(op.pin, GrantMode.MANUAL) else op
                }.toMutableList()
        if (ambiguous) ops.add(ops.indexOfFirst { it is Op.Ask }, Op.Ask(choices.indexOf(action())))
        val followUp = ops.filterIsInstance<Op.Say>().first { it.from.value == "ash" }
        ops.add(ops.lastIndex, followUp.copy(at = null))
        ops.add(ops.lastIndex, Op.Page(base.pages.size))
        return title to EpisodePack(base.header, ops, choices, base.pages + base.pages, base.pins)
    }

    private fun action(): InteractionDef {
        val flag = checkNotNull(FlagId.of("FOUND").getOrNull())
        val entry = OptionDef("Match", targets = listOf(Target.Text("hatch")), flags = listOf(flag))
        return InteractionDef(Presentation.ACTION, null, Resolution.OPTIONAL, "Reply to Kit", null, listOf(entry))
    }

    private companion object {
        const val PREFIX = 12
        const val FIRST = 1
        const val SECOND_OPTION = 1
        const val ONE = 1
        const val TWO = 2
    }
}
