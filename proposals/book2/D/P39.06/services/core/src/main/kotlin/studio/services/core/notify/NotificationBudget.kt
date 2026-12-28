package studio.services.core.notify

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import studio.services.core.access.CadenceMath.firstInstant

sealed interface BudgetVerdict {
    data object Post : BudgetVerdict
    // Advisory only. A shifted wake needs fresh authority and a fresh budget decision.
    data class Shift(val toEpochMs: Long) : BudgetVerdict
    data object Drop : BudgetVerdict
}

enum class Kind { Arrival, StoryHour }

data class QuietHours(val start: LocalTime, val end: LocalTime) {
    init { require(start != end) }
}

data class Posted(val title: String, val kind: Kind, val epochMs: Long)

data class Candidate(
    val title: String,
    val kind: Kind,
    val quiet: QuietHours,
    val notificationsEnabled: Boolean,
    val storyHours: Boolean = false,
    val chosenNight: LocalDate? = null,
)

/** Evaluate a simultaneous batch. The returned verdicts follow the caller's order. */
object NotificationBudget {
    fun decide(
        nowEpochMs: Long,
        zone: ZoneId,
        history: List<Posted>,
        candidates: List<Candidate>,
    ): List<BudgetVerdict> {
        val now = Instant.ofEpochMilli(nowEpochMs)
        val today = now.atZone(zone).toLocalDate()
        val todayPosts = history.filter { Instant.ofEpochMilli(it.epochMs).atZone(zone).toLocalDate() == today }
        var remaining = 3 - todayPosts.size
        val arrivals = todayPosts.filter { it.kind == Kind.Arrival }.mapTo(mutableSetOf()) { it.title }
        val stories = mutableSetOf<String>()
        val answers = MutableList<BudgetVerdict>(candidates.size) { BudgetVerdict.Drop }

        // Stable order inside a kind. Only an actual Post reserves a slot.
        val order = candidates.indices.sortedBy { candidates[it].kind != Kind.Arrival }
        for (index in order) {
            if (remaining <= 0) break
            val candidate = candidates[index]
            if (!candidate.notificationsEnabled) continue
            val quiet = candidate.quiet
            val startsToday = firstInstant(today.atTime(quiet.start), zone)
            val night = if (now < startsToday) today.minusDays(1) else today
            val start = firstInstant(night.atTime(quiet.start), zone)
            val endDate = if (quiet.start > quiet.end) night.plusDays(1) else night
            val end = firstInstant(endDate.atTime(quiet.end), zone)
            val inQuiet = now >= start && now < end
            val title = candidate.title
            when (candidate.kind) {
                Kind.Arrival -> {
                    if (!arrivals.add(title)) continue
                    if (inQuiet) {
                        answers[index] = BudgetVerdict.Shift(end.toEpochMilli())
                        continue
                    }
                }
                Kind.StoryHour -> {
                    if (!inQuiet || !candidate.storyHours || candidate.chosenNight != night) continue
                    if (history.any {
                        it.title == title && it.kind == Kind.StoryHour &&
                            it.epochMs >= start.toEpochMilli() && it.epochMs < end.toEpochMilli()
                    }) continue
                    if (!stories.add(title)) continue
                }
            }
            answers[index] = BudgetVerdict.Post
            remaining--
        }
        return answers
    }
}
