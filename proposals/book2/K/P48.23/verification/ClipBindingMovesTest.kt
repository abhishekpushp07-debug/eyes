package verification

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.engine.vm.accepts
import studio.engine.vm.acceptsRegionAt
import studio.kernel.AssetId
import studio.script.compiler.bind.TimeBinding
import studio.script.compiler.bind.TimeForm
import studio.script.compiler.bind.TimeOption
import studio.script.compiler.bind.bindStripTimes
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.sim.moves.ClipMoves

// Compiler and VM predicates meet only here. The synthetic graph has three successive choices.
class ClipBindingMovesTest {
    private val id = AssetId("sample")
    private val a = RegionId("a")
    private val b = RegionId("b")
    private fun visible(frame: Int) = if (frame >= 50) listOf(a, b) else emptyList()
    private val forms = listOf(
        listOf("8", "9.1", "15").map { TimeForm.At(it, "0.5") },
        listOf("5", "6.1", "15").map { TimeForm.During("3", it, "0.5") },
        listOf(TimeForm.Region(a, "3", "5"), TimeForm.Region(a, "5.1", "8"), TimeForm.Region(b, "9", "14")),
    )

    @Test fun threeLegalMissesIncludeAnInteriorEnd() {
        val forms = listOf(TimeForm.During("2", "4", "2"))
        val bound = bindStripTimes(id, 5, 1, forms) { _, _ -> false } as TimeBinding.Bound
        val option = bound.options.single() as TimeOption.During
        val misses = setOf(Stretch(id, 0, 0), Stretch(id, 0, 1), Stretch(id, 1, 1))
        repeat(16) { seed ->
            val moves = ClipMoves.plan(listOf(option.target), 5, seed) {
                if (option.target.accepts(it, option.within, 5)) 0 else null
            }
            assertEquals(misses, checkNotNull(moves) { "Incomplete coverage at seed $seed" }.drop(1).toSet())
        }
    }

    @Test fun stripBindingsAndPredicatesAgreeForEverySyntheticTransition() {
        val fps = 25
        val count = 20 * fps
        val choices = forms.map { group ->
            val bound = bindStripTimes(id, count, fps, group) { region, frame -> region in visible(frame) }
            (bound as TimeBinding.Bound).options
        }
        // A miss leaves the current choice open. Different option histories remain distinct.
        val pending = ArrayDeque<List<Int>>()
        pending.add(emptyList())
        var terminals = 0
        var misses = 0
        while (pending.isNotEmpty()) {
            val path = pending.removeFirst()
            if (path.size == choices.size) {
                terminals++
                continue
            }
            val options = choices[path.size]
            val witnesses = options.map {
                when (it) {
                    is TimeOption.At -> it.target
                    is TimeOption.During -> it.target
                    is TimeOption.Region -> RegionAt(it.clip, it.span.first, it.id)
                }
            }
            fun resolve(move: Target): Int? {
                val hits = options.indices.filter { i ->
                    when (val option = options[i]) {
                        is TimeOption.At -> option.target.accepts(move, option.within, count)
                        is TimeOption.During -> option.target.accepts(move, option.within, count)
                        is TimeOption.Region -> acceptsRegionAt(option.clip, option.id, option.span, move, count)
                    }
                }
                check(hits.size <= 1)
                return hits.singleOrNull()
            }
            val moves = checkNotNull(ClipMoves.plan(witnesses, count, path.hashCode(), ::visible, ::resolve))
            assertEquals(6, moves.distinct().size)
            assertEquals(options.indices.toList(), moves.mapNotNull(::resolve))
            assertTrue(moves.takeLast(3).all { resolve(it) == null })
            for (move in moves) {
                val hit = resolve(move)
                if (hit == null) misses++ else pending.add(path + hit)
            }
        }
        assertEquals(27, terminals)
        assertEquals(39, misses)
    }
}
