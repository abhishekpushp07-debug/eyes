package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ContactKind
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/** One question with its cases, and the line of its binding. */
private class CaseQuestion(
    val episode: LoweredEpisode,
    val place: Fact.Passed,
    val def: InteractionDef,
    val ref: SourceRef,
) {
    val cases: List<Case> =
        def.options.flatMapIndexed { index, option ->
            option.targets.mapNotNull { target ->
                target.grounds()?.let { Case(index, option, (target as? Target.Against)?.claim?.value, it) }
            }
        }
    val papers: Set<Target> = cases.flatMap { it.grounds.legs }.flatMap { it.items }.toSet()
}

/** What a case stands on, with or without the sentence it speaks for. */
private fun Target.grounds(): Grounds? = ((this as? Target.Against)?.target ?: this) as? Grounds

internal fun InteractionDef.isCase(): Boolean = options.flatMap { it.targets }.any { it.grounds() != null }

private class Case(
    val number: Int,
    val option: OptionDef,
    val sentence: String?,
    val grounds: Grounds,
) {
    val lacks: Boolean get() = grounds.lacking != null
    val right: Boolean get() = option.result == ChoiceResult.RIGHT
    val name: String get() = "\"${option.label}\""
}

/**
 * Whether a case is fair: it can be laid on every road that leads to it, no two options wait for the same papers, no
 * option waits for ever, and a case that takes anything is one that nobody judges yet.
 */
