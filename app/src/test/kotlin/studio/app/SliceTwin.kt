package studio.app

import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.CardKey
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.CardId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures

internal enum class SliceRoute {
    BEST,
    OTHER,
    SECOND_CHANCE,
    REFUSED,
    SHOWED_FIRST,
    STAY,
    LEAVE,
    STOPPED,
    AWAY,
    UNOPENED,
    EXHAUSTED,
    UNKNOWN,
    STAY_AND_CUE,
}

private enum class Ask {
    ALLOW,
    ADMIN,
    GROUP,
    FILES,
    CLOCK,
    INSPECTOR,
    CHAT,
    FATHER,
    MESSAGE,
    NURSE,
    RIDE,
    JUNIOR,
    COMPARE,
    REASON,
    LIGHTS,
    CUE,
    STATEMENT,
    STAGE,
}

internal class EpisodeOne {
    private val name = referenceId().value
    private val folder = "build/titles/$name"
    val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$folder/title.pack")).getOrNull())
    val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$folder/s1/e01.pack")).getOrNull())
    private val golden = Fixtures.read("titles/_fixtures/golden/$name/$name-first-right.tsv")
    private val best =
        golden
            .lineSequence()
            .drop(ONE)
            .first()
            .substringAfterLast('\t')
            .split(' ')
            .toSet()

    fun simulate(route: SliceRoute): SliceTwin {
        val twin = SliceTwin(title, pack)
        repeat(INPUT_BOUND) {
            if (twin.done) {
                verify(twin, route)
                return twin
            }
            twin.apply(next(route, twin.step))
        }
        error("Input limit for $route")
    }

    private fun next(
        route: SliceRoute,
        step: Step,
    ): Input {
        val world = step.world
        world.pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val choice =
            world.pending.optional.firstOrNull { it == Ask.CHAT.ordinal }
                ?: (step.block as? Block.NeedsChoice)?.interaction
        if (choice != null) return pick(route, world, Ask.entries[choice])
        return when (val block = step.block) {
            Block.NeedsSend -> {
                Input.Send
            }

            is Block.NeedsPage -> {
                val unknown =
                    title.manifest.vocab.unknownToken
                        .takeIf { route == SliceRoute.UNKNOWN }
                pack.fillPage(block.page, unknown)
            }

            else -> {
                error("Unexpected boundary in $route")
            }
        }
    }

    private fun pick(
        route: SliceRoute,
        world: World,
        ask: Ask,
    ): Input {
        val index = ask.ordinal
        val prompt = checkNotNull(world.interactionView(pack, index))
        val attempt = world.pending.attempt(index)
        val first = attempt.tried.isEmpty()
        val choice = pack.interactions[index]
        if (prompt.present == Presentation.PROOF) return present(route, world, ask)
        if (ask == Ask.CHAT &&
            route != SliceRoute.UNOPENED
        ) {
            return Input.Act(prompt.actTargets.filterIsInstance<Target.Thread>().single())
        }
        val alternative =
            when (ask) {
                Ask.CHAT -> choice.options.lastIndex
                Ask.STATEMENT -> if (route == SliceRoute.STOPPED) THIRD else FIRST
                else -> if (first && route.alternate(ask)) SECOND else FIRST
            }
        return Input.Choose(index, alternative)
    }

    private fun present(
        route: SliceRoute,
        world: World,
        ask: Ask,
    ): Input {
        val index = ask.ordinal
        if (route == SliceRoute.EXHAUSTED) return unrelated(world, index)
        if (route == SliceRoute.UNOPENED) {
            if (ask == Ask.MESSAGE) return Input.Dismiss(index)
            if (world.pending
                    .attempt(
                        index,
                    ).pins
                    .isEmpty()
            ) {
                return Input.Present(
                    index,
                    world.inventory.pins.keys.minBy {
                        it.value
                    },
                )
            }
        }
        val accepted =
            pack.interactions[index]
                .options
                .first()
                .targets
                .filterIsInstance<Target.Pin>()
        return Input.Present(index, accepted.first { it.id in world.inventory }.id)
    }

    private fun unrelated(
        world: World,
        index: Int,
    ): Input {
        val saved = world.inventory.playerPins
        val limit = title.manifest.proof.patience
        if (saved.size < limit) {
            val thread = world.threads.entries.first { (_, rows) -> rows.items.count { it is Item.Bubble } >= limit }
            val bubble = thread.value.items.filterIsInstance<Item.Bubble>()[saved.size]
            return Input.SavePin(thread.key, bubble.seq)
        }
        val used = world.pending.attempt(index).pins
        return saved.map { Input.Present(index, it) }.first { it.pin !in used }
    }

