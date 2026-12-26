package studio.script.compiler.resolve

import studio.kernel.EpisodeClock
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.sem.EventDef
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.missedCallRule

public object TimeResolver {
    public fun resolve(episode: EpisodeAst): Outcome<Map<SourceRef, StoryInstant>> =
        resolve(episode) { missedCallRule.match(it, null) }

    internal fun resolve(
        episode: EpisodeAst,
        classify: (String) -> EventDef?,
    ): Outcome<Map<SourceRef, StoryInstant>> {
        val timing = Timeline(classify)
        episode.items.forEach(timing::read)
        return timing.assign(episode)
    }
}

internal fun Item.authoredClock(classify: (String) -> EventDef?): String? =
    when (this) {
        is Item.Message -> {
            time.takeIf { ':' in it }
        }

        is Item.Event -> {
            clockPrefix(text) ?: classify(text)?.takeIf { it.kind == EventKinds.CALL_MISSED }?.fields?.get("at")
        }

        is Item.Notif -> {
            clockPrefix(text)
        }

        else -> {
            null
        }
    }

private val timestamp = Regex("""^(\d{1,2}:\d{2}) · """)

internal fun Item.Notif.withoutClockPrefix(): String = text.replaceFirst(timestamp, "")

private fun clockPrefix(text: String): String? = timestamp.find(text)?.groupValues?.last()

private class Timeline(
    private val classify: (String) -> EventDef?,
) {
    private val clocks = mutableMapOf<SourceRef, StoryClock>()
    private val archive = mutableMapOf<SourceRef, StoryInstant>()
    private val problems = mutableListOf<Problem>()
    private val branches = mutableMapOf<SourceRef, MutableList<SourceRef>>()
    private var branch: SourceRef? = null
    private val main = mutableListOf<StoryClock?>()

    fun read(item: Item) {
        val ref = item.ref
        when (item) {
            is Item.Message -> if (':' !in item.time) dateLabel(item)
            is Item.BranchOpen -> branch = ref
            is Item.BranchClose -> branch = null
            else -> Unit
        }
        item.authoredClock(classify)?.let { clock(it, ref) }
        val open = branch
        if (open != null) branches.getOrPut(open) { mutableListOf() }.add(ref)
        main.add(if (open == null) clocks[ref] else null)
    }

    private fun dateLabel(item: Item.Message) {
        val date = StoryDate.parse(item.time)
        problems.addAll(date.problemsOrEmpty().map { it.copy(ref = item.ref) })
        date.getOrNull()?.let { archive[item.ref] = StoryInstant(it, StoryClock(MIDNIGHT)) }
    }

    private fun clock(
        value: String,
        ref: SourceRef,
    ) {
        val result = StoryClock.parse(value)
        problems.addAll(result.problemsOrEmpty().map { it.copy(ref = ref) })
        result.getOrNull()?.let { clocks[ref] = it }
    }

    fun assign(episode: EpisodeAst): Outcome<Map<SourceRef, StoryInstant>> {
        if (problems.isNotEmpty()) return Outcome.Err(problems)
        val path = EpisodeClock.assign(episode.date, main)
        val times = mutableMapOf<SourceRef, StoryInstant>()
        val warnings = path.warnings.iterator()
        var latest = StoryInstant(episode.date, StoryClock(MIDNIGHT))
        episode.items.forEachIndexed { index, item ->
            val time = path.value[index]
            if (main[index] != null && time < latest) problems.add(warnings.next().copy(ref = item.ref))
            latest = maxOf(latest, time)
            times[item.ref] = time
        }
        for ((open, refs) in branches) {
            val start = times.getValue(open)
            val alternative = EpisodeClock.assign(start.date, listOf(start.clock) + refs.map { clocks[it] })
            refs.forEachIndexed { index, ref -> times[ref] = alternative.value[index.inc()] }
        }
        times.putAll(archive)
        return Outcome.Ok(times.toMap(), problems)
    }

    private companion object {
        const val MIDNIGHT = 0
    }
}
