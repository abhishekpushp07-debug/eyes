package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.lower.Endings
import studio.script.compiler.sem.EventGrammar
import java.nio.file.Path
import kotlin.test.assertNotNull

internal fun cardDiagnosticCases(): Map<ProblemCode, DiagnosticFixture> =
    mapOf(
        ProblemCode.SEMANTIC_CARD_DUPLICATE to
            DiagnosticFixture(::cardCase, "A card number repeats in its series. Give each card a unique number."),
        ProblemCode.SEMANTIC_CARD_GAP to
            DiagnosticFixture(::cardCase, "A card number is out of sequence. Count from one without gaps."),
        ProblemCode.SEMANTIC_EPISODE_NO_ENDING to
            DiagnosticFixture(::cardCase, "The episode has no closing notification. End it with a ! line."),
    )

private fun cardCase(file: Path): List<Problem> {
    val source = AstFixture.load("titles/_fixtures/mini").source
    val ast = assertNotNull(AstFixture.parse(diagnosticSource(file), file.toString()).getOrNull())
    return Endings.cards(listOf(ast), EventGrammar(source.manifest)) + Endings.ending(ast, file.toString())
}
