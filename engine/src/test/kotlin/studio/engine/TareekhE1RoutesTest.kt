package studio.engine

import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.AttemptState
import studio.engine.world.Item
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import studio.script.model.ir.Op
import studio.testkit.EngineDriver
import studio.testkit.Fixtures
import studio.testkit.scenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FIRST_EPISODE = 1
private const val FIRST = 0
private const val SECOND = 1
private const val THIRD = 2
private const val BLANKS = 8
private const val PROOFS = 3
private const val BRANCHES = 9
private const val PREFIX = 16
private const val NONE = 0
private const val KNOWN_UNKNOWNS = 1
private val reference = Fixtures.read("titles/_fixtures/golden/$referenceId/$referenceId-first-right.tsv")
private val firstFlags = reference.lines()[FIRST_EPISODE].substringAfterLast('\t')
private val bestFlags = firstFlags.split(" ").toSet()

internal enum class E1Route(
    val flags: Set<String> = bestFlags,
) {
    BEST,
    CONSOLE_MISSED(bestFlags - setOf("RIG", "WHY", "SCREW")),
    SECOND_CHANCE,
    REFUSED(bestFlags - "WHY"),
    SHOWED_FIRST(bestFlags - "ASKED"),
    STAY(bestFlags - "LEAVE" + "STAY"),
    LEAVE,
    STOPPED(bestFlags - "BLESSED"),
    STAYED_AWAY(bestFlags - "WENT"),
    UNOPENED,
    EXHAUSTED(bestFlags - "SCREW"),
    UNKNOWN,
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

private fun StoryScenario.line(ask: Ask) = pack.interactions[ask.ordinal]

private fun StoryScenario.pick(
    ask: Ask,
    option: Int = FIRST,
) {
    sendAll()
    val question = line(ask)
    expectBlockedOn(question.prompt)
    choose(question.prompt, question.options[option].label.take(PREFIX))
}

private fun StoryScenario.morning(route: E1Route) {
    pick(Ask.ALLOW)
    pick(Ask.ADMIN)
    pick(Ask.GROUP)
    if (route == E1Route.LEAVE) {
        pick(Ask.FILES, SECOND)
        expectBlockedOn(line(Ask.FILES).prompt)
    }
    pick(Ask.FILES)
    pick(Ask.CLOCK)
    sendAll()
    if (route == E1Route.UNOPENED) {
        val patience = world.patience
        present(line(Ask.INSPECTOR).prompt, "P01")
        assertEquals(patience, world.patience, "Near misses are free")
        expectBlockedOn(line(Ask.INSPECTOR).prompt)
    }
    proof(Ask.INSPECTOR, route, "P02")
    send()
    oldChat(route)
}

private fun StoryScenario.oldChat(route: E1Route) {
    val chat = line(Ask.CHAT)
    if (route == E1Route.UNOPENED) {
        choose(chat.prompt, chat.options.last().label)
    } else {
        act(chat.options[FIRST].targets.single())
        pinIt("P03")
    }
    pick(Ask.FATHER, if (route == E1Route.SHOWED_FIRST) SECOND else FIRST)
    if (route == E1Route.UNOPENED) {
        expectBlockedOn(line(Ask.MESSAGE).prompt)
        val missing = Input.Present(Ask.MESSAGE.ordinal, PinId("P03"))
        val invalid = CheckedVm.apply(pack, world, missing).problemsOrEmpty()
        assertEquals(ProblemCode.ENGINE_INPUT_INVALID, invalid.single().code)
        dismiss(line(Ask.MESSAGE).prompt)
    } else if (route != E1Route.SHOWED_FIRST) {
        proof(Ask.MESSAGE, route, "P03")
    }
}

private fun StoryScenario.proof(
    ask: Ask,
    route: E1Route,
    pin: String,
) {
    sendAll()
    expectBlockedOn(line(ask).prompt)
    if (route != E1Route.EXHAUSTED) return present(line(ask).prompt, pin)
    // Both story pins at the first proof are listed. Save unrelated messages already on the phone.
    val limit = world.proof.patience
    if (ask == Ask.INSPECTOR) {
        val thread = ThreadId("group-court-room-6")
        val items = world.threads.getValue(thread).items
        val bubbles = items.filterIsInstance<Item.Bubble>()
        bubbles.take(limit).forEach { driver.apply(Input.SavePin(thread, it.seq)) }
    }
    val pins = world.inventory.playerPins
    assertEquals(limit, pins.size)
    for (saved in pins) {
        expectBlockedOn(line(ask).prompt)
        driver.apply(Input.Present(ask.ordinal, saved))
    }
    val cost = driver.step.emits.filterIsInstance<Emit.PatienceChanged>()
    assertEquals(NONE, cost.singleOrNull()?.left, "Unlisted pin cost")
    val attempt = world.pending.attempt(ask.ordinal)
    assertEquals(AttemptState.EXHAUSTED, attempt.state)
}

private fun StoryScenario.afternoon(route: E1Route) {
    pick(Ask.NURSE)
    pick(Ask.RIDE, if (route == E1Route.STAY) SECOND else FIRST)
    pick(Ask.JUNIOR)
    sendAll()
    val unknown = checkNotNull(driver.fixture.first.manifest.vocab.unknownToken)
    if (route == E1Route.UNKNOWN) fill(List(BLANKS) { unknown }) else fillCorrect()
    val expected = if (route == E1Route.UNKNOWN) KNOWN_UNKNOWNS else BLANKS
    val result = world.pages.values.single()
    assertEquals(expected, result.correct)
    console(route)
}

private fun StoryScenario.console(route: E1Route) {
    pick(Ask.COMPARE, if (route == E1Route.CONSOLE_MISSED) SECOND else FIRST)
    if (route == E1Route.CONSOLE_MISSED) return
    expectFlags("RIG")
    val missed = route == E1Route.SECOND_CHANCE || route == E1Route.REFUSED
    pick(Ask.REASON, if (missed) SECOND else FIRST)
    if (missed) expectNoFlags("WHY")
    proof(Ask.LIGHTS, route, "P05")
    if (missed) pick(Ask.CUE, if (route == E1Route.REFUSED) SECOND else FIRST)
}

private fun StoryScenario.finish(route: E1Route) {
    val before = world.meters.values.single()
    pick(Ask.STATEMENT, if (route == E1Route.STOPPED) THIRD else FIRST)
    if (route == E1Route.STOPPED) assertEquals(before.dec(), world.meters.values.single())
    pick(Ask.STAGE, if (route == E1Route.STAYED_AWAY) SECOND else FIRST)
    sendAll()
    expectEnded()
    val locks = driver.step.emits.filterIsInstance<Emit.Locked>()
    val lock = locks.single { it.endsEpisode }
    val proof = world.pending.attempt(Ask.INSPECTOR.ordinal)
    val inspector = world.cast.contacts.single { it.id == proof.anchor?.contact }
    assertTrue(lock.text.startsWith(inspector.name))
    assertEquals((pack.ops.last() as Op.Lock).text, lock.text)
    assertEquals(route.flags, world.flags.map { it.value }.toSet(), route.name)
    val pins = setOf("P01", "P02", "P03", "P04", "P05", "P06")
    val expected = if (route == E1Route.UNOPENED) pins - "P03" else pins
    assertEquals(expected, world.inventory.pins.mapTo(mutableSetOf()) { it.key.value })
    if (route == E1Route.EXHAUSTED) assertEquals(PROOFS * world.proof.patience, world.stats.unlistedPins)
}

internal fun playEpisodeOne(
    route: E1Route,
    fixture: EngineFixture = sample(referenceId, FIRST_EPISODE),
    coverage: MutableMap<Int, MutableSet<Boolean>> = mutableMapOf(),
): StoryDriver {
    val visited = mutableSetOf<Int>()
    val driver = EngineDriver.forTitle(referenceId, { _, _ -> fixture }) { step, _ -> visited.addAll(step.visited) }
    scenario({ number -> StoryScenario(driver, number) }, FIRST_EPISODE) {
        morning(route)
        afternoon(route)
        finish(route)
        checkBranches(route, visited, coverage)
    }
    return driver
}

private fun StoryScenario.checkBranches(
    route: E1Route,
    visited: Set<Int>,
    coverage: MutableMap<Int, MutableSet<Boolean>>,
) {
    val rig = "RIG" in route.flags
    val why = "WHY" in route.flags
    val fallback = route == E1Route.SECOND_CHANCE || route == E1Route.REFUSED
    val asked = "ASKED" in route.flags
    val went = "WENT" in route.flags
    val leave = "LEAVE" in route.flags
    val expected = listOf(asked, rig, rig && !fallback, fallback, rig, went, why, !why, leave)
    val branches = pack.ops.indices.filter { pack.ops[it] is Op.JumpUnless }
    assertEquals(BRANCHES, branches.size)
    val included = mutableSetOf<Op>()
    val excluded = mutableSetOf<Op>()
    for ((index, pc) in branches.withIndex()) {
        assertTrue(pc in visited)
        val taken = pc.inc() in visited
        assertEquals(expected[index], taken, "${route.name} branch at $pc")
        coverage.getOrPut(pc) { mutableSetOf() }.add(taken)
        val branch = pack.ops.subList(pc.inc(), (pack.ops[pc] as Op.JumpUnless).to)
        if (taken) included.addAll(branch) else excluded.addAll(branch)
    }
    val pills =
        world.threads.values
            .flatMap { it.items }
            .filterIsInstance<Item.Pill>()
    assertEquals(leave, pills.any { it.event.kind == "ride.shared" })
    checkDeliveries(included, excluded)
}

private fun StoryScenario.checkDeliveries(
    included: Set<Op>,
    excluded: Set<Op>,
) {
    val items = world.threads.values.flatMap { it.items }
    for (op in included + excluded) {
        val delivered =
            when (op) {
                is Op.Say -> items.filterIsInstance<Item.Bubble>().any { it.from == op.from && it.body == op.body }
                is Op.Sys -> items.any { it is Item.Pill && it.event == op.event }
                is Op.Narrate -> items.any { it is Item.Narration && it.beats == op.beats }
                else -> continue
            }
        assertEquals(op in included, delivered, "Delivery at ${pack.ops.indexOf(op)}")
    }
}

internal class TareekhE1RoutesTest {
    @Test fun best() = verify(E1Route.BEST)

    @Test fun consoleMissed() = verify(E1Route.CONSOLE_MISSED)

    @Test fun secondChanceTaken() = verify(E1Route.SECOND_CHANCE)

    @Test fun secondChanceRefused() = verify(E1Route.REFUSED)

    @Test fun showedTheFatherFirst() = verify(E1Route.SHOWED_FIRST)

    @Test fun stay() = verify(E1Route.STAY)

    @Test fun leave() = verify(E1Route.LEAVE)

    @Test fun stoppedTheStatement() = verify(E1Route.STOPPED)

    @Test fun stayedAway() = verify(E1Route.STAYED_AWAY)

    @Test fun oldChatUnopened() = verify(E1Route.UNOPENED)

    @Test fun exhaustedEveryProof() = verify(E1Route.EXHAUSTED)

    @Test fun allUnknown() = verify(E1Route.UNKNOWN)

    private fun verify(route: E1Route) {
        val driver = playEpisodeOne(route)
        val flags = driver.world.flags.mapTo(sortedSetOf()) { it.value }
        System.out.appendLine("Episode 1 $route $flags")
    }

    @Test
    fun bothSidesOfEveryBranchWereExecuted() {
        val coverage = mutableMapOf<Int, MutableSet<Boolean>>()
        for (route in E1Route.entries) playEpisodeOne(route, coverage = coverage)
        assertEquals(BRANCHES, coverage.size)
        coverage.forEach { (pc, sides) -> assertEquals(setOf(false, true), sides, "Branch at $pc") }
    }
}
