package studio.script.compiler.bind

import studio.script.model.Skill

/** Bind decoded achievement tables. Route evidence must be derived separately by the compiler. */
internal object AchievementsBinding {
    sealed interface Rule {
        data class Episode(val number: Int) : Rule
        data object Season : Rule
        data class FirstUse(val skill: Skill) : Rule
        data class AllPins(val episode: Int) : Rule
        data class SignedPage(val episode: Int) : Rule
    }

    data class Achievement(
        val id: String,
        val platformId: String,
        val hidden: Boolean,
        val nameKey: String,
        val descriptionKey: String,
        val rule: Rule,
    )

    sealed interface Result {
        data class Bound(val achievements: List<Achievement>) : Result
        enum class Error : Result { ACH_INVALID, ACH_DUPLICATE, ACH_TOO_FEW, ACH_FIRST_HOUR }
    }

    private val fields = setOf("id", "platformId", "hidden", "nameKey", "descriptionKey", "rule")
    private val key = Regex("[A-Za-z0-9_][A-Za-z0-9_.-]*")

    private fun parse(row: Map<String, Any?>, episodes: IntRange): Achievement? {
        fun field(name: String) = (row[name] as? String)?.takeIf(key::matches)
        val episode = (row["episode"] as? Long)?.takeIf { it in 1L..Int.MAX_VALUE.toLong() }
            ?.toInt()?.takeIf { it in episodes }
        val rule = when (row["rule"]) {
            "episode", "allPins", "signedPage" -> {
                if (row.keys != fields + "episode" || episode == null) return null
                when (row["rule"]) {
                    "episode" -> Rule.Episode(episode)
                    "allPins" -> Rule.AllPins(episode)
                    else -> Rule.SignedPage(episode)
                }
            }
            "season" -> if (row.keys == fields) Rule.Season else return null
            "firstUse" -> {
                if (row.keys != fields + "skill") return null
                Rule.FirstUse(Skill.entries.singleOrNull { it.name == row["skill"] } ?: return null)
            }
            else -> return null
        }
        return Achievement(
            field("id") ?: return null,
            field("platformId") ?: return null,
            row["hidden"] as? Boolean ?: return null,
            field("nameKey") ?: return null,
            field("descriptionKey") ?: return null,
            rule,
        )
    }

    /** Route ids come from the complete inventory. Each observation contains milestones earned inside episode one. */
    fun bind(
        rows: List<Map<String, Any?>>,
        games: Boolean,
        episodes: IntRange,
        routes: Set<Int>,
        earned: Map<Int, Set<Rule>>,
    ): Result {
        val parsed = rows.map { parse(it.toMap(), episodes) ?: return Result.Error.ACH_INVALID }
        if (parsed.distinctBy { it.id }.size != parsed.size || parsed.distinctBy { it.platformId }.size != parsed.size) {
            return Result.Error.ACH_DUPLICATE
        }
        if (games) {
            if (parsed.size < 10) return Result.Error.ACH_TOO_FEW
            if (routes.isEmpty() || routes.toHashSet() != earned.keys.toHashSet() || 1 !in episodes) {
                return Result.Error.ACH_FIRST_HOUR
            }
            val exact = earned.values.map { it.toHashSet() }
            val common = parsed.map { it.rule }.toSet().count { rule ->
                val first = when (rule) {
                    is Rule.Episode -> rule.number == 1
                    is Rule.SignedPage -> rule.episode == 1
                    is Rule.AllPins -> rule.episode == 1
                    is Rule.FirstUse -> true
                    Rule.Season -> false
                }
                first && exact.all { rule in it }
            }
            if (common < 4) return Result.Error.ACH_FIRST_HOUR
        }
        return Result.Bound(parsed)
    }
}
