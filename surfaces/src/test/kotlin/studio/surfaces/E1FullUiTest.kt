package studio.surfaces

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.NotebookReader
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.CardKey
import studio.kernel.CardId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.surfaces.tool.MountedTool
import studio.surfaces.tool.ToolPrompt
import studio.testkit.Fixtures

/** ToolSession runs the VM twin independently and compares each published hash and committed-input count. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class E1FullUiTest {
    @Test
    fun consoleAndReason() = runRoute(Route.RIGHT)

    @Test
    fun otherSpotSkipsReason() = runRoute(Route.OTHER_SPOT)

    @Test
    fun voiceNoteThenConversation() = runRoute(Route.VOICE)

    private fun runRoute(route: Route) {
        ToolSession().use { phone ->
            EpisodeChat(phone).use { chat -> EpisodeRoute(phone, route, chat).finish() }
        }
    }
}

private enum class Route { RIGHT, OTHER_SPOT, VOICE }

private class EpisodeRoute(
    private val phone: ToolSession,
    private val route: Route,
    private val chat: EpisodeChat,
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
                    dispatch(Input.PinIt(pin)) { chat.save(pin) }
                    return@repeat
                }
                val prompt = state.interaction
                if (prompt?.present == Presentation.ACTION) {
                    val route = prompt.actTargets.filterIsInstance<Target.Thread>().single()
                    dispatch(Input.Act(route)) { chat.openDirect(route.id) }
                    return@repeat
                }
                if (advance()) return@with
            }
            error("Episode did not end")
        }

    private fun advance(): Boolean {
        when (val block = phone.step.block) {
            Block.NeedsSend -> {
                dispatch(Input.Send, chat::send)
            }

            is Block.NeedsPage -> {
                sign(block.page)
            }

            is Block.NeedsChoice -> {
                decide()
            }

            Block.Ended -> {
                checkEnd()
                return true
            }

            else -> {
                error("Unexpected route boundary $block")
            }
        }
        return false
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
                    dispatch(Input.Choose(index, row.index)) { chooseClock(host, row.label) }
                }

                prompt.present == Presentation.PROOF -> {
                    prove()
                }

                else -> {
                    val row = prompt.options.first { !it.tried }
                    if (searched && choice.options[row.index].flags.any { it.value == "WHY" }) secondChance = true
                    dispatch(Input.Choose(index, row.index)) {
                        if (prompt.present == Presentation.REPLY) {
                            chat.reply(row.label)
                        } else {
                            EpisodeChoices(phone, prompt).pick(row.label)
                        }
                    }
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
            val host = checkNotNull(mount().present { it is Target.Hotspot })
            dispatch(Input.Submit(index, expected)) { ring(host, expected.region) }
            compared = true
        }

    private fun reason() {
        check(compared && route != Route.OTHER_SPOT)
        val search = MountedReason(phone, ::dispatch)
        if (route == Route.VOICE) search.voice() else search.text()
        searched = true
    }

    private fun prove() =
        with(phone) {
            val held = runBlocking { session.selectors.pins.first() }.held
            val target =
                choice.options
                    .first()
                    .targets
                    .filterIsInstance<Target.Pin>()
                    .firstOrNull { it.id in held } ?: error("No held proof at $index, held $held")
            val input = Input.Present(index, target.id)
            presentProof(target.id) { choose -> dispatch(input, choose) }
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
            val written = answers.map { it.answer }
            ledgerEntry(app.id, written) { sign ->
                check(state.viewState.draft?.words == written)
                dispatch(Input.Fill(number, words), sign)
            }
            // The next conversation can already own focus when the publication arrives.
            check(state.viewState.draft == null)
            val committed = step.emits.filterIsInstance<Emit.PageCommitted>().single()
            check(committed.page == number && committed.correct == words.size && committed.total == words.size)
            check(!reader.badged(state))
            signed = true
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
            checkAwards()
            check(inputs.size == state.committedInputs)
            val counts = inputs.groupingBy { it.javaClass.simpleName }.eachCount()
            check(counts == route.expectedInputs())
            val hash = WorldHash.of(step.world)
            check(hash == session.debugHash()) { "Hash mismatch for $route after $counts" }
            System.out.appendLine("E1 route=$route worldHash=$hash inputs=$counts")
        }

    private fun checkAwards() =
        with(phone) {
            val result = checkNotNull(step.world.result)
            val id = title.manifest.id.value
            val golden = Fixtures.read("titles/_fixtures/golden/$id/$id-first-right.tsv")
            val right =
                golden
                    .lineSequence()
                    .drop(HEADER_LINES)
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
        }

    private companion object {
        const val HEADER_LINES = 1
        const val LIMIT = 256
        const val FIRST = 0
        const val OTHER = 1
    }
}

private fun Route.expectedInputs(): Map<String, Int> =
    mapOf(
        "Send" to if (this == Route.OTHER_SPOT) SENDS.dec() else SENDS,
        "Choose" to if (this == Route.VOICE) CHOICES.inc() else CHOICES,
        "Present" to if (this == Route.OTHER_SPOT) PROOFS.dec() else PROOFS,
        "Act" to ONCE,
        "PinIt" to ONCE,
        "Fill" to ONCE,
        "Submit" to if (this == Route.OTHER_SPOT) ONCE else ONCE.inc(),
    )

private const val SENDS = 17
private const val CHOICES = 11
private const val PROOFS = 3
private const val ONCE = 1
