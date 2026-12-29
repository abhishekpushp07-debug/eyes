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
import studio.script.compiler.sem.StoryNotes
import studio.script.compiler.sem.missedCallRule

public object TimeResolver {
    public fun resolve(episode: EpisodeAst): Outcome<Map<SourceRef, StoryInstant>> =
        resolve(episode) { missedCallRule.match(it, null) }

    internal fun resolve(
        episode: EpisodeAst,
        classify: (String) -> EventDef?,
    ): Outcome<Map<SourceRef, StoryInstant>> = resolve(episode, StoryNotes(), classify)

    internal fun resolve(
        episode: EpisodeAst,
        notes: StoryNotes,
        classify: (String) -> EventDef?,
    ): Outcome<Map<SourceRef, StoryInstant>> {
        val timing = Timeline(classify, PhoneClock(notes))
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
    private val phones: PhoneClock,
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
        val times = mutableMapOf<SourceRef, StoryInstant>()
        val inside = branches.flatMapTo(mutableSetOf()) { (open, refs) -> refs - open }
        val trunk = episode.items.indices.filter { episode.items[it].ref !in inside }
        val backwards = mutableListOf<Problem>()
        walk(trunk.map { episode.items[it].ref to main[it] }, StoryInstant(episode.date, StoryClock(MIDNIGHT)), times) {
            backwards.add(it)
        }
        problems.addAll(backwards)
        for ((open, refs) in branches) walk(refs.map { it to clocks[it] }, times.getValue(open), times) {}
        times.putAll(archive)
        problems.addAll(RoadClock(times, clocks.keys, phones).check(episode))
        problems.addAll(phones.problems)
        return Outcome.Ok(times.toMap(), problems)
    }

    /** One road through the script. A change of phone sets the clock, everything between two of them runs on. */
    private fun walk(
        road: List<Pair<SourceRef, StoryClock?>>,
        from: StoryInstant,
        times: MutableMap<SourceRef, StoryInstant>,
        warn: (Problem) -> Unit,
    ) {
        var latest = from
        var rest = road
        while (rest.isNotEmpty()) {
            val (first) = rest.first()
            latest = phones.start(first, latest)
            val stretch = rest.take(ONE) + rest.drop(ONE).takeWhile { (ref) -> !phones.sets(ref) }
            val path = EpisodeClock.assign(latest.date, listOf(latest.clock) + stretch.map { it.second })
            val warnings = path.warnings.iterator()
            for ((row, time) in stretch.zip(path.value.drop(ONE))) {
                val (ref, clock) = row
                if (clock != null && time < latest) warn(warnings.next().copy(ref = ref))
                if (clock != null) phones.check(ref, time)
                latest = maxOf(latest, time)
                times[ref] = time
            }
            rest = rest.drop(stretch.size)
        }
    }

    private companion object {
        const val MIDNIGHT = 0
        const val ONE = 1
    }
}
