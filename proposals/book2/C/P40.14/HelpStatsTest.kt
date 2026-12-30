package studio.engine

import studio.engine.query.HelpStats
import studio.engine.query.HelpStats.*

/** Developer-only formatter for support and internal playtests. Keep out of the runtime source set. */
internal fun HelpStats.internalReport(
    optIn: Boolean, replayEpisode: Int, order: List<Visit>, expectedRun: Run? = null
): String? {
    if (!optIn || !matches(replayEpisode, order, expectedRun)) return null
    return buildString {
        appendLine("Help episode=$episode")
        for ((visit, q) in questions()) {
            append("  question=${visit.interaction}/${visit.occurrence} misses=${q.misses}")
            append(" steps=${q.steps.joinToString(",").ifEmpty { "-" }}")
            appendLine(" options=${q.optionsUsed} coach=${q.coachShown} ms=${q.elapsedMs}")
        }
        val total = totals()
        append("  total misses=${total.misses}")
        for (kind in Kind.entries) append(" $kind=${total.steps[kind] ?: 0}")
        appendLine(" options=${total.options} coaches=${total.coaches} ms=${total.elapsedMs}")
    }
}

private fun directorRollback() {
    val stats = HelpStats(1)
    val first = Visit(2, 1)
    val next = Visit(2, 2)
    check(stats.open(first, 10))
    check(!stats.accept(first, 0, Kind.Kind, 9))
    check(stats.accept(first, 0, Kind.Kind, 20))
    check(!stats.accept(first, 0, Kind.Kind, Long.MAX_VALUE))
    check(!stats.accept(first, 1, Kind.Options, 19))
    check(!stats.answer(first, 19, 2, true, false))
    check(stats.questions().isEmpty())
    check(stats.accept(first, 1, Kind.Options, 20))
    check(!stats.answer(first, Long.MAX_VALUE, -1, true, false))
    check(stats.answer(first, 21, 2, true, false))
    val expected = stats.questions()
    check(expected.getValue(first) == Question(2, listOf(Kind.Kind, Kind.Options), true, false, 11))
    check(!stats.open(next, 20))
    check(stats.open(next, 21))
    check(!stats.accept(first, 0, Kind.Written, Long.MAX_VALUE))
    check(stats.accept(next, 0, Kind.Written, Long.MAX_VALUE))
    check(!stats.answer(next, Long.MAX_VALUE - 1, 0, false, false))
    check(stats.questions() == expected)
    check(stats.answer(next, Long.MAX_VALUE, 0, false, false))
    check(stats.totals().elapsedMs == Long.MAX_VALUE - 10)
}

private fun pendingReceipts() {
    val run = Run()
    val peer = Run()
    val stats = HelpStats(1, run)
    val other = HelpStats(1, peer)
    val visit = Visit(8, 7)
    val next = visit.copy(occurrence = 8)
    check(stats.committed(run, visit) == null)
    check(stats.open(visit, 0) && other.open(visit, 0))
    val empty = checkNotNull(stats.committed(run, visit))
    check(stats.accept(visit, 0, Kind.Written) && stats.accept(visit, 1, Kind.Written))
    check(!stats.accept(visit, 1, Kind.Kind))
    val saved = checkNotNull(stats.committed(run, visit))
    check(stats.committed(peer, visit) == null && other.committed(run, visit) == null)
    check(other.committed(peer, visit) == emptyList<Kind>() && empty.isEmpty())
    check(stats.committed(run, next) == null && stats.committed(run, Visit(9, 7)) == null)
    val borrowed = saved as MutableList<Kind>
    check(runCatching { borrowed[0] = Kind.Options }.exceptionOrNull() is UnsupportedOperationException)
    check(stats.accept(visit, 2, Kind.Kind))
    check(saved == listOf(Kind.Written, Kind.Written) && stats.committed(run, visit) == saved + Kind.Kind)
    check(stats.questions().isEmpty() && stats.totals().steps.isEmpty())
    check(stats.answer(visit, 4, 0, false, false) && stats.committed(run, visit) == null)
    check(stats.open(next, 4) && stats.committed(run, visit) == null)
    check(stats.committed(run, next)?.isEmpty() == true && saved == listOf(Kind.Written, Kind.Written))
    check(stats.questions().getValue(visit).steps == saved + Kind.Kind)
    println("P40.14 two same-number runs, detached prefix, wrong owners and retired visits rejected")
}

