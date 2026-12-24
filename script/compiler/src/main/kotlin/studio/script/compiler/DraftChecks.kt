package studio.script.compiler

import studio.kernel.MeterId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.compiler.check.StructureChecks
import studio.script.compiler.check.proofs
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.ThreadResolver
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.MeterDef
import studio.script.model.SeasonDef
import studio.script.model.TitleManifest
import java.nio.file.Path

private const val VERSION = 1
private const val NEUTRAL = 0
private const val LIMIT = 1
private const val MIN_ANSWERS = 2

/** Resolve an in-memory season without consulting any title, bindings, rule files or assets. */
public fun checkDraft(
    episodes: List<SeasonEpisode>,
    contacts: List<Contact>,
): List<Problem> {
    val season = SeasonDef(SeasonId("draft"), "Draft", episodes.map { it.entry })
    // M+ and M- are meter controls in the writing notation, never flag names.
    val meter = MeterDef(MeterId("draft"), "M+", "M-", NEUTRAL, -LIMIT, LIMIT)
    val manifest =
        TitleManifest(TitleId("draft"), "Draft", VERSION, VERSION, seasons = listOf(season), meters = listOf(meter))
    val threads = ThreadResolver.resolve(episodes.mapNotNull { it.ast }, manifest, Cast(contacts))
    val cast = Cast(contacts, threads.threads.values)
    val source = TitleSource(Path.of(""), manifest, cast, emptyMap(), emptyList())
    val tree = SeasonAssembler.resolve(source, season, episodes, strict = false, pattern = null)
    val problems = tree.problems.toMutableList()
    verifyEpisodes(source, tree, problems)
    // Title hooks are editorial. Other structural failures already carry a precise diagnostic,
    // except for proof prompts with too few answers.
    for (rule in StructureChecks.check(tree)) {
        if (rule.passed || rule.id != "proof-options") continue
        val ast = episodes.find { it.number == rule.episode }?.ast ?: continue
        for (choice in ast.proofs(emptySet()).filter { it.options.size < MIN_ANSWERS }) {
            problems.add(
                Problem(ProblemCode.STORY_RULE_FAILED, rule.severity, "A proof needs two options.", choice.ref),
            )
        }
    }
    return problems.distinct()
}
