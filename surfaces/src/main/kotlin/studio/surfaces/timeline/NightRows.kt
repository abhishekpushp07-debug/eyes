package studio.surfaces.timeline

/** The night in words, thread by thread, for a reader who does not see it or cannot spread two fingers. */
internal sealed interface NightRow {
    /** Who the rows below are about. */
    class Name(
        val lane: NightLane,
    ) : NightRow

    class Fact(
        val thing: Thing,
    ) : NightRow

    /** Nobody vouches for these minutes. */
    class Bare(
        val lane: NightLane,
        val quiet: Quiet,
    ) : NightRow

    class Double(
        val pair: TwoPlaces,
    ) : NightRow
}

/** By time in each thread. What two things say together stands under the later one of them. */
internal fun NightPlan.rows(): List<NightRow> = lanes.flatMap { listOf(NightRow.Name(it.lane)) + it.rows() }

private fun PlannedLane.rows(): List<NightRow> {
    val facts = things.map { it.from to NightRow.Fact(it) }
    val pairs = doubles.map { maxOf(it.first.from, it.second.from) to NightRow.Double(it) }
    val bare = silences.map { it.gap.at.minutes to NightRow.Bare(lane, it) }
    return (facts + pairs + bare).sortedBy { it.first }.map { it.second }
}

/** A name for each row that it keeps when another one comes in over it, so that the list stays where he reads. */
internal fun List<NightRow>.keys(): List<String> {
    val taken = mutableMapOf<String, Int>()
    return map { row ->
        val count = taken.getOrDefault(row.key, NONE)
        taken[row.key] = count + ONE
        "${row.key} $count"
    }
}

private val NightRow.key: String
    get() =
        when (this) {
            is NightRow.Name -> "name ${lane.id}"
            is NightRow.Fact -> "fact ${thing.fact.lane} ${thing.fact.source}"
            is NightRow.Bare -> "bare ${lane.id} ${quiet.after.fact.source}"
            is NightRow.Double -> "double ${pair.first.fact.source} ${pair.second.fact.source}"
        }

/** What the row says. */
internal fun Night.says(row: NightRow): String =
    when (row) {
        is NightRow.Name -> {
            row.lane.name
        }

        is NightRow.Fact -> {
            slip(row.thing).said
        }

        is NightRow.Bare -> {
            speech.silence(row.quiet.gap, row.quiet.isSure)
        }

        is NightRow.Double -> {
            row.pair.run {
                speech.split(
                    first.fact,
                    second.fact,
                    first.note.short,
                    second.note.short,
                )
            }
        }
    }

/** The place is what differs. Two things without one are told apart by their words. */
private val NightNote.short: String get() = place ?: words

/** A touch on the row marks the same thing as a touch on the thread, and the same touch again lets it go. */
internal fun NightMarks.touch(row: NightRow) {
    when (row) {
        is NightRow.Name -> Unit
        is NightRow.Fact -> touch(Touched.Knotted(listOf(row.thing)))
        is NightRow.Bare -> if (holds(row)) touch(Touched.Empty) else open(row.mark())
        is NightRow.Double -> touch(if (holds(row)) Touched.Empty else Touched.Both(row.pair.first, row.pair.second))
    }
}

internal fun NightMarks.holds(row: NightRow): Boolean =
    when (row) {
        is NightRow.Name -> false
        is NightRow.Fact -> row.thing in holding.things
        is NightRow.Bare -> row.mark().sameAs(silence)
        is NightRow.Double -> holding.things == listOf(row.pair.first, row.pair.second)
    }

private fun NightRow.Bare.mark(): SilenceMark {
    val (from, to) = quiet.gap.at.minutes to quiet.gap.until.minutes
    return SilenceMark(lane.id, quiet, from + (to - from) / HALF)
}

private const val NONE = 0
private const val ONE = 1
private const val HALF = 2
