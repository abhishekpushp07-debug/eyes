package studio.script.compiler

import studio.kernel.Problem
import studio.script.compiler.lower.IrVerifier
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.CheckReport
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.SeasonDef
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
    val tree =
        studio.script.compiler.bind.Binder
            .bind(source, SeasonAssembler.assemble(source, season, strict))
    val problems = tree.problems.toMutableList()
    val episodes = verifyEpisodes(source, tree, problems)
    val report = CheckReport.run(source, tree, authorRules)
    problems.addAll(report.problems)
    return CheckedSeason(tree, episodes, report, problems.distinct())
}

internal fun verifyEpisodes(
    source: TitleSource,
    tree: SeasonTree,
    problems: MutableList<Problem>,
): List<LoweredEpisode> =
    tree.episodes.filter { it.ast != null }.mapNotNull { episode ->
        val result = Lowering.lower(source, tree, episode)
        problems.addAll(result.problemsOrEmpty())
        val lowered = result.getOrNull() ?: return@mapNotNull null
        problems.addAll(IrVerifier.verify(lowered.pack, source.cast))
        lowered
    }