internal class CaseRules(
    private val season: SeasonTree,
    private val episodes: List<LoweredEpisode>,
    private val player: ContactId,
    files: FileDeclarations? = null,
) {
    private val sources = PaperSources(season, episodes, files)
    private val packs = episodes.map { it.pack }
    private val words = RoadWords(episodes)

    /** [sealed] holds the questions, by episode and number, whose replies are put away unread. */
    fun check(sealed: Set<Pair<Int, Int>> = emptySet()): List<Problem> =
        questions().flatMap { question ->
            val key = question.place.episode to (question.episode.pack.ops[question.place.op] as Op.Ask).interaction
            if (question.papers.size > TABLE) {
                val size = question.papers.size
                listOf(question.fault("This case names $size papers, and no more than $TABLE fit on the table."))
            } else {
                question.open(key in sealed) + question.shared() + question.unheld()
            }
        }

    private fun questions(): List<CaseQuestion> =
        episodes.flatMap { episode ->
            val tree = season.episodes.first { it.number == episode.pack.header.episode }
            episode.pack.ops.mapIndexedNotNull { pc, op ->
                val def =
                    (op as? Op.Ask)?.let { episode.pack.interactions[it.interaction] } ?: return@mapIndexedNotNull null
                val line = episode.sources.refs[pc]
                val ref =
                    tree.bindings.overrides.choices[line]
                        ?.block
                        ?.ref ?: line
                CaseQuestion(episode, Fact.Passed(tree.number, pc), def, ref).takeIf { it.cases.isNotEmpty() }
            }
        }

    private fun CaseQuestion.fault(text: String): Problem = invalid(ref, text, ProblemCode.BIND_CASE_INVALID)

    private fun CaseQuestion.open(sealed: Boolean): List<Problem> {
        val any = cases.firstOrNull { it.grounds.legs.isEmpty() }?.takeUnless { sealed } ?: return emptyList()
        val advice = "Write what the case stands on, or seal the question in book/case.toml."
        return listOf(fault("grounds(*) on ${any.name} takes anything, so nobody could be wrong. $advice"))
    }

    /** Every way to lay the named papers, with and without one that nobody named, is tried on every option. */
    private fun CaseQuestion.shared(): List<Problem> {
        val named = papers + STRANGER
        val hands = named.fold(listOf(emptyList<Target>())) { some, one -> some + some.map { it + one } }
        val sorted = hands.filter { it.isNotEmpty() }.sortedBy { it.size }
        return cases.groupBy { it.sentence }.values.flatMap { rivals -> rivals.flatMap { rival(it, rivals, sorted) } }
    }

    private fun CaseQuestion.rival(
        case: Case,
        rivals: List<Case>,
        hands: List<List<Target>>,
    ): List<Problem> {
        val above = rivals.filter { it.number < case.number }
        // What is right stands first, and the option for a missing ground takes what is left.
        for (other in above.filter { if (it.right) !case.lacks else case.right }) {
            val hand = hands.firstOrNull { case.grounds.takes(it) && other.grounds.takes(it) } ?: continue
            val laid = hand.joinToString(" with ", transform = Target::written)
            if (other.lacks) {
                return listOf(
                    fault("${other.name} takes $laid before ${case.name} can. Put ${case.name} above it."),
                )
            }
            val advice = "Give one of them a paper that the other does not take."
            return listOf(fault("${other.name} and ${case.name} are both met by $laid. $advice"))
        }
        val speaks = hands.any { hand -> case.grounds.takes(hand) && above.none { it.grounds.takes(hand) } }
        if (speaks) return emptyList()
        return listOf(fault("${case.name} can never come: whatever he lays for it, an option above it takes first."))
    }

    private fun CaseQuestion.unheld(): List<Problem> {
        val right = cases.filter { it.right && it.grounds.legs.isNotEmpty() }
        if (right.isEmpty()) return emptyList()
        val sources = papers.associateWith { this@CaseRules.sources.of(it, place) }
        val places = sources.values.filterNotNull().flatten()
        val flags = (places.map { it.guard } + episode.pack.guard(place.op)).flatMap { it?.flags.orEmpty() }
        val watched = places.map { it.fact } + flags.map(Fact::Flagged) + place
        return when (val roads = Roads.of(packs, watched, player)) {
            is Outcome.Ok -> {
                val all = roads.value.at(place)
                right.flatMap { case ->
                    case.grounds.legs.mapIndexedNotNull {
                        index,
                        leg,
                        ->
                        unheld(case, index, leg.missing(sources), all)
                    }
                }
            }

            is Outcome.Err -> {
                roads.problems.map { it.copy(severity = Severity.WARNING, ref = ref) }
            }
        }
    }

    /** For a road, the papers of this ground that he does not have there, or null when he has enough. */
    private fun SetOf.missing(sources: Map<Target, List<Source>?>): (Road) -> List<Target>? =
        { road ->
            val absent = items.filter { paper -> sources[paper]?.none { it.fact in road.facts } == true }
            absent.takeIf { items.size - it.size < enough }
        }

    private fun CaseQuestion.unheld(
        case: Case,
        index: Int,
        missing: (Road) -> List<Target>?,
        roads: List<Road>,
    ): Problem? {
        val bad = roads.filter { missing(it) != null }
        val road = bad.minByOrNull { it.turns.size } ?: return null
        val absent = checkNotNull(missing(road))
        val failing = absent.flatMap { from(it) }.flatMap { it.guard?.failing(road).orEmpty() }.distinct()
        val where =
            when {
                bad.size == roads.size -> "can never be held"
                failing.isEmpty() -> "cannot be held on every road"
                else -> "cannot be held on the road ${FlagExpr(failing)}"
            }
        val reasons = absent.joinToString("; ") { reason(it, road) }
        val example = if (bad.size == roads.size) "" else words.example(road)
        return fault("Ground ${index.inc()} of ${case.name} $where: $reasons.$example")
    }

    private fun CaseQuestion.reason(
        paper: Target,
        road: Road,
    ): String {
        val ways = from(paper)
        if (ways.isEmpty()) return "${paper.written()} never reaches him"
        val why =
            ways.joinToString(" or ") { way ->
                val line = words.place(way.place)
                when {
                    way.guard?.failing(road)?.isNotEmpty() == true -> "comes only on the road ${way.guard} ($line)"
                    way.place.isBehind(place) -> "comes after this question ($line)"
                    way.lies -> "is only offered, and the offer can pass ($line)"
                    else -> "is not certain ($line)"
                }
            }
        return "${paper.written()} $why"
    }

    private fun CaseQuestion.from(paper: Target): List<Source> = sources.of(paper, place).orEmpty()

    private companion object {
        const val TABLE = 8
        const val FIRST_LINE = 1

        /** Stands for any paper that no option of the question names. */
        val STRANGER = Target.Pick(-FIRST_LINE)
    }
}

/** The rules over a bound season. Without every episode no road can be told, and the missing one has its own problems. */
internal fun caseProblems(
    source: TitleSource,
    season: SeasonTree,
    episodes: List<LoweredEpisode>,
    sealed: Set<Pair<Int, Int>> = emptySet(),
): List<Problem> {
    val player =
        source.cast.contacts
            .singleOrNull { it.kind == ContactKind.ME }
            ?.id
    if (player == null || episodes.size != season.episodes.size) return emptyList()
    return CaseRules(season, episodes, player, source.fileDeclarations().getOrNull()).check(sealed)
}
