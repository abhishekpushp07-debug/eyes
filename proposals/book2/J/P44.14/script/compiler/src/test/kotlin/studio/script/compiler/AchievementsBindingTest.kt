package studio.script.compiler

import org.junit.Test
import studio.script.compiler.bind.AchievementsBinding
import studio.script.compiler.bind.AchievementsBinding.Result.Bound
import studio.script.compiler.bind.AchievementsBinding.Result.Error
import studio.script.compiler.bind.AchievementsBinding.Rule
import studio.script.model.Skill

class AchievementsBindingTest {
    private fun row(index: Int, rule: String) = mapOf(
        "id" to "a$index", "platformId" to "p$index", "hidden" to (index % 2 == 0),
        "nameKey" to "a$index.name", "descriptionKey" to "a$index.description", "rule" to rule,
    )

    private val rows = (1..6).map { row(it, "episode") + ("episode" to it.toLong()) } + listOf(
        row(7, "allPins") + ("episode" to 1L),
        row(8, "signedPage") + ("episode" to 1L),
        row(9, "firstUse") + ("skill" to "Search"),
        row(10, "season"),
    )
    private val first = setOf(Rule.Episode(1), Rule.AllPins(1), Rule.SignedPage(1), Rule.FirstUse(Skill.Search))
    private val evidence = mapOf(1 to first, 2 to first)

    private fun bind(
        tables: List<Map<String, Any?>> = rows,
        proof: Map<Int, Set<Rule>> = evidence,
        games: Boolean = true,
    ) = AchievementsBinding.bind(tables, games, 1..6, setOf(1, 2), proof)

    @Test
    fun syntheticTablesBindAllFiveKinds() {
        val awards = (bind() as Bound).achievements
        check(awards.size == 10 && awards.last().hidden && awards.last().rule == Rule.Season)
        check(awards[8].rule == Rule.FirstUse(Skill.Search))
        check(bind(rows.take(9)) == Error.ACH_TOO_FEW)
        check(bind(emptyList(), emptyMap(), games = false) == Bound(emptyList()))
    }

    @Test
    fun onlyMilestonesCommonToEveryEnumeratedRouteCount() {
        check(bind(proof = emptyMap()) == Error.ACH_FIRST_HOUR)
        check(bind(proof = evidence - 2) == Error.ACH_FIRST_HOUR)
        check(bind(proof = evidence + (3 to first)) == Error.ACH_FIRST_HOUR)
        val three = first - Rule.FirstUse(Skill.Search) + Rule.Episode(2) + Rule.Season
        check(bind(proof = mapOf(1 to first, 2 to three)) == Error.ACH_FIRST_HOUR)
        check(bind(proof = mapOf(1 to three, 2 to three)) == Error.ACH_FIRST_HOUR)
        val duplicate = row(9, "episode") + ("episode" to 1L)
        check(bind(rows.take(8) + listOf(duplicate, rows.last())) == Error.ACH_FIRST_HOUR)
    }

    @Test
    fun sortedCollectionsCannotSubstituteOtherRoutesOrSkills() {
        val wrong = first - Rule.FirstUse(Skill.Search) + Rule.FirstUse(Skill.Proof)
        val byKind = wrong.toSortedSet(compareBy { it.javaClass.name })
        check(bind(proof = mapOf(1 to first, 2 to byKind)) == Error.ACH_FIRST_HOUR)
        val routes = sortedSetOf(compareBy<Int> { it % 2 }, 1, 4)
        check(AchievementsBinding.bind(rows, true, 1..6, routes, evidence) == Error.ACH_FIRST_HOUR)
        val names = rows.last().toSortedMap(String.CASE_INSENSITIVE_ORDER)
        names.remove("rule")
        names["RULE"] = "season"
        check(bind(rows.dropLast(1) + listOf(names)) == Error.ACH_INVALID)
    }

    @Test
    fun rejectsChoiceDependentRulesExtraKeysAndInvalidShapes() {
        for (invalid in listOf(
            row(10, "flag"), row(10, "meter"), row(10, "option"),
            row(10, "season") + ("flag" to "x"), row(10, "firstUse") + ("skill" to "Unknown"),
            row(10, "episode") + ("episode" to 7L), row(10, "episode") + ("episode" to 4294967297L),
            row(10, "signedPage") + ("episode" to "1"), row(10, "season") + ("hidden" to "true"),
            row(10, "season") - "nameKey", row(10, "season") + ("descriptionKey" to " "),
        )) check(bind(rows.dropLast(1) + listOf(invalid)) == Error.ACH_INVALID)
    }

    @Test
    fun bothIdentifiersMustBeUniqueEvenOffline() {
        for (duplicate in listOf("id" to "a1", "platformId" to "p1")) {
            check(bind(rows + listOf(row(11, "season") + duplicate), games = false) == Error.ACH_DUPLICATE)
        }
    }
}
