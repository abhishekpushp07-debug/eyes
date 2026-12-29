package studio.surfaces

import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Decision
import studio.engine.director.RealtimeRun.Rate
import studio.engine.director.StoryInstant
import studio.surfaces.answer.PaperAnswer

private sealed interface Target {
    data class Row(val document: String, val index: Int) : Target
    data class Line(val document: String, val index: Int) : Target
    data object Nothing : Target
    data object Other : Target
}

// Synthetic P32.11 driver. The real bar owns gesture timing.
private fun PaperAnswer.Bar<Target>.hold(ms: Int) = ms >= 400 && onConfirmed()

private fun restoredBar(
    fresh: PaperAnswer<Target>, page: PaperAnswer<Target>.Page, pending: PaperAnswer.Bar<Target>,
    expected: Target, misses: List<Target>
): PaperAnswer.Bar<Target> {
    val current = checkNotNull(fresh.bind())
    val bar = checkNotNull(current.bar)
    check(bar !== pending && bar.target == pending.target && bar.prompt == pending.prompt)
    page.pause()
    current.cancelClose(pending)
    check(current.bar === bar && !pending.hold(400) && !page.tap(expected) && !page.requestClose())
    when (expected) {
        is Target.Row -> current.cancelClose(bar)
        is Target.Line -> {
            val miss = Target.Line("d", 2)
            check(current.tap(miss) && misses == listOf(miss) && current.bar == null)
            check(current.tap(expected))
        }
        Target.Nothing -> check(current.requestClose() && current.bar === bar)
        Target.Other -> error("Unexpected target")
    }
    return checkNotNull(current.bar)
}

private fun controllerReturn(): Int {
    val row = Target.Row("d", 3)
    val line = Target.Line("d", 1)
    val none = Target.Nothing
    val options = listOf(row, line, none)
    var decisions = 0
    for (pause in listOf(false, true)) for (expected in options) {
        val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
        val first = checkNotNull(run.restore(run.checkpoint(), 0))
        check(first.open(0, 7, 2_000, options.size) && first.change(100, Rate.Extended))
        val old = checkNotNull(PaperAnswer.open(options, none, "LEX_DONE", { "d" },
            { error("Old miss") }, { error("Old submit") }))
        val page = checkNotNull(old.bind())
        check(page.tap(if (expected == line) line else row))
        if (expected != line) check(page.requestClose())
        val pending = checkNotNull(page.bar)
        check(!pending.hold(399) && first.tick(399))
        val checkpoint = if (pause) {
            page.pause()
            checkNotNull(first.pause(399))
        } else run.checkpoint()
        // No director samples during recap, resume notice or heading.
        val now = if (pause) 900_399L else 399L
        val selected = checkNotNull(run.restore(checkpoint, now))
        check(!first.tick(now + 10_000) && selected.prompt(now, 7)?.ageMs == 399L)
        val misses = mutableListOf<Target>()
        lateinit var fresh: PaperAnswer<Target>
        fresh = checkNotNull(old.replace(misses::add) { target ->
            check(fresh.replace({}, { true }) == null && target == expected)
            selected.choose(now + 400, 7, options.indexOf(target))
        })
        check(!old.open && old.bind() == null && old.replace({}, { true }) == null)
        val answer = restoredBar(fresh, page, pending, expected, misses)
        check(answer.target == expected && !answer.hold(399) && run.journal().isEmpty())
        check(answer.hold(400) && !answer.hold(400) && fresh.replace({}, { true }) == null)
        val receipt = run.journal().single() as Decision
        check(receipt == Decision(7, 799, options.indexOf(expected)))
        check(selected.consume(receipt) && !selected.consume(receipt))
        decisions++
    }
    return decisions
}

