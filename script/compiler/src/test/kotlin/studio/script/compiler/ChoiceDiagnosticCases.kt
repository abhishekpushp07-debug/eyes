package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.ContextResolver
import studio.script.compiler.resolve.FlagRegistry
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.Effects
import studio.script.compiler.sem.ProofAnchor
import kotlin.test.assertNotNull

internal fun choiceDiagnosticCases(): Map<ProblemCode, DiagnosticFixture> =
    mapOf(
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
