package studio.services.core.telemetry

import studio.script.model.Skill

enum class ReportLanguage { En, Hi }

data class BatchId(val high: Long, val low: Long)

data class Batch(
    val id: BatchId,
    val day: Int,
    val appVersion: Int,
    val titleVersion: Int,
    val language: ReportLanguage,
    val events: List<Event>
)

// Numeric projection of the pack in structural order. Keys are transient and never enter a batch.
data class PackQuestion(val key: Int, val skill: Skill, val optionKeys: List<Int>)
data class Answer(
    val key: Int,
    val misses: Int,
    val hintSteps: Int,
    val usedOptions: Boolean,
    val seconds: Int,
    val decisionKey: Int? = null
)

data class EpisodeRecord(
    val title: TitleId,
    val episode: Int,
    val questions: List<PackQuestion>,
    val answers: List<Answer>,
    val comfort: Set<Comfort>,
    val finishedSeconds: Int?
)

// Persist only the current day's draw in app settings. All calls share the app's single writer.
class DailySample(day: Int? = null, draw: Float = 0f) {
    data class Snapshot(val day: Int, val draw: Float)
    var current = day?.let { Snapshot(it, draw) }
        internal set
    val day get() = current?.day
    val draw get() = current?.draw ?: 0f
}

class EventMapper(
    private val sample: DailySample,
    private val draw: () -> Float,
    private val newBatchId: () -> BatchId
) {
    fun map(
        record: EpisodeRecord,
        day: Int,
        rate: Float,
        appVersion: Int,
        titleVersion: Int,
        language: ReportLanguage
    ): Batch? {
        val duration = record.finishedSeconds ?: return null
        if (rate !in 0f..1f || rate == 0f || day < 0 || appVersion < 0 || titleVersion < 0) return null
        val sampledDay = sample.day
        if (sampledDay != null && day < sampledDay) return null
        if (sampledDay == day && sample.draw !in 0f..<rate) return null
        val title = record.title
        val ep = record.episode
        if (duration < 0 || ep !in 1..255 || record.questions.size > 4095) return null
        val index = record.questions.withIndex().associateBy { it.value.key }
        if (index.size != record.questions.size) return null
        val events = mutableListOf<Event>(EpisodeBegan(title, ep))
        val answered = mutableSetOf<Int>()
        for (answer in record.answers) {
            if (!answered.add(answer.key)) return null
            val (i, question) = index[answer.key] ?: return null
            if (answer.misses < 0 || answer.hintSteps !in 0..15 || answer.seconds < 0) return null
            events += QuestionAnswered(
                title, ep, i + 1, question.skill, answer.misses.coerceAtMost(3),
                answer.hintSteps, answer.usedOptions, bucket(answer.seconds)
            )
            val key = answer.decisionKey ?: continue
            val options = question.optionKeys
            val option = options.indexOf(key)
            if (key < 0 || option !in 0..255 || options.lastIndexOf(key) != option) return null
            events += DecisionMade(title, ep, i + 1, option)
        }
        for (setting in record.comfort.sortedBy { it.ordinal }) events += ComfortOn(title, ep, setting)
        events += EpisodeEnded(title, ep, bucket(duration))
        if (sampledDay != day) {
            val value = draw()
            if (value !in 0f..<1f) return null
            sample.current = DailySample.Snapshot(day, value)
            if (value >= rate) return null
        }
        return Batch(newBatchId(), day, appVersion, titleVersion, language, events.toList())
    }

    private fun bucket(seconds: Int) = when {
        seconds < 5 -> 0
        seconds < 15 -> 1
        seconds < 30 -> 2
        seconds < 60 -> 3
        seconds < 120 -> 4
        seconds < 300 -> 5
        seconds < 900 -> 6
        else -> 7
    }
}