private fun lostTransfer(committed: Boolean) {
    val run = Run()
    val peerRun = Run()
    val first = Visit(4, 2)
    val visit = Visit(4, 3)
    val old = HelpStats(2, run)
    val peer = HelpStats(2, peerRun)
    fun duplicate(episode: Int) {
        check(runCatching { HelpStats(episode, run) }.exceptionOrNull() is IllegalArgumentException)
    }
    check(run.pending(2, visit) == null)
    check(old.open(first, 1) && old.answer(first, 3, 2, false, true))
    check(old.open(visit, 5) && peer.open(visit, 5))
    duplicate(2)
    check(run.pending(2, visit) === old && peerRun.pending(2, visit) === peer)
    if (committed) check(old.accept(visit, 0, Kind.Kind, 8))
    check(old.replace(run, visit) != null) // The handoff succeeded but its result was lost.
    check(run.pending(1, visit) == null && run.pending(2, first) == null)
    val middle = checkNotNull(run.pending(2, visit))
    check(middle !== old && old.replace(run, visit) == null && middle.replace(peerRun, visit) == null)
    duplicate(3)
    check(middle.replace(run, visit) != null)
    val live = checkNotNull(run.pending(2, visit))
    check(live !== middle && run.pending(2, visit) === live)
    for (stale in listOf(old, middle)) {
        check(!stale.accept(visit, 0, Kind.Kind, 8) && !stale.answer(visit, 9, 0, false, false))
        check(stale.committed(run, visit) == null && stale.questions().isEmpty())
    }
    val prefix = checkNotNull(live.committed(run, visit))
    check(prefix == if (committed) listOf(Kind.Kind) else emptyList())
    if (prefix.isEmpty()) check(live.accept(visit, 0, Kind.Kind, 8))
    check(!live.accept(visit, 0, Kind.Kind, 9) && !live.answer(visit, 7, 0, false, false))
    var assisted = 0
    repeat(2) { if (live.answer(visit, 9, 0, false, false)) assisted++ }
    check(assisted == 1 && run.pending(2, visit) == null)
    duplicate(2)
    check(live.totals() == Totals(2, mapOf(Kind.Kind to 1), 0, 1, 6))
    check(live.matches(2, listOf(first, visit), run) && !live.matches(2, listOf(visit, first), run))
    check(peerRun.pending(2, visit) === peer && peer.committed(peerRun, visit)?.isEmpty() == true)
    println("P40.14 committed=$committed, two lost handoffs, one Kind, one assisted answer, untouched peer")
}

private fun replaceWriter() {
    val run = Run()
    val peer = Run()
    val first = Visit(8, 6)
    val pending = Visit(8, 7)
    val order = listOf(first, pending)
    val old = HelpStats(1, run)
    check(old.open(first, 1) && old.answer(first, 3, 1, false, true))
    check(old.open(pending, 5))
    check(old.replace(peer, pending) == null && old.replace(run, first) == null)
    check(old.accept(pending, 0, Kind.Kind, 9))
    val writer = checkNotNull(old.replace(run, pending))
    check(old.committed(run, pending) == null && old.replace(run, pending) == null)
    check(!old.accept(pending, 1, Kind.Place, 10) && !old.answer(pending, 10, 0, false, false))
    check(!old.open(first, 11) && old.questions().isEmpty() && !old.matches(1, emptyList(), run))
    check(writer.committed(run, pending) == listOf(Kind.Kind))
    check(!writer.accept(pending, 0, Kind.Kind, 10) && !writer.answer(pending, 8, 0, false, false))
    check(writer.internalReport(true, 1, listOf(first), run) == null)
    check(writer.answer(pending, 10, 0, false, false) && writer.replace(run, pending) == null)
    check(writer.totals() == Totals(1, mapOf(Kind.Kind to 1), 0, 1, 7))
    check(!writer.matches(1, order) && !writer.matches(1, order, peer))
    check(writer.internalReport(true, 1, order) == null && writer.internalReport(true, 1, order, peer) == null)
    check(writer.internalReport(true, 1, order.reversed(), run) == null)
    check(writer.internalReport(true, 1, order, run) == """
        Help episode=1
          question=8/6 misses=1 steps=- options=false coach=true ms=2
          question=8/7 misses=0 steps=Kind options=false coach=false ms=5
          total misses=1 Written=0 Kind=1 Place=0 Options=0 options=0 coaches=1 ms=7
    """.trimIndent() + "\n")
    val borrowed = object : AbstractList<Visit>() {
        override val size = order.size
        override fun get(index: Int): Visit {
            if (index == 0) check(writer.open(Visit(8, 8), 10))
            return order[index]
        }
    }
    check(writer.internalReport(true, 1, borrowed, run) == null)
    println("P40.14 one replacement, two visits, one Kind, stale callbacks and mismatched runs rejected")
}

