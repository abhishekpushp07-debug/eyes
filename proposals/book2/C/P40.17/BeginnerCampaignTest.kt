package studio.sim

import studio.engine.query.HelpStats
import studio.engine.query.StuckFacts
import studio.script.model.Skill
import studio.script.model.guidance.Interaction
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord
import studio.script.model.of
import studio.surfaces.guide.CoachContext
import studio.surfaces.guide.CoachPolicy
import studio.surfaces.guide.HintLadder
import studio.surfaces.guide.HintPlace
import studio.surfaces.guide.ShapeHint
import studio.surfaces.tool.ToolFallback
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

private val decision = Question(Site(1, 0), null, emptyList(), 0, 0, emptyList())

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
    attempt(decision, choices + Option(8, false))
    attempt(decision, emptyList())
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

private fun borrowedInputs() {
    var live = true
    val offered = object : AbstractList<Option>() {
        override val size = 1
        override fun get(index: Int): Option {
            live = false
            return choices.first()
        }
    }
    val stale = runCatching {
        BeginnerPolicy(Rng(7)).answer(decision, { throw AssertionError("Stale choice") }, { live }) { offered }
    }
    check(!live && stale.exceptionOrNull() is IllegalStateException)

    val counts = BeginnerCounts()
    val receipt = BeginnerCounts.Receipt(scored.site, 0, 3, 12_000, ladder, true)
    val route = listOf(scored)
    val delivered = object : AbstractList<BeginnerCounts.Receipt>() {
        override val size = 1
        var reads = 0
        override fun get(index: Int): BeginnerCounts.Receipt {
            check(++reads == 1)
            counts.recordEpisode(0, 1, route, listOf(receipt))
            return receipt
        }
    }
    val duplicate = runCatching { counts.recordEpisode(0, 1, route, delivered) }
    check(duplicate.exceptionOrNull() is IllegalArgumentException && delivered.reads == 1)
    check(counts.shares() == mapOf(scored.site to BeginnerCounts.Share(1, 1)))
}

private fun invalidReceipts() {
    val counts = BeginnerCounts()
    val next = scored.copy(occurrence = 1)
    val first = BeginnerCounts.Receipt(scored.site, 0, 3, 12_000, ladder, true)
    val second = first.copy(occurrence = 1)
    fun record(vararg receipts: BeginnerCounts.Receipt) =
        counts.recordEpisode(0, 1, listOf(scored, next), receipts.toList())
    check(runCatching { record(first) }.exceptionOrNull() is IllegalArgumentException)
    for (bad in listOf(
        first, second.copy(site = Site(2, 1)), second.copy(occurrence = 2), second.copy(misses = 2),
        second.copy(elapsedMs = 11_999), second.copy(optionsUsed = false), second.copy(steps = ladder.drop(1))
    )) check(runCatching { record(first, bad) }.exceptionOrNull() is IllegalArgumentException)
    for (q in listOf(
        scored.copy(ladder = ladder + Step.Options), scored.copy(missLimit = -1),
        scored.copy(waitMs = -1), decision.copy(ladder = listOf(Step.Options))
    )) {
        val row = first.copy(site = q.site, misses = q.missLimit, elapsedMs = q.waitMs,
            steps = if (q.form == null) emptyList() else q.ladder)
        check(runCatching { counts.recordEpisode(0, 1, listOf(q), listOf(row)) }
            .exceptionOrNull() is IllegalArgumentException)
    }
    check(counts.shares().isEmpty())
    record(first, second)
    check(runCatching { record(first, second) }.exceptionOrNull() is IllegalArgumentException)
    check(counts.shares().getValue(scored.site) == BeginnerCounts.Share(2, 2))
}

private val logRow = Interaction(Interaction.Kind.Search, setOf(Form.LogRow))
private val logHint = ShapeHint(KindWord.WrittenLine, place = HintPlace(3, "A", PlaceWord.Conversation, "C"))