fun main() {
    val sent = mutableListOf<Target>()
    val misses = mutableListOf<Target>()
    val row = Target.Row("d", 3)
    val line = Target.Line("d", 1)
    val elsewhere = Target.Row("e", 3)
    val none = Target.Nothing
    val lexicon = "LEX_DONE"
    fun open(vararg options: Target) = PaperAnswer.open(options.toList(), none, lexicon, {
        when (it) {
            is Target.Row -> it.document
            is Target.Line -> it.document
            else -> null
        }
    }, misses::add, sent::add)
    check(open(row, elsewhere) == null && open(row, Target.Other) == null && open(none) == null)

    val question = checkNotNull(open(row, line, none))
    val page = checkNotNull(question.bind())
    check(question.document == "d" && page.bar == null)
    page.tap(elsewhere)
    check(page.bar == null && misses.isEmpty())
    page.tap(row)
    val first = checkNotNull(page.bar)
    check(first.target == row && first.prompt == null)
    check(!first.hold(399))
    page.tap(Target.Row("d", 9))
    check(page.bar == null && misses == listOf(Target.Row("d", 9)))
    page.tap(row)
    check(!first.hold(400))
    check(sent.isEmpty())
    val current = checkNotNull(page.bar)
    check(current.hold(400))
    check(!current.hold(401))
    check(sent == listOf(row) && !question.open && question.bind() == null)

    sent.clear()
    val closing = checkNotNull(open(row, line, none))
    val front = checkNotNull(closing.bind())
    front.tap(row)
    val beforeClose = checkNotNull(front.bar)
    check(front.requestClose())
    val prompt = checkNotNull(front.bar)
    check(prompt.prompt == lexicon && prompt.target == none && front.requestClose() && front.bar === prompt)
    check(!front.tap(row) && !beforeClose.onConfirmed())
    front.cancelClose(prompt)
    check(!prompt.onConfirmed())
    check(front.bar?.target == row && sent.isEmpty())
    check(front.tap(line) && front.bar?.target == line)
    check(front.requestClose())
    val back = checkNotNull(front.bar)
    front.cancelClose(prompt)
    check(back.prompt == lexicon && front.bar === back)
    check(!back.hold(399))
    check(sent.isEmpty())
    check(back.hold(400))
    check(sent == listOf(none))

    sent.clear()
    val retained = checkNotNull(open(line, none))
    val old = checkNotNull(retained.bind())
    old.tap(line)
    val held = checkNotNull(old.bar)
    old.pause()
    check(!held.onConfirmed())
    val resumed = checkNotNull(retained.bind())
    check(retained.open && resumed.bar?.target == line && sent.isEmpty())
    check(resumed.requestClose())
    val stale = checkNotNull(resumed.bar)
    val replacement = checkNotNull(retained.bind())
    check(resumed.bar == null && !stale.onConfirmed())
    resumed.pause()
    check(replacement.bar?.prompt == lexicon && retained.open && sent.isEmpty())
    replacement.cancelClose(stale)
    replacement.cancelClose(checkNotNull(replacement.bar))
    check(checkNotNull(replacement.bar).onConfirmed())
    check(sent == listOf(line))
    val ordinary = checkNotNull(open(row)?.bind())
    check(!ordinary.requestClose() && ordinary.bar == null)
    for (target in listOf(line, none)) {
        var attempts = 0
        lateinit var paper: PaperAnswer<Target>
        lateinit var host: PaperAnswer<Target>.Page
        paper = checkNotNull(PaperAnswer.open(listOf(line, none), none, lexicon, { "d" }, {}) {
            val bar = checkNotNull(host.bar)
            check(it == target && !bar.onConfirmed() && paper.bind() == null)
            check(paper.replace({}, { true }) == null)
            check(!host.tap(line) && host.requestClose())
            host.cancelClose(bar)
            check(host.bar === bar)
            ++attempts == 2
        })
        host = checkNotNull(paper.bind())
        check(host.tap(line))
        if (target == none) check(host.requestClose())
        val shown = checkNotNull(host.bar)
        check(!shown.onConfirmed() && host.bar === shown && paper.open)
        check(shown.onConfirmed() && !paper.open && host.bar == null)
        check(!shown.onConfirmed() && attempts == 2)
    }
    val decisions = controllerReturn()
    check(decisions == 6)
    println("P33.14 synthetic selection, prompt identity, refusal, retry and $decisions controller transfers with receipts")
}