private fun lostAnswer() {
    val run = Run()
    val peer = Run()
    val visit = Visit(9, 7)
    val later = Visit(9, 2)
    val expected = Question(2, listOf(Kind.Written, Kind.Written, Kind.Kind), false, true, 8)
    val old = HelpStats(1, run)
    val other = HelpStats(1, peer)
    val unbound = HelpStats(1)
    for (writer in listOf(old, other, unbound)) {
        check(writer.open(visit, 1))
        expected.steps.forEachIndexed { index, kind -> check(writer.accept(visit, index, kind)) }
        check(writer.answered(run, visit) == null)
        check(writer.answer(visit, 9, 2, false, true))
        check(!writer.answer(visit, 9, 2, false, true))
    }
    check(other.answered(run, visit) == null && old.answered(peer, visit) == null)
    check(unbound.answered(run, visit) == null && other.answered(peer, visit) == expected)
    val before = checkNotNull(old.answered(run, visit))
    check(before == expected && old.answered(run, Visit(8, 7)) == null)
    val mutation = runCatching { (before.steps as MutableList<Kind>).clear() }
    check(mutation.exceptionOrNull() is UnsupportedOperationException)
    check(old.open(later, 10) && old.accept(later, 0, Kind.Options, 11))
    check(old.replace(run, later) != null)
    val live = checkNotNull(run.pending(1, later))
    check(old.answered(run, visit) == null && live.answered(run, later) == null)
    val totals = live.totals()
    repeat(2) { check(live.answered(run, visit) == expected) }
    check(live.totals() == totals && live.committed(run, later) == listOf(Kind.Options))
    check(!live.answer(later, 10, 0, true, false) && live.answer(later, 12, 0, true, false))
    check(live.matches(1, listOf(visit, later), run) && before == expected)
    println("P40.14 lost answer read across handoff, later pending visit preserved, peer and retired reads rejected")
}

fun main() {
    lostAnswer()
    lostTransfer(false)
    lostTransfer(true)
    replaceWriter()
    pendingReceipts()
    directorRollback()
    val stats = HelpStats(1)
    val first = Visit(10, 7)
    val next = Visit(10, 8)
    check(!stats.open(first.copy(occurrence = -1), 0))
    check(!stats.open(first.copy(interaction = -1), 0))
    check(stats.open(first, 50))
    check(stats.internalReport(true, 1, emptyList()) == null)
    check(!stats.open(next, 50))
    check(!stats.accept(first.copy(interaction = 11), 0, Kind.Kind))
    check(!stats.accept(first, 1, Kind.Kind))
    check(!stats.accept(first, 0, Kind.Place))
    check(stats.accept(first, 0, Kind.Kind))
    check(!stats.accept(first, 1, Kind.Kind))
    check(!stats.accept(first, 1, Kind.Written))
    check(!stats.accept(first, 0, Kind.Options))
    check(stats.accept(first, 1, Kind.Options))
    check(!stats.accept(first, 2, Kind.Options))
    check(!stats.answer(first, 49, 2, true, false))
    check(stats.questions().isEmpty())
    check(stats.answer(first, 70, 2, true, false))
    check(!stats.answer(first, 71, 0, false, false))
    check(!stats.open(first, 71))
    val two = listOf(Kind.Kind, Kind.Options)
    check(stats.questions() == mapOf(first to Question(2, two, true, false, 20)))
    check(!stats.open(next, 69))
    check(stats.open(next, 100))
    check(stats.internalReport(true, 1, listOf(first)) == null)
    check(!stats.accept(first, 0, Kind.Written))
    check(stats.accept(next, 0, Kind.Options))
    check(stats.answer(next, 100, 0, false, true))
    check(stats.totals() == Totals(2, mapOf(Kind.Kind to 1, Kind.Options to 2), 1, 1, 20))
    val order = listOf(first, next)
    check(stats.internalReport(false, 1, order) == null)
    check(stats.internalReport(true, 2, order) == null)
    check(stats.internalReport(true, 1, order.reversed()) == null)
    check(stats.internalReport(true, 1, listOf(first)) == null)
    check(stats.internalReport(true, 1, order) == """
        Help episode=1
          question=10/7 misses=2 steps=Kind,Options options=true coach=false ms=20
          question=10/8 misses=0 steps=Options options=false coach=true ms=0
          total misses=2 Written=0 Kind=1 Place=0 Options=2 options=1 coaches=1 ms=20
    """.trimIndent() + "\n")
    val other = HelpStats(2)
    check(other.open(first, 0))
    val all = listOf(Kind.Written, Kind.Written, Kind.Kind, Kind.Place)
    all.forEachIndexed { index, kind -> check(other.accept(first, index, kind)) }
    for (kind in Kind.entries - Kind.Options) check(!other.accept(first, all.size, kind))
    check(other.answer(first, 17, 1, false, false))
    check(other.questions()[first] == Question(1, all, false, false, 17))
    check(stats.questions()[first]?.steps == two)
    println("P40.14 two episodes, five visits, ten accepted steps, director rollback and six invalid joins rejected")
}
