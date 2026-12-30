package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.SoundTitle.Companion.BINDING
import studio.script.compiler.SoundTitle.Companion.SCRIPT
import studio.script.compiler.SoundTitle.Companion.season
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.check.SoundRules
import studio.script.compiler.read.TitleSource
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Binds the [SoundTitle] with one thing changed in it, and reads what is said against its recordings. */
@Suppress("MagicNumber")
internal open class SoundFaults {
    @get:Rule val temporary = TemporaryFolder()

    protected fun title(
        binding: String = BINDING,
        script: String = SCRIPT,
        breaks: List<Long> = listOf(6_400),
        voices: List<Triple<Int, Int, String>> = SoundTitle.VOICES,
    ) = SoundTitle(temporary.newFolder().toPath()).write(script, binding, breaks, voices)

    protected fun faults(
        script: String = SCRIPT,
        binding: String = BINDING,
        breaks: List<Long> = listOf(6_400),
        voices: List<Triple<Int, Int, String>> = SoundTitle.VOICES,
    ): List<Problem> = faults(title(binding, script, breaks, voices))

    protected fun faults(source: TitleSource): List<Problem> {
        val season = season(source, SeasonRules(emptyList(), emptyList()))
        val broken = season.problems.filter { it.code.name.startsWith("BIND_") }
        assertEquals(emptyList(), broken)
        return SoundRules.check(SeasonInput(source, season.tree, season.episodes))
    }

    protected fun refusals(source: TitleSource): List<String> =
        faults(source).filter { it.severity == Severity.ERROR }.map { it.message }

    /** One fault, in words of its own, at the line that holds [at]. */
    protected fun refused(
        words: String,
        at: String,
        binding: String = BINDING,
        script: String = SCRIPT,
    ) {
        val fault = faults(script, binding).single()
        assertEquals(ProblemCode.BIND_BENCH_INVALID, fault.code)
        assertContains(fault.message, words)
        val lines = binding.lines().drop(assertNotNull(fault.ref).line - 1)
        assertContains(if (lines.first().startsWith("[[")) lines[1] else lines.first(), at)
    }

    protected fun changed(
        old: String,
        new: String,
        text: String = BINDING,
    ): String = text.replaceFirst(old, new).also { check(it != text) { old } }

    protected fun mark(
        id: String,
        from: Double,
        to: Double,
        layer: String,
    ): String {
        val row = "[[bench.mark]]\nid = \"$id\"\nfrom = $from\nto = $to\nlayer = \"$layer\"\ntext = \"A knock\"\n\n"
        return changed("[[bench]]\nnote = \"stair\"", "$row[[bench]]\nnote = \"stair\"")
    }
}
