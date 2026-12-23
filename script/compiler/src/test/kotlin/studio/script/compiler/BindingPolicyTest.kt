package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.Binder
import studio.script.compiler.check.TitleRules
import studio.script.compiler.report.Coverage
import studio.script.model.ir.Body
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class BindingPolicyTest {
    @Test
    fun comparedPhotosMustMatchEvenIfOnlyOneIsTappable() {
        val text =
            """[[choice]]
            |at='COMPARE'
            |present='tool'
            |tool='compare'
            |compare=['before','after']
            |[[art]]
            |at='message(rhea-dmello,16.05,"[photo]")'
            |assets=['before']
            |aspect='4:3'
            |[[art]]
            |at='message(advait-kulkarni,19.31,"[photo]")'
            |assets=['after']
            |aspect='8:6'
            """.trimMargin()
        val tree = firstAnchors.tree

        fun bind(source: String) = Binder.apply(tree, mapOf(firstAnchors.episode.number to bindingFile(source)))
        assertEquals(tree.problems, bind(text).problems)
        val mismatch = bind(text.replace("8:6", "16:9"))
        assertEquals(ProblemCode.BIND_INVALID, mismatch.problems.last().code)
    }

    @Test
    fun onlyANamedMinimumCanFailAnUnboundEpisode() {
        val source = storySource()
        val tree = storyTree(source)
        val bound = Binder.bind(source, tree)
        val path = Files.createTempFile("rules", ".toml")
        try {
            Files.writeString(
                path,
                """[[rules]]
                |type="min-coverage"
                |episode=1
                |metric="targets"
                |minimum=100
                """.trimMargin(),
            )
            val rules = assertNotNull(TitleRules.read(path).getOrNull())
            assertFalse(rules.check(tree, source.manifest, emptyMap()).single().passed)
            assertTrue(rules.check(bound, source.manifest, emptyMap()).single().passed)
            assertEquals(FULL, Coverage.measure(bound).first().targets)
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test
    fun realBindingsReachTheCompiledRuntime() {
        val source = storySource()
        val bound = Binder.bind(source, storyTree(source))
        val pack = storyPacks(source, bound).first()
        val optional = pack.interactions.single { it.resolve == Resolution.OPTIONAL }
        assertNotNull(optional.closesAt)
        assertTrue(pack.ops.filterIsInstance<Op.Grant>().any { it.mode == GrantMode.MANUAL })
        val media = pack.ops.filterIsInstance<Op.Say>().mapNotNull { it.body as? Body.Media }
        assertTrue(media.any { it.assets.isNotEmpty() })
        assertTrue(pack.direction.keys.any { it.startsWith("stage.") })
        assertTrue(pack.direction.keys.any { it.startsWith("info.") })
    }

    @Test
    fun partialBindingsStillReportAllUnboundToolOptions() {
        val tree = firstAnchors.tree
        val file =
            bindingFile(
                """[[choice]]
            |at="TALAASH"
            |present="tool"
            |[[choice.option]]
            |at="Vendor"
            |targets=['text("search")']
                """.trimMargin(),
            )
        val bound = Binder.apply(tree, mapOf(firstAnchors.episode.number to file))
        val row = Coverage.measure(bound).first()
        assertTrue(row.targets in MIN_PARTIAL..MAX_PARTIAL)
        val report = Coverage.markdown(bound)
        assertTrue("line 220 (target)" in report)
    }

    @Test
    fun invalidValueTypesStopAtTheInputBoundary() {
        val path = Files.createTempFile("e1", ".bind.toml")
        try {
            Files.writeString(path, "[[choice]]\nat='TALAASH'\nhints=true")
            val result =
                studio.script.compiler.bind.BindingFile
                    .read(path)
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        } finally {
            Files.deleteIfExists(path)
        }
    }

    private companion object {
        const val FULL = 100
        const val MIN_PARTIAL = 1
        const val MAX_PARTIAL = 99
    }
}
