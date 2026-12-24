package studio.surfaces

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.engine.query.NotebookReader
import studio.engine.query.selectors
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.CardKey
import studio.engine.world.Item
import studio.kernel.CardId
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.surfaces.compare.CompareAnswer
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.compare.places
import studio.surfaces.tool.MountedTool
import studio.surfaces.tool.ToolPrompt
import studio.testkit.Fixtures

/** ToolSession runs the VM twin independently and compares each published hash and committed-input count. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class E1FullUiTest {
    @Test
    fun consoleAndReason() = runRoute(Route.RIGHT)

    @Test
    fun otherSpotSkipsReason() = runRoute(Route.OTHER_SPOT)

    @Test
    fun voiceNoteThenConversation() = runRoute(Route.VOICE)

    private fun runRoute(route: Route) {
        ToolSession().use { phone ->
            EpisodeRoute(phone, route).finish()
        }
    }
}

private enum class Route { RIGHT, OTHER_SPOT, VOICE }

private class EpisodeRoute(
    private val phone: ToolSession,
    private val route: Route,
) {
    private val inputs = mutableListOf<Input>()
    private val visited = phone.step.visited.toMutableSet()
    private val surfaces = mutableListOf<MountedTool>()
    private var signed = false
    private var compared = false
    private var searched = false
    private var secondChance = false

    fun finish() =
        with(phone) {
            repeat(LIMIT) {
                val pin =
                    state.view.offers.keys
                        .firstOrNull()
                if (pin != null) {
                    tap(Input.PinIt(pin))
                    return@repeat
                }
                val prompt = state.interaction
                if (prompt?.present == Presentation.ACTION) {
                    val route = prompt.actTargets.filterIsInstance<Target.Thread>().single()
                    tap(Input.Act(route))
                    return@repeat
                }
                when (val block = step.block) {
                    Block.NeedsSend -> {
                        tap(Input.Send)
                    }

                    is Block.NeedsPage -> {
                        sign(block.page)
                    }

                    is Block.NeedsChoice -> {
                        decide()
                    }

                    Block.Ended -> {
                        checkEnd()
                        return@with
                    }

                    else -> {
                        error("Unexpected route boundary $block")
                    }
                }
            }
            error("Episode did not end")
        }

    private fun decide() =
        with(phone) {
            val prompt = checkNotNull(state.interaction)
            check(prompt.index == index)
            when {
                prompt.tool == "compare" -> {
                    compare()
                }

                prompt.tool == "search" -> {
                    reason()
                }

                prompt.tool == "clock" -> {
                    val owner = mount()
                    val host = checkNotNull(owner.present())
                    val row = prompt.options.first { !it.tried }
                    dispatch(Input.Choose(index, row.index)) { host.choose(row.index) }
                }

                prompt.present == Presentation.PROOF -> {
                    prove()
                }

                else -> {
                    val row = prompt.options.first { !it.tried }
                    if (searched && choice.options[row.index].flags.any { it.value == "WHY" }) secondChance = true
                    tap(Input.Choose(index, row.index))
                }
            }
        }

    private fun mount(): MountedTool =
        with(phone) {
            val owner = checkNotNull(MountedTool.open(session, time.scope) { _, accepted -> check(accepted) })
            owner.start()
            surfaces.add(owner)
            owner
        }

    private fun compare() =
        with(phone) {
            val other = route == Route.OTHER_SPOT
            val expected = choice.options[if (other) OTHER else FIRST].targets.single() as Target.Hotspot
            val places = pack.direction.values.flatMap { it.places() }
            val point = places.single { it.id == expected.region }.center
            val ring =
                CompareAnswer(expected.asset) { asset, at ->
                    places.singleOrNull { it.contains(at) }?.let { Target.Hotspot(asset, it.id) }
                }
            val host = checkNotNull(mount().present { it is Target.Hotspot && it.asset == expected.asset })
            val before = state.committedInputs
            ring.place(point, SharedTransform(ONE, ImagePoint(ZERO, ZERO)))
            check(before == state.committedInputs)
            dispatch(Input.Submit(index, expected)) {
                check(ring.confirm(checkNotNull(ring.ring), host::submit) { error("Region missed") })
            }
            compared = true
        }

    private fun reason() =
        with(phone) {
            check(compared && route != Route.OTHER_SPOT)
            val voice = route == Route.VOICE
            val target = choice.options[if (voice) OTHER else FIRST].targets.single() as Target.Message
            PhoneSearch(session, title).use { search ->
                val thread = target.thread
                val seq =
                    if (voice) {
                        val rows = state.view.items(OpContext.InThread(thread)).filterIsInstance<Item.Bubble>()
                        rows.single { (it.body as? Body.Media)?.kind == "voice" }.seq
                    } else {
                        search.query(target.fragment, thread = thread).single().seq
                    }
                var accepted = false
                dispatch(Input.Submit(index, thread, seq)) {
                    check(search.confirm(state, thread, seq, { error("Unrelated message") }) { accepted = it })
                }
                check(accepted)
            }
            searched = true
        }

    private fun prove() =
        with(phone) {
            val frame = state
            val held = runBlocking { session.selectors.pins.first() }.held
            val pins = pack.pins.filter { it.id in held }.map { ProofPin(it.id.value, it.title, "", it.description) }
            val target =
                choice.options
                    .first()
                    .targets
                    .filterIsInstance<Target.Pin>()
                    .firstOrNull { it.id in held } ?: error("No held proof at $index, held $held")
            val input = Input.Present(index, target.id)
            val picker =
                ProofPicker(pins, emptySet(), emptyList(), { frame === state }) { id ->
                    check(target.id.value == id)
                    session.playFrom(frame, input) { accepted, _ -> check(accepted) }
                }
            dispatch(input) { check(picker.choose(target.id.value)) }
        }

    private fun sign(number: Int) =
        with(phone) {
            val reader = NotebookReader(session, title.manifest)
            check(reader.badged(state))
            val app = title.manifest.apps.single { it.kind == "ledger" }
            session.intent(Intent.Focus(OpContext.InApp(app.id)))
            settle()
            val page = checkNotNull(reader.page(state))
            check(number == page.number && page.written == null)
            val answers =
                pack.pages[number]
                    .lines
                    .flatten()
                    .filterIsInstance<PagePart.Blank>()
            val words = answers.map { page.bank.indexOf(it.answer) }
            check(words.all { it in page.bank.indices })
            tap(Input.Fill(number, words))
            val committed = step.emits.filterIsInstance<Emit.PageCommitted>().single()
            check(committed.correct == words.size && committed.total == words.size)
            check(!reader.badged(state))
            signed = true
        }

    private fun tap(input: Input) =
        with(phone) {
            val frame = state
            dispatch(input) {
                session.playFrom(frame, input) { accepted, _ -> check(accepted) { "Rejected $input on $route" } }
            }
        }

    private fun dispatch(
        input: Input,
        action: () -> Unit,
    ) {
        phone.play(input, action)
        visited.addAll(phone.step.visited)
        inputs.add(input)
    }

    private fun checkEnd() =
        with(phone) {
            verify()
            check(state.status == SessionStatus.EPISODE_ENDED && state.view.ended && state.interaction == null)
            check(surfaces.all { it.refresh() == null && it.prompt == ToolPrompt.CLOSED })
            check(signed && compared)
            check(searched == (route != Route.OTHER_SPOT))
            check(secondChance == (route == Route.VOICE))
            val alternate =
                pack.ops.indexOfLast { op ->
                    op is Op.JumpUnless && op.expr.toString() == "-WHY"
                }
            check(alternate in visited && (alternate.inc() in visited) == (route == Route.OTHER_SPOT))
            val last = step.emits.filterIsInstance<Emit.Locked>().single { it.endsEpisode }
            check(last.text == (pack.ops.last() as Op.Lock).text)
            val result = checkNotNull(step.world.result)
            val id = title.manifest.id.value
            val golden = Fixtures.read("titles/_fixtures/golden/$id/$id-first-right.tsv")
            val right =
                golden
                    .lineSequence()
                    .drop(1)
                    .first()
                    .substringAfterLast('\t')
                    .split(' ')
                    .toSet()
            val omitted = if (route == Route.OTHER_SPOT) setOf("RIG", "WHY", "SCREW") else emptySet()
            check(result.flags.map { it.value }.toSet() == right - omitted)
            check(
                result.carry.inventory.pins.keys
                    .map { it.value }
                    .toSet() == setOf("P01", "P02", "P03", "P04", "P05", "P06"),
            )
            val cards =
                pack.ops
                    .filterIsInstance<Op.Sys>()
                    .map { it.event }
                    .filter { it.kind == "card" }
            val expected = cards.map { CardKey(CardId(it.fields.getValue("series")), it.fields.getValue("n").toInt()) }
            check(expected.isNotEmpty() && result.carry.cards == expected.toSet())
            check(inputs.size == state.committedInputs)
            val counts = inputs.groupingBy { it.javaClass.simpleName }.eachCount()
            System.out.println("Episode 1 $route $counts")
        }

    private companion object {
        const val LIMIT = 256
        const val FIRST = 0
        const val OTHER = 1
        const val ONE = 1f
        const val ZERO = 0f
    }
}
