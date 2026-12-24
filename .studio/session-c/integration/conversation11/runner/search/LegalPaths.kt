package studio.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.sim.VmMoves

/** Search only commands derivable from a released interaction. An exposed id is a legal candidate
 * for this optimistic bound even when the corresponding surface lacks a player-facing display name. */
private class LegalPaths {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second
    private val route = mutableListOf<Input>()
    private var states = 0
    private var max = 0
    private var deepestBeforePage = 0
    private var shortestBeforePage = Int.MAX_VALUE
    private var pages = 0
    private var ended = 0
    private var other = 0
    private var publicOptions = 0
    private var offers = 0
    private var errors = 0
    private var found = false
    private var clipped = false

    suspend fun run() {
        val start = Vm.run(pack, World.start(title, pack))
        search(start)
        println("states=$states max=$max shortest_before_page=$shortestBeforePage longest_before_page=$deepestBeforePage")
        println("to_page=$pages ended=$ended other=$other offered_pin_states=$offers declined=$errors public_choices=$publicOptions")
        println("at_least_40=$found exhaustive=${!clipped && !found}")
    }

    private suspend fun search(step: Step) {
        if (states >= 350000) {
            clipped = true
            return
        }
        states++
        if (route.size > max) max = route.size
        if (route.size >= 40) {
            found = true
            val counts = route.groupingBy { it.javaClass.simpleName }.eachCount()
            println("candidate_inputs=${route.size} kinds=${counts.toSortedMap()}")
            return
        }
        when (step.block) {
            Block.Ended -> { ended++; return }
            Block.Faulted -> { other++; return }
            is Block.NeedsPage -> {
                pages++
                deepestBeforePage = maxOf(deepestBeforePage, route.size)
                shortestBeforePage = minOf(shortestBeforePage, route.size)
                return
            }
            else -> {}
        }
        val candidates = valid(step)
        if (candidates.isEmpty()) other++
        for (event in candidates) {
            val next = Vm.apply(pack,step.world,event).getOrNull()
            if (next == null) { errors++; continue }
            route.add(event)
            search(next)
            route.removeAt(route.lastIndex)
            if (found || clipped) return
        }
    }

    private suspend fun valid(step: Step): List<Input> {
        if (step.block == Block.NeedsSend) return listOf(Input.Send)
        val view = RevealedWorld(step.world, step.world.seq, pack)
        val result = mutableListOf<Input>()
        if (view.offers.isNotEmpty()) offers++
        view.offers.keys.sortedBy { it.value }.mapTo(result) { Input.PinIt(it) }
        val prompt = view.interaction ?: return result
        val index = prompt.index
        if (prompt.present == Presentation.PROOF) {
            val frame = SessionState(view, DirectorState(revealed = view.revealed), SessionStatus.PLAYING)
            val pins = Selectors(MutableStateFlow(frame)).pins.first()
            val allowed = VmMoves.valid(pack, step, Rng(0), title.manifest.vocab).map { it.input }.toSet()
            val held = pins.held.map { Input.Present(index, it) } + pins.saved.map { Input.Present(index, it) }
            result += held.filter { it in allowed }.distinct().sortedBy { it.pin.value }
        }
        if (prompt.dismissible) result.add(Input.Dismiss(index))
        for (option in prompt.options) if (!option.tried) {
            publicOptions++
            result.add(Input.Choose(index, option.index))
        }
        if (prompt.present == Presentation.TOOL || prompt.present == Presentation.ACTION) {
            for (target in prompt.actTargets) if (target !is Target.Pick) result.add(Input.Submit(index, target))
        }
        return result.distinct()
    }
}

fun main() = runBlocking { LegalPaths().run() }
