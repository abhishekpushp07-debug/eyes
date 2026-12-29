package studio.sim

import studio.kernel.Rng
import studio.script.model.guidance.Interaction.Form
import studio.sim.policy.BeginnerCounts
import studio.sim.policy.BeginnerPolicy
import studio.sim.policy.BeginnerPolicy.*

private val ladder = listOf(Step.Written, Step.Written, Step.Kind, Step.Place, Step.Options)
private val choices = listOf(Option(7, false), Option(8, true), Option(9, true))
private val scored = Question(
    Site(1, 1), Form.LogRow,
    listOf(Candidate(3, Form.Pin, false), Candidate(4, Form.LogRow, false), Candidate(5, Form.LogRow, true)),
    3, 12_000, ladder
)

private fun failures() {
    fun attempt(q: Question = scored, offers: List<Option> = choices, reject: Move? = null) {
        val result = runCatching { BeginnerPolicy(Rng(7)).answer(q, { it != reject }, { true }) { offers } }
        check(result.exceptionOrNull() is IllegalStateException)
    }
    attempt(scored.copy(candidates = scored.candidates.filter { it.id != 4 }))
    attempt(scored.copy(ladder = ladder.dropLast(1)))
    attempt(scored.copy(ladder = listOf(Step.Place, Step.Options)))
    attempt(offers = choices.take(1))
    attempt(scored.copy(candidates = scored.candidates + Candidate(4, Form.Pin, true)))
    attempt(offers = choices + Option(8, false))
    attempt(scored.copy(form = null), choices + Option(8, false))
    attempt(scored.copy(form = null), emptyList())
    attempt(reject = Move.Miss(4))
    attempt(reject = Move.Wait(12_000))
    attempt(reject = Move.Hint(1, Step.Written))
    attempt(reject = Move.Choose(8), offers = choices.take(2))
}

private fun replacements() {
    val prefix = List(scored.missLimit) { Move.Miss(4) } + Move.Wait(scored.waitMs) +
        scored.ladder.mapIndexed { i, step -> Move.Hint(i, step) }
    for (cut in 0..prefix.size + 1) {
        var active = if (cut == 0) scored.copy() else scored
        val sent = mutableListOf<Move>()
        var reads = 0
        val result = runCatching {
            BeginnerPolicy(Rng(7)).answer(scored, { move ->
                sent.add(move)
                if (sent.size == cut) active = scored.copy()
                true
            }, { active === scored }) {
                reads++
                active = scored.copy()
                choices
            }
        }
        check(result.exceptionOrNull() is IllegalStateException)
        check(sent == prefix.take(cut) && reads == if (cut > prefix.size) 1 else 0)
    }
}

fun main() {
    failures()
    replacements()
    val counts = BeginnerCounts()
    val decisions = mutableSetOf<Int>()
    val answers = mutableSetOf<Int>()
    val root = Rng(40_017)
    repeat(6_000) { run ->
        val season = root.fork(run.toString())
        var carry = 0
        for (episode in 1..6) {
            val policy = BeginnerPolicy(season.fork(episode.toString()))
            val decision = scored.copy(site = Site(episode, 0), form = null)
            val steps = policy.answer(decision, { move ->
                check(move is Move.Choose)
                decisions += move.id
                carry = (carry + move.id) % 3
                true
            }, { true }) { choices }
            check(steps.isEmpty())
            counts.record(decision.site, steps)
            for (id in listOf(1, 2, 3, 4 + carry)) {
                val levelZero = id == 2
                val q = scored.copy(
                    site = Site(episode, id), missLimit = if (levelZero) 0 else 3,
                    candidates = if (levelZero) emptyList() else scored.candidates,
                    ladder = if (levelZero) listOf(Step.Options) else ladder
                )
                val accepted = mutableListOf<Move>()
                val receipts = policy.answer(q, { accepted.add(it) }, { true }) {
                    check(accepted.last() == Move.Hint(q.ladder.lastIndex, Step.Options))
                    choices
                }
                val expected = List(q.missLimit) { Move.Miss(4) } + Move.Wait(12_000) +
                    q.ladder.mapIndexed { i, step -> Move.Hint(i, step) }
                check(accepted.dropLast(1) == expected && receipts == q.ladder)
                val answer = (accepted.last() as Move.Choose).id
                check(answer in 8..9)
                answers += answer
                counts.record(q.site, receipts)
            }
        }
    }
    check(decisions == setOf(7, 8, 9) && answers == setOf(8, 9))
    for (episode in 1..6) {
        check(counts.steps(Site(episode, 0)).isEmpty())
        check(counts.steps(Site(episode, 1)).values.toList() == List(5) { 6_000 })
        check((4..6).sumOf { counts.steps(Site(episode, it)).getValue(BeginnerCounts.Taken(4, Step.Options)) } == 6_000)
    }
    val top = counts.topTwenty()
    check(top.size == 20 && top.first() == Site(1, 1) to 6_000 && top[18].second < 6_000)
    println("P40.17 synthetic only · 6000 seasons · 36000 decisions · 144000 scored answers · 12 negatives · 11 resets")
    println("| Episode | Interaction | Last step |")
    println("| --- | --- | --- |")
    for ((site, total) in top) println("| ${site.episode} | ${site.interaction} | $total |")
}