    private fun verify(
        twin: SliceTwin,
        route: SliceRoute,
    ) {
        val result = checkNotNull(twin.step.world.result)
        val expected = expectedFlags(route)
        check(result.flags.map { it.value }.toSet() == expected) { "Flags $route" }
        verifyEvidence(twin, route)
    }

    private fun expectedFlags(route: SliceRoute) =
        when (route) {
            SliceRoute.OTHER -> best - setOf("RIG", "WHY", "SCREW")
            SliceRoute.REFUSED -> best - "WHY"
            SliceRoute.SHOWED_FIRST -> best - "ASKED"
            SliceRoute.STAY, SliceRoute.STAY_AND_CUE -> best - "LEAVE" + "STAY"
            SliceRoute.STOPPED -> best - "BLESSED"
            SliceRoute.AWAY -> best - "WENT"
            SliceRoute.EXHAUSTED -> best - "SCREW"
            else -> best
        }

    private fun verifyEvidence(
        twin: SliceTwin,
        route: SliceRoute,
    ) {
        val result = checkNotNull(twin.step.world.result)
        val keys = setOf("P01", "P02", "P03", "P04", "P05", "P06")
        val held =
            result.carry.inventory.pins.keys
                .map { it.value }
                .toSet()
        check(held == if (route == SliceRoute.UNOPENED) keys - "P03" else keys) { "Pins $route" }
        val cards =
            pack.ops
                .filterIsInstance<Op.Sys>()
                .map { it.event }
                .filter { it.kind == "card" }
        val expectedCards =
            cards
                .map {
                    CardKey(
                        CardId(it.fields.getValue("series")),
                        it.fields.getValue("n").toInt(),
                    )
                }.toSet()
        check(expectedCards.isNotEmpty() && result.carry.cards == expectedCards) { "Cards $route" }
        if (route == SliceRoute.EXHAUSTED) check(result.stats.unlistedPins == PROOFS * title.manifest.proof.patience)
        val page = twin.pages.single()
        check(page.correct == if (route == SliceRoute.UNKNOWN) ONE else page.total)
        val lock =
            twin.step.emits
                .filterIsInstance<Emit.Locked>()
                .single { it.endsEpisode }
        check(lock.text == (pack.ops.last() as Op.Lock).text)
    }
}

private fun SliceRoute.alternate(ask: Ask): Boolean =
    when (this) {
        SliceRoute.OTHER -> ask == Ask.COMPARE
        SliceRoute.SECOND_CHANCE -> ask == Ask.REASON
        SliceRoute.REFUSED -> ask == Ask.REASON || ask == Ask.CUE
        SliceRoute.SHOWED_FIRST -> ask == Ask.FATHER
        SliceRoute.STAY_AND_CUE -> ask == Ask.RIDE || ask == Ask.REASON
        SliceRoute.STAY -> ask == Ask.RIDE
        SliceRoute.LEAVE -> ask == Ask.FILES
        SliceRoute.AWAY -> ask == Ask.STAGE
        else -> false
    }

internal class SliceTwin(
    title: TitlePack,
    val pack: EpisodePack,
    carry: Carry = Carry(),
) {
    var step = Vm.run(pack, World.start(title, pack, carry))
        private set
    val inputs = mutableListOf<Input>()
    val pages = mutableListOf<Emit.PageCommitted>()
    val done get() = step.block == Block.Ended
    val hash get() = WorldHash.of(step.world)

    fun apply(input: Input) {
        step =
            checkNotNull(Vm.apply(pack, step.world, input).getOrNull()) {
                "Unaccepted ${input.javaClass.simpleName} at ${inputs.size}"
            }
        inputs.add(input)
        pages.addAll(step.emits.filterIsInstance<Emit.PageCommitted>())
    }
}

internal fun EpisodePack.fillPage(
    number: Int,
    unknown: String? = null,
): Input.Fill {
    val page = pages[number]
    val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
    return Input.Fill(number, blanks.map { page.bank.indexOf(unknown ?: it.answer) })
}

private const val INPUT_BOUND = 120
private const val FIRST = 0
private const val SECOND = 1
private const val THIRD = 2
private const val ONE = 1
private const val PROOFS = 3
