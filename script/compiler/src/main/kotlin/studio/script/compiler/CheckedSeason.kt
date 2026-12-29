package studio.script.compiler

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.callProblems
import studio.script.compiler.lower.IrVerifier
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.CheckReport
import studio.script.compiler.resolve.CallResolver
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.SeasonDef
import studio.script.model.ir.SeedHistory
import java.nio.file.Path

public data class CheckedSeason(
    val tree: SeasonTree,
    val episodes: List<LoweredEpisode>,
    val report: CheckReport,
    val problems: List<Problem>,
)

public fun checkSeason(
    source: TitleSource,
    season: SeasonDef,
    strict: Boolean = false,
    authorRules: Path? = null,
): CheckedSeason {
    val tree = bindSeason(source, season, strict)
    return checkBoundSeason(source, tree, SeedBinding.compileTitle(source, listOf(tree)), authorRules)
}

internal fun bindSeason(
    source: TitleSource,
    season: SeasonDef,
    strict: Boolean,
): SeasonTree =
    studio.script.compiler.bind.Binder
        .bind(source, SeasonAssembler.assemble(source, season, strict))

internal fun checkBoundSeason(
    source: TitleSource,
    tree: SeasonTree,
    history: Outcome<SeedHistory>,
    authorRules: Path? = null,
): CheckedSeason {
    val problems = tree.problems.toMutableList()
    problems.addAll(CallResolver.check(tree, source.manifest, source.cast))
    val episodes = verifyEpisodes(source, tree, problems, history)
    val report = CheckReport.run(source, tree, authorRules)
    problems.addAll(report.problems)
    return CheckedSeason(tree, episodes, report, problems.distinct())
}

internal fun verifyEpisodes(
    source: TitleSource,
    tree: SeasonTree,
    problems: MutableList<Problem>,
    history: Outcome<SeedHistory> = SeedBinding.compileTitle(source, listOf(tree)),
): List<LoweredEpisode> {
    problems.addAll(history.problemsOrEmpty())
    return tree.episodes.filter { it.ast != null }.mapNotNull { episode ->
        val result = Lowering.lower(source, tree, episode, history.getOrNull())
        problems.addAll(result.problemsOrEmpty())
        val lowered = result.getOrNull() ?: return@mapNotNull null
        problems.addAll(IrVerifier.verify(lowered.pack, source.cast))
        problems.addAll(lowered.callProblems(source, episode.bindings.overrides))
        lowered
    }
}
