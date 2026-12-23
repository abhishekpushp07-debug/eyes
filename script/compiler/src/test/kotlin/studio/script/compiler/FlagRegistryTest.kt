package studio.script.compiler

import studio.kernel.FlagId
import studio.kernel.ProblemCode
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.MeterDelta
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class FlagRegistryTest {
    @Test
    fun metersAreNotStoryFlagsAndUnusedFlagsAreInformational() {
        val input = AstFixture.load()
        val meters = input.source.manifest.meters
        val registry = FlagRegistry.build(input.episodes, meters)
        assertTrue(registry.problems.isEmpty(), registry.problems.toString())
        assertEquals(FLAGS, registry.flags.size)
        val meter = meters.single()
        val expected = mapOf("M+" to MeterDelta(meter.id, UP), "M-" to MeterDelta(meter.id, DOWN))
        assertEquals(expected, registry.meters)
        assertEquals(UNUSED, registry.unused.size)
        assertEquals(registry.flags.keys - registry.uses.keys, registry.unused)
        val unused = registry.unused.map { it.value }.sorted()
        Logger.getLogger(javaClass.name).info("Flags set but unused: " + unused.joinToString())
    }

    @Test
    fun anAssignmentInAFutureEpisodeCannotSatisfyAnEarlierCondition() {
        val script = "= EP 1 | First | 1 Jan 2028 | Test\n% IF NOPE | Case\n% END"
        val branch = assertNotNull(AstFixture.parse(script, "one.story").getOrNull())
        val next = "= EP 2 | Second | 2 Jan 2028 | Test\n? Set\n- [ok] Later => {NOPE}"
        val choice = assertNotNull(AstFixture.parse(next, "two.story").getOrNull())
        val registry = FlagRegistry.build(listOf(choice, branch), emptyList())
        val never = registry.problems.single()
        assertEquals(ProblemCode.SEMANTIC_FLAG_NEVER_SET, never.code)
        assertEquals("one.story", never.ref?.file)
        val location = registry.flags.getValue(FlagId("NOPE")).single()
        assertEquals("two.story", location.ref.file)
        assertEquals(OPTION_LINE, location.ref.line)
    }

    @Test
    fun aSignIsValidOnlyForAnExplicitMeter() {
        val script = "= EP 1 | First | 1 Jan 2028 | Test\n? Set\n- [ok] Test => {X+}"
        val episode = assertNotNull(AstFixture.parse(script).getOrNull())
        val registry = FlagRegistry.build(listOf(episode), emptyList())
        assertEquals(ProblemCode.ID_INVALID, registry.problems.single().code)
        assertTrue(registry.flags.isEmpty())
    }

    private companion object {
        const val FLAGS = 69
        const val UNUSED = 31
        const val UP = 1
        const val DOWN = -1
        const val OPTION_LINE = 3
    }
}
