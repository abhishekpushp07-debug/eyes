package studio.script.compiler

import studio.kernel.FlagId
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BranchesTest {
    @Test
    fun executesTheThreeConsecutiveBranchesUnderEightFlagCombinations() {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/tareekh")).getOrNull())
        val tree = SeasonAssembler.assemble(source, source.manifest.seasons.single())
        val value = assertNotNull(Lowering.lower(source, tree, tree.episodes.first()).getOrNull())
        val ops = value.pack.ops
        val guarded = ops.indices.filter { value.sources.refs[it].line in FIRST..LAST && ops[it] is Op.JumpUnless }
        assertEquals(listOf("RIG", "WHY", "RIG-WHY"), guarded.map { (ops[it] as Op.JumpUnless).expr.toString() })
        for (rig in listOf(false, true)) {
            for (why in listOf(false, true)) {
                for (extra in listOf(false, true)) {
                    val flags =
                        buildSet {
                            if (rig) add(FlagId("RIG"))
                            if (why) add(FlagId("WHY"))
                            if (extra) add(FlagId("EXTRA"))
                        }
                    val seen =
                        guarded.map { start ->
                            val jump = ops[start] as Op.JumpUnless
                            val next = if (jump.expr.holds(flags)) start.inc() else jump.to
                            assertTrue(next in ops.indices)
                            next < jump.to
                        }
                    assertEquals(listOf(rig, why, rig && !why), seen)
                }
            }
        }
    }

    private companion object {
        const val FIRST = 229
        const val LAST = 255
    }
}
