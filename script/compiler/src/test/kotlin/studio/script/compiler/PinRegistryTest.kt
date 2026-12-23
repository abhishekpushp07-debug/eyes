package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.script.compiler.resolve.PinRegistry
import studio.script.compiler.resolve.ResolveEpisodes
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class PinRegistryTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun allSeasonPinsAreDefinedInTimeAndDecoysAreInformationOnly() {
        val fixture = AstFixture.load()
        val source = fixture.source
        val placement = ResolveEpisodes.resolve(fixture.episodes, source.manifest, source.cast)
        val rules = assertNotNull(PinRegistry.pattern(source.titleDir.resolve("rules.toml")).getOrNull())
        val registry = PinRegistry.build(fixture.episodes.reversed(), placement.contexts, rules)
        val expected = (FIRST..LAST).map { PinId("P" + it.toString().padStart(WIDTH, '0')) }
        assertEquals(expected, registry.pins.keys.toList())
        assertTrue(registry.problems.isEmpty(), registry.problems.toString())
        val info =
            Fixtures
                .read("titles/_fixtures/golden/tareekh/check-output.txt")
                .lineSequence()
                .single { it.startsWith("INFO pins never the right answer") }
        val never = Regex("""P\d\d""").findAll(info).map { PinId(it.value) }.toSet()
        assertEquals(never, registry.neverRight)
        registry.pins.values.forEach { assertEquals(placement.contexts[it.pin.ref], it.context) }
    }

    @Test
    fun verifiesEachReferenceBeforeLaterDefinitionsAndKeepsTheFirstPin() {
        val script =
            """
            = EP 1 | First | 1 Jan 2028 | Test
            ? Show
            - [pin P40] See P41 => P42
            + P40 | First | Description
            + P40 | Second | Other
            """.trimIndent()
        val ast = assertNotNull(AstFixture.parse(script).getOrNull())
        val result = PinRegistry.build(listOf(ast), emptyMap())
        assertEquals(
            "First",
            result.pins
                .getValue(PinId("P40"))
                .pin.title,
        )
        assertEquals(REFERENCES, result.problems.count { it.code == ProblemCode.SEMANTIC_PIN_UNDEFINED })
        assertEquals(ProblemCode.SEMANTIC_PIN_DUPLICATE, result.problems.last().code)
    }

    @Test
    fun optionalRulesFileControlsTextualMentions() {
        val file = temp.root.resolve("rules.toml")
        val path = file.toPath()
        assertTrue(assertNotNull(PinRegistry.pattern(path).getOrNull()).matches("P40"))
        file.writeText("pinPattern = 'CLUE_[A-Z]+'")
        val pattern = assertNotNull(PinRegistry.pattern(path).getOrNull())
        val ast = assertNotNull(AstFixture.parse("= EP 1 | A | 1 Jan 2028 | T\n? Check\n- [ok] CLUE_X").getOrNull())
        assertEquals(
            ProblemCode.SEMANTIC_PIN_UNDEFINED,
            PinRegistry
                .build(listOf(ast), emptyMap(), pattern)
                .problems
                .single()
                .code,
        )
        file.writeText("pinPattern = '['")
        assertEquals(
            ProblemCode.SEMANTIC_PATTERN_INVALID,
            PinRegistry
                .pattern(path)
                .problemsOrEmpty()
                .single()
                .code,
        )
        file.writeText("pinPattern = false")
        assertEquals(
            ProblemCode.PARSE_VALUE_INVALID,
            PinRegistry
                .pattern(path)
                .problemsOrEmpty()
                .single()
                .code,
        )
    }

    private companion object {
        const val FIRST = 1
        const val LAST = 35
        const val WIDTH = 2
        const val REFERENCES = 3
    }
}
