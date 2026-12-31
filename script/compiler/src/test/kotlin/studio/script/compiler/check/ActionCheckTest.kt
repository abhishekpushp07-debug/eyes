package studio.script.compiler.check

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Outcome
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.emit.Emitter
import studio.script.compiler.storySource
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Five actions: the first names nothing, the second a conversation, the third only typed words, the fourth an old conversation.
 * The last one names that for the right answer, and one that opens for the wrong one.
 */
@Suppress("MagicNumber") // Lines of the binding file.
internal class ActionCheckTest {
    @get:Rule
    val out = TemporaryFolder()

    private fun compiled(release: Boolean) =
        Emitter.emit(
            storySource("_fixtures/bad-action/broken"),
            out.newFolder().toPath(),
            CompileOptions(release = release),
        )

    private fun Outcome<*>.said() =
        problemsOrEmpty()
            .filter { it.message.startsWith("Nobody can answer this action") }
            .map { Triple(it.severity, it.ref?.file?.substringAfterLast('/'), it.ref?.line) }
            .sortedBy { it.third }

    @Test
    fun aDraftIsWarnedOfAnActionThatNamesNothingToTouch() {
        val draft = compiled(release = false)
        assertEquals(listOf(2, 15, 26, 34).map { Triple(Severity.WARNING, "e1.bind.toml", it) }, draft.said())
        assertEquals(emptyList(), draft.problemsOrEmpty().filter { it.severity == Severity.ERROR })
    }

    @Test
    fun aReleaseIsRefusedForItAndSaysSoOnce() {
        val release = compiled(release = true)
        assertEquals(listOf(2, 15, 26, 34).map { Triple(Severity.ERROR, "e1.bind.toml", it) }, release.said())
        assertEquals(release.said().size, release.problemsOrEmpty().count { it.severity == Severity.ERROR })
    }
}