/** Exercise the actual ladder request gate, including a second tap on every retired page. */
private fun take(
    sheet: HintLadder, stats: HelpStats, visit: HelpStats.Visit, now: Long, facts: StuckFacts, move: Move.Hint
) {
    var sent = 0
    val page = checkNotNull(sheet.page(facts) { hint ->
        check(++sent == 1 && hint.interaction == visit.interaction && hint.occurrence == visit.occurrence)
        check(hint.ordinal == move.ordinal && hint.kind.name == move.step.name)
        stats.accept(visit, hint.ordinal, HelpStats.Kind.valueOf(hint.kind.name), now).also { check(it) }
    })
    val tap = checkNotNull(page.request)
    tap()
    tap()
    check(sent == 1)
}
private fun play(
    q: Question, policy: BeginnerPolicy, stats: HelpStats, start: Long, shown: MutableSet<Skill>
): Int {
    val visit = HelpStats.Visit(q.site.interaction, q.occurrence)
    check(stats.open(visit, start))
    val bound = q.candidates.isNotEmpty()
    val sheet = HintLadder(
        visit.interaction, visit.occurrence, listOf("W1", "W2"), logHint.takeIf { bound }, bound,
        if (bound) ToolFallback.AfterMisses(3) else ToolFallback.Always, prompt = q
    )
    var facts = StuckFacts(0, 0, 0, 0, 0)
    var answer: Int? = null
    var coached = false
    policy.answer(q, { move ->
        when (move) {
            is Move.Miss -> {
                check(move.id == 4 && facts.waitingMs == 0L)
                facts = facts.copy(misses = facts.misses + 1)
            }
            is Move.Wait -> {
                check(facts.misses == q.missLimit && facts.waitingMs == 0L)
                facts = facts.copy(waitingMs = move.ms)
                if (bound) coached = coach(shown, move.ms)
            }
            is Move.Hint -> {
                check(facts.waitingMs == q.waitMs)
                take(sheet, stats, visit, start + facts.waitingMs, facts, move)
                facts = facts.copy(hintSteps = facts.hintSteps + 1)
            }
            is Move.Choose -> {
                check(q.form == null || choices.single { it.id == move.id }.acceptable)
                check(stats.answer(visit, start + facts.waitingMs, facts.misses, q.form != null, coached))
                sheet.close()
                answer = move.id
            }
        }
        true
    }, { answer == null }) {
        check(q.form == null || sheet.page(facts) { error("Unexpected request") }?.remaining == 0)
        choices
    }
    return checkNotNull(answer)
}

private fun coach(shown: MutableSet<Skill>, waited: Long): Boolean {
    val primary = Skill.of(logRow).first()
    check(primary == Skill.Search)
    var count = 0
    val coach = CoachPolicy { count++ }
    val eligible = primary !in shown
    repeat(2) {
        check(coach.visible(CoachContext(waited, stuck = 3), eligible) { shown.add(primary) } == eligible)
    }
    coach.close()
    check(count == if (eligible) 1 else 0)
    return eligible
}

/** Keep the selected run and the route independently of the writer supplying the replay. */
internal class BeginnerEpisode(private val run: Int, private val episode: Int, private val counts: BeginnerCounts) {
    val owner = HelpStats.Run()
    private val route = mutableListOf<Question>()

    fun retain(q: Question): Question {
        val fixed = q.snapshot()
        require(fixed.site.episode == episode && fixed.valid())
        route.add(fixed)
        return fixed
    }

    fun commit(stats: HelpStats) {
        val order = route.map { HelpStats.Visit(it.site.interaction, it.occurrence) }
        check(stats.matches(episode, order, owner))
        val receipts = stats.questions().map { (visit, row) ->
            BeginnerCounts.Receipt(
                Site(episode, visit.interaction), visit.occurrence, row.misses, row.elapsedMs,
                row.steps.map { Step.valueOf(it.name) }, row.optionsUsed
            )
        }
        counts.recordEpisode(run, episode, route, receipts)
    }
}

