package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.Lowering
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.resolve.ResolveEpisodes
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.Effects
import studio.script.compiler.sem.ProofAnchor
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal fun choiceDiagnosticCases(): Map<ProblemCode, DiagnosticFixture> =
    mapOf(
        ProblemCode.SEMANTIC_CHOICE_NO_RIGHT to
            DiagnosticFixture(
                ::retryCase,
                "The question repeats until correct. Give it at least one right answer.",
            ),
        ProblemCode.SEMANTIC_PROOF_ANCHOR_MISSING to
            DiagnosticFixture(
                { file ->
                    val source = AstFixture.load("titles/_fixtures/mini").source
                    val episode =
                        assertNotNull(AstFixture.parse(diagnosticSource(file)).getOrNull())
                    val contexts = ContextResolver.resolve(episode, source.manifest, source.cast).value
                    ProofAnchor.resolve(episode, contexts, Beats(source.manifest, source.cast)).problemsOrEmpty()
                },
                "The proof has no target. Place its message before the prompt in the same thread.",
            ),
        ProblemCode.SEMANTIC_PARTIAL_HAS_FLAG to
            DiagnosticFixture(
                { file ->
                    val episode = assertNotNull(AstFixture.parse(diagnosticSource(file)).getOrNull())
                    val option =
                        episode.items
                            .filterIsInstance<Item.Choice>()
                            .single()
                            .options
                            .single()
                    val registry = FlagRegistry.build(listOf(episode), emptyList())
                    Effects.extract(option, registry).problemsOrEmpty()
                },
                "Remove story flags from a near miss that allows another try.",
            ),
    )

private fun retryCase(file: Path): List<Problem> {
    val source = storySource("_fixtures/mini")
    val title = source.manifest
    val tree = storyTree(source)
    val parsed = AstFixture.parse(diagnosticSource(file), file.toString(), title.vocab)
    val ast = assertNotNull(parsed.getOrNull())
    val episode = tree.episodes.first().copy(ast = ast)
    val resolved = ResolveEpisodes.resolve(listOf(ast), title, source.cast)
    val fixture = tree.copy(episodes = listOf(episode), resolved = resolved)
    val problems = Lowering.lower(source, fixture, episode).problemsOrEmpty()
    assertEquals(Severity.ERROR, problems.single().severity)
    return problems
}
