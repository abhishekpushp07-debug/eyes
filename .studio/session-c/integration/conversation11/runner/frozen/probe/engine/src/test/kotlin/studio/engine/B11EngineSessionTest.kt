package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.TitleSession
import studio.engine.director.RevealedWorld
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.pack.PackCodec
import studio.sim.LiveSession
import studio.sim.PolicyId
import studio.sim.Stop
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

class B11EngineSessionTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second
    private val directory = File("build/reports/chat11")
    private val sources = "script/compiler/build/fixtures/engine-level-zero"
    private val raw = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$sources/e1.pack")).getOrNull())
    private val lines = Fixtures.read("$sources/source.tsv").lineSequence().filter { it.isNotBlank() }
        .map { it.split('\t') }.filter { it.first().toInt() == 1 }.groupBy({it[1]}, {it[2].toInt()})

    @Test
    fun realDirectorPoliciesReachTheEndAndReplay() {
        directory.mkdirs()
        val policies = listOf(PolicyId.FIRST_RIGHT, PolicyId.WRONG_FIRST, PolicyId.RANDOM, PolicyId.CAUTIOUS)
        File(directory, "policies.tsv").printWriter().use { out ->
            val kinds = (93..99).map { line ->
                val indexes = lines.entries.filter { it.key.startsWith("op:") && line in it.value }
                val types = indexes.map { pack.ops[it.key.substringAfter(":").toInt()]::class.simpleName }
                "$line ${types.joinToString()}"
            }
            File(directory, "boundaries.txt").writeText(kinds.joinToString("\n"))
            for (policy in policies) out.println(checkSession(policy, 0L))
            for (seed in 1L until 100L) {
                val report = checkSession(PolicyId.RANDOM, seed)
                out.println(report)
                if (report.split('\t')[3].toInt() >= 40) break
            }
        }
    }

    private fun checkSession(policy: PolicyId, seed: Long): String {
        val simulation = VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
        return simulation.use { run ->
            val session = run.director
            val frameTypes = linkedSetOf<String>()
            val result = LiveSession(session, title, pack) { elapsed ->
                run.advance(elapsed)
                val frame = session.state.value
                val focus = frame.director.focus as? OpContext.InThread
                if (seed == 4L && focus != null && SessionDigest.accepted(session) <= 13) {
                    val items = frame.view.items(focus).takeLast(3).joinToString(",") {
                        if (it is Item.Bubble) it.body.javaClass.simpleName else it.javaClass.simpleName
                    }
                    val selector = when {
                        frame.director.ready != null -> "ready"
                        frame.director.composing != null -> "composing"
                        else -> frame.interaction?.present?.name ?: "none"
                    }
                    frameTypes.add(listOf(SessionDigest.accepted(session),frame.view.revealed,frame.director.mode,selector,
                        frame.storyClock != null,items).joinToString("\t"))
                }
            }.run(policy.create(), Rng(seed))
            if (frameTypes.isNotEmpty()) File(directory,"shapes.txt").writeText(frameTypes.joinToString("\n"))
            check(result.stop == Stop.ENDED)
            val baseline = Replayer.replay(pack, World.start(title, pack), session.journal)
            check(baseline is ReplayResult.Finished)
            check(WorldHash.of(baseline.step.world) == SessionDigest.current(session))
            val key = if (seed == 0L) policy.id else "${policy.id}-$seed"
            val reached = compareBoundaries(key, session)
            listOf(key, result.actions, result.virtualMs, SessionDigest.accepted(session), reached).joinToString("\t")
        }
    }

    private fun compareBoundaries(key: String, session: TitleSession): Int {
        var current = Vm.run(pack, World.start(title, pack))
        var shadow = Vm.run(raw, World.start(title, raw))
        var at = 0
        var target = -1
        val surfaces = mutableListOf<String>()
        File(directory, key + ".tsv").printWriter().use { report ->
            for ((index, input) in session.journal.inputs.withIndex()) {
                val before = current.world
                val public = RevealedWorld(before, before.seq, pack)
                val prompt = public.interaction
                val declared = prompt?.index?.let { pack.interactions[it].options.flatMap { row -> row.targets } }.orEmpty()
                val chosenType = (input as? Input.Submit)?.target?.javaClass?.simpleName
                val kinds = declared.map { it.javaClass.simpleName }.distinct().joinToString(",")
                surfaces.add(listOf(index + 1, input.javaClass.simpleName, prompt?.present, prompt?.options?.size,
                    prompt?.actTargets?.size, chosenType, kinds, public.offers.size).joinToString(" "))
                current = checkNotNull(Vm.apply(pack, current.world, input).getOrNull())
                shadow = checkNotNull(Vm.apply(raw, shadow.world, input).getOrNull())
                check(current.visited == shadow.visited)
                val keys = shadow.visited.map { "op:$it" }.toMutableList()
                if (input is Input.Choose) keys.add("option:${input.interaction}:${input.option}")
                val seen = keys.flatMap { lines[it].orEmpty() }
                if (97 in seen && target < 0) {
                    target = index + 1
                    val address = current.visited.single { 97 in lines["op:$it"].orEmpty() }
                    val exact = exchangeBoundary(pack, before, input, current, address)
                    val adjacent = WorldHash.of(current.world)
                    File(directory, "$key.exchange").writeText("$target\t$exact\t$adjacent\t$address\n")
                }
                at = maxOf(at, seen.maxOrNull() ?: 0)
                report.println(listOf(index + 1, WorldHash.of(current.world), at, current.world.seq).joinToString("\t"))
            }
        }
        check(SessionDigest.current(session) == WorldHash.of(current.world))
        File(directory, "$key.surfaces").writeText(surfaces.joinToString("\n"))
        check(target > 0)
        return target
    }
}
