package studio.script.compiler.resolve

import studio.kernel.EpisodeClock
import studio.kernel.FlagExpr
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

private const val MIDNIGHT = 0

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
        val timing = Timeline(classify, PhoneClock(notes, StoryInstant(episode.date, StoryClock(MIDNIGHT))))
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

internal fun String.withoutClock(): String = replaceFirst(timestamp, "")

private fun clockPrefix(text: String): String? = timestamp.find(text)?.groupValues?.last()

private class Timeline(
    private val classify: (String) -> EventDef?,
    private val phones: PhoneClock,
) {
    private val clocks = mutableMapOf<SourceRef, StoryClock>()
    private val archive = mutableMapOf<SourceRef, StoryInstant>()
    private val problems = mutableListOf<Problem>()
    private val trunk = mutableListOf<SourceRef>()
    private val branches = mutableMapOf<SourceRef, MutableList<SourceRef>>()
    private var branch: SourceRef? = null
    private val times = mutableMapOf<SourceRef, StoryInstant>()
    private val roads = mutableMapOf<SourceRef, FlagExpr>()

    fun read(item: Item) {
        val ref = item.ref
        if (item is Item.Message && ':' !in item.time) dateLabel(item)
        if (item is Item.BranchClose) branch = null
        item.authoredClock(classify)?.let { clock(it, ref) }
        (branch?.let { branches.getOrPut(it) { mutableListOf() } } ?: trunk).add(ref)
        if (item is Item.BranchOpen) {
            branch = ref
            roads[ref] = item.expr
        }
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
        Road(StoryInstant(episode.date, StoryClock(MIDNIGHT)), problems::add).walk(trunk)
        times.putAll(archive)
        problems.addAll(RoadClock(times, clocks.keys, phones).check(episode))
        problems.addAll(phones.problems)
        return Outcome.Ok(times.toMap(), problems)
    }

    /** One road through the script. A change of phone sets the clock, everything between two of them runs on. */
    private inner class Road(
        private var latest: StoryInstant,
        private val warn: (Problem) -> Unit,
        before: List<PhoneClock.Floor> = emptyList(),
    ) {
        private val floors = before.toMutableList()
        private val floor get() = floors.maxByOrNull { it.at }

        fun walk(refs: List<SourceRef>): StoryInstant {
            var rest = refs
            while (rest.isNotEmpty()) {
                val first = rest.first()
                if (phones.sets(first)) {
                    latest = phones.start(first, latest, floor)
                    floors.clear()
                }
                val stretch = rest.take(ONE) + rest.drop(ONE).takeWhile { !phones.sets(it) }
                run(stretch)
                rest = rest.drop(stretch.size)
            }
            return latest
        }

        private fun run(stretch: List<SourceRef>) {
            val path = EpisodeClock.assign(latest.date, listOf(latest.clock) + stretch.map(clocks::get))
            val warnings = path.warnings.iterator()
            for ((ref, time) in stretch.zip(path.value.drop(ONE))) {
                if (ref in clocks) {
                    if (time < latest) warn(back(warnings.next(), ref))
                    phones.check(ref, time, latest, floor)
                    floors.clear()
                }
                latest = maxOf(latest, time)
                times[ref] = maxOf(time, floor?.at ?: time)
                if (phones.changes(ref) && !phones.sets(ref)) floors.add(unsaid())
                branches[ref]?.let { visit(ref, time, it) }
            }
        }

        /** Where phones change hands there are two ways to go back, and both are written. */
        private fun back(
            told: Problem,
            ref: SourceRef,
        ): Problem {
            if (!phones.used) return told.copy(ref = ref)
            val ways =
                "What came before the phone was taken up stands under '# AWAY: 09:00 to 09:20', and an earlier part " +
                    "of the day under a '# PHONE:' note that ends in 'the same day again'."
            return told.copy(ref = ref, message = "${told.message}. $ways")
        }

        private fun unsaid() =
            PhoneClock.Floor(
                latest,
                "Give the change of phone its hour: '# PHONE: name, from 09:05, the same day again'.",
            )

        /** Whoever comes from an IF on another phone has lived until its last minute. */
        private fun visit(
            open: SourceRef,
            time: StoryInstant,
            road: List<SourceRef>,
        ) {
            val expr = roads.getValue(open)
            val end = Road(time, { if (phones.used) warn(it) }, floors.filter { it.standsOn(expr) }).walk(road)
            if (road.none(phones::changes)) return
            val words = "The IF in line ${open.line} runs until ${end.clock} on another phone."
            floors.add(PhoneClock.Floor(end, words, expr, "Go on at ${end.clock} or later."))
        }
    }

    private companion object {
        const val ONE = 1
    }
}
