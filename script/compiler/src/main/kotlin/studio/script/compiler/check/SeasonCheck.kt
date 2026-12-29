package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.StoryData
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree

/**
 * A season with everything the studio knows about it: what was written ([tree]), what each episode plays ([episodes], with
 * the line of every instruction and the tables beside it) and the [books] of the title. Every episode of the season is here.
 */
public class SeasonInput internal constructor(
    public val source: TitleSource,
    public val tree: SeasonTree,
    public val episodes: List<LoweredEpisode>,
    public val books: StoryData = StoryData(),
)

/** One rule of the story. It sees the whole season at once and names the line that breaks it. */
internal fun interface SeasonCheck {
    fun check(input: SeasonInput): List<Problem>
}

/**
 * Tables nobody writes by hand: what a phase works out from the script and its rows, by episode number and table name, in
 * the shape its reader expects. They go into the episode's pack beside the written ones.
 */
internal fun interface TableMaker {
    fun make(input: SeasonInput): Map<Int, Map<String, JsonObject>>
}

/** Everything the phases add to the compiler after an episode has its instructions. */
internal class SeasonRules(
    private val checks: List<SeasonCheck>,
    private val makers: List<TableMaker>,
) {
    fun check(input: SeasonInput): List<Problem> = checks.flatMap { rule -> guarded { rule.check(input) }.reported() }

    fun make(input: SeasonInput): Outcome<Map<Int, Map<String, JsonObject>>> {
        val made = makers.map { maker -> guarded { maker.make(input) } }
        val problems = made.flatMap { it.problemsOrEmpty() }
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val tables = mutableMapOf<Int, Map<String, JsonObject>>()
        made.mapNotNull { it.getOrNull() }.forEach { some ->
            some.forEach { (episode, more) -> tables[episode] = tables[episode].orEmpty() + more }
        }
        return Outcome.Ok(tables)
    }

    private fun Outcome<List<Problem>>.reported() = getOrNull().orEmpty() + problemsOrEmpty()

    /** A rule that breaks must not take the compiler with it. Its own words may quote the story, so they stay out. */
    private fun <T> guarded(run: () -> T): Outcome<T> =
        try {
            Outcome.Ok(run())
        } catch (error: RuntimeException) {
            val at = error.stackTrace.firstOrNull { it.className.startsWith("studio.") }
            val place = at?.let { "${it.fileName}:${it.lineNumber}" }.orEmpty()
            val message = "A rule of the studio broke: ${error.javaClass.simpleName} at $place. The story may be right."
            Outcome.Err(listOf(Problem(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, message)))
        }

    companion object {
        /** A phase adds its one line under its own number and nothing else. */
        private val rules =
            listOf<SeasonCheck>(
                // 51
                // 52
                // 53
                // 54
                // 57
                // 58
                // 59
                // 61
                // 62
                // 63
                // 64
                // 65
                // 67
                // 68
                // 70
                // 71
                // 72
                // 73
                // 74
            )

        /** The same, for tables that are worked out. */
        private val derived =
            listOf<TableMaker>(
                // 52
                // 53
                // 54
                // 57
                // 58
                // 59
                // 61
                // 62
                // 63
                // 64
                // 65
                // 67
                // 68
                // 70
                // 71
                // 72
                // 73
            )

        val all = SeasonRules(rules, derived)
    }
}