private fun boundReplay() {
    val counts = BeginnerCounts()
    val replay = BeginnerEpisode(0, 1, counts)
    val mutableSteps = ladder.toMutableList()
    val borrowed = scored.candidates.toMutableList()
    val first = replay.retain(scored.copy(occurrence = 7, ladder = mutableSteps, candidates = borrowed))
    val last = replay.retain(scored.copy(occurrence = 2))
    mutableSteps.clear()
    borrowed.clear()
    check(first.ladder == ladder && first.candidates == scored.candidates)

    fun answer(stats: HelpStats, q: Question, start: Long) {
        val v = HelpStats.Visit(q.site.interaction, q.occurrence)
        check(stats.open(v, start))
        q.ladder.forEachIndexed { i, step -> check(stats.accept(v, i, HelpStats.Kind.valueOf(step.name))) }
        check(stats.answer(v, start + q.waitMs, q.missLimit, true, false))
    }
    fun reject(stats: HelpStats) {
        check(runCatching { replay.commit(stats) }.exceptionOrNull() is IllegalStateException)
        check(counts.shares().isEmpty())
    }
    for (owner in listOf(null, HelpStats.Run())) {
        val peer = HelpStats(1, owner)
        answer(peer, first, 0)
        answer(peer, last, first.waitMs)
        reject(peer)
    }
    val writer = HelpStats(1, replay.owner)
    answer(writer, first, 0)
    reject(writer)
    answer(writer, last, first.waitMs)
    replay.commit(writer)
    check(runCatching { replay.commit(writer) }.exceptionOrNull() is IllegalArgumentException)
    check(counts.shares()[first.site] == BeginnerCounts.Share(2, 2))
    check(counts.steps(first.site).values.toList() == List(5) { 2 })

    val reverse = BeginnerEpisode(1, 1, counts)
    reverse.retain(first)
    reverse.retain(last)
    val wrong = HelpStats(1, reverse.owner)
    answer(wrong, last, 0)
    answer(wrong, first, first.waitMs)
    check(runCatching { reverse.commit(wrong) }.exceptionOrNull() is IllegalStateException)
    check(counts.shares()[first.site] == BeginnerCounts.Share(2, 2))
    println("P40.17 bound replay · unbound, peer, partial, reordered and duplicate rejected · 2 ordered visits")
}

private fun totals(stats: HelpStats) {
    val totals = stats.totals()
    check(totals.options == 4 && totals.misses == 9L && totals.elapsedMs == 48_000L)
    check(totals.coaches == if (stats.episode == 1) 1 else 0)
    check(totals.steps.values.sum() == 16 && totals.steps[HelpStats.Kind.Options] == 4)
}

internal fun beginnerCampaign(seasons: Int): BeginnerCounts {
    val counts = BeginnerCounts()
    val decisions = mutableSetOf<Int>()
    val answers = mutableSetOf<Int>()
    val root = Rng(40_017)
    repeat(seasons) { run ->
        val season = root.fork(run.toString())
        val shown = mutableSetOf<Skill>()
        var carry = 0
        for (episode in 1..6) {
            val replay = BeginnerEpisode(run, episode, counts)
            val stats = HelpStats(episode, replay.owner)
            val policy = BeginnerPolicy(season.fork(episode.toString()))
            val statsDecision = replay.retain(decision.copy(site = Site(episode, 0)))
            val selected = play(statsDecision, policy, stats, 0, shown)
            decisions += selected
            carry = (carry + selected) % 3
            for ((index, id) in listOf(1, 2, 3, 4 + carry).withIndex()) {
                val levelZero = id == 2
                val q = replay.retain(scored.copy(
                    site = Site(episode, id), missLimit = if (levelZero) 0 else 3,
                    candidates = if (levelZero) emptyList() else scored.candidates,
                    ladder = if (levelZero) listOf(Step.Options) else ladder,
                    occurrence = index + 1L
                ))
                answers += play(q, policy, stats, index * q.waitMs, shown)
            }
            totals(stats)
            replay.commit(stats)
        }
        check(shown == setOf(Skill.Search))
    }
    check(decisions == setOf(7, 8, 9) && answers == setOf(8, 9))
    return counts
}

fun main() {
    failures()
    replacements()
    invalidReceipts()
    borrowedInputs()
    boundReplay()
    val counts = beginnerCampaign(6_000)
    val shares = counts.shares()
    check(shares.values.sumOf { it.visits } == 180_000)
    check(shares.values.sumOf { it.lastSteps } == 144_000)
    for (episode in 1..6) {
        check(counts.steps(Site(episode, 0)).isEmpty())
        check(counts.steps(Site(episode, 1)).values.toList() == List(5) { 6_000 })
        check((4..6).sumOf { counts.steps(Site(episode, it)).getValue(BeginnerCounts.Taken(4, Step.Options)) } == 6_000)
    }
    val top = counts.topTwenty()
    check(top.size == 20 && top.first() == Site(1, 1) to 6_000 && top[18].second < 6_000)
    println("P40.17 synthetic only · 6000 seasons · 36000 decisions · 144000 scored answers · 12 negatives · 11 resets")
    println("576000 accepted hints with repeat taps · 6000 Search demonstrations · 13 rejected receipt joins")
    println("| Episode | Interaction | Last step |")
    println("| --- | --- | --- |")
    for ((site, total) in top) println("| ${site.episode} | ${site.interaction} | $total |")
}
