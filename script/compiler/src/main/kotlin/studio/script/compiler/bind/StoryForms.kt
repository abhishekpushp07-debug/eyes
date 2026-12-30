package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate

/** What to type for a value that has a form of its own. The names of a title are told by [StoryNames]. */
internal object StoryForms {
    const val MOMENT = "Expected a moment, as in \"28 Feb 2028, 23.49\""
    private const val NAME = "Expected a name in small letters, digits and single hyphens, as in \"gate-cam\""

    /** The id of a phone has no hyphen, so [StoryNames] says how it is written. */
    private val names = listOf("AssetId", "PlaceId", "CardId", "FactId", "EndingId", "SeasonId", "EpisodeId")

    // Every name of this kind has the same form, so one of them stands for all.
    private val forms: Map<String, Pair<String, (String) -> Outcome<*>>> =
        names.associateWith { NAME to AssetId::of } +
            mapOf(
                "StoryClock" to ("Expected a time of day, as in \"23.49\"" to StoryClock::parse),
                "StoryDate" to ("Expected a day, as in \"28 Feb 2028\"" to StoryDate::parse),
                "FlagExpr" to
                    ("Expected flags, as in \"LEFT\", \"-LEFT\" for not, or \"LEFT+KEPT\" for both" to FlagExpr::parse),
            )

    /** Null when [text] can be read, and for a type without a form. */
    fun fault(
        type: String,
        text: String,
    ): String? {
        val (words, read) = forms[type.removePrefix("studio.kernel.")] ?: return null
        val fault = read(text).problemsOrEmpty().firstOrNull() ?: return null
        return if (fault.code == ProblemCode.SEMANTIC_BRANCH_UNSATISFIABLE) fault.message else words
    }
}
