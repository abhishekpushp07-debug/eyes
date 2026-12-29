package studio.surfaces

import studio.apps.files.scan.*
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.Decision
import studio.engine.director.RealtimeRun.Rate
import studio.engine.director.StoryInstant
import studio.kernel.AssetId
import studio.script.model.ir.DocMeta
import studio.script.model.ir.Document
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as NoAnswer
import studio.script.model.ir.Page
import studio.script.model.ir.Row
import studio.script.model.ir.Target as Answer
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.answer.PaperEntry
import studio.surfaces.answer.answerScan
import studio.surfaces.answer.openPaper

private enum class Change { HOST, REPUBLISH, PAGE, PAGE_AT_DEADLINE }

fun main() {
    val first = Page(listOf(Row(listOf("A"))))
    val next = Page(listOf(Row(listOf("B")), Row(listOf("C"))))
    val doc = Document("d", "register", listOf(first, next), DocMeta())
    val regions = listOf(Region(0.0, 0.0, 1.0, 0.5), Region(0.0, 0.5, 1.0, 1.0))
    val lines = ScanLines(doc, 2, regions)
    val file = AssetId("sheet")
    val line = Answer.Line(file, 3)
    val options = listOf(line, NoAnswer)
    val stale = PaperEntry(file, doc)
    val revoked = checkNotNull(stale.openPaper(options, "DONE", {}) { error("removed") })
    val original = checkNotNull(revoked.bind())
    check(original.tap(line))
    val captured = checkNotNull(original.bar)
    stale.publish(null)
    check(!captured.onConfirmed() && stale.openPaper(options, "DONE", {}) { true } == null)
    stale.publish(doc)
    check(!revoked.open && !captured.onConfirmed() && revoked.replace({}, { true }) == null)

    var cases = 0
    for (change in Change.entries)
    for (close in listOf(false, true)) for (pause in listOf(false, true)) for (reader in listOf(false, true)) {
        val timeout = change == Change.PAGE_AT_DEADLINE
        val duration = if (timeout) 599L else 2000L
        val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
        val first = checkNotNull(run.restore(run.checkpoint(), 0))
        check(first.open(0, 7, duration, options.size) && first.change(100, Rate.Extended))
        val misses = mutableListOf<Answer>()
        val entry = PaperEntry(file, doc)
        val paper = checkNotNull(entry.openPaper(options, "DONE", misses::add) { error("old submit") })
        val page = checkNotNull(paper.bind())
        val viewer = page.answerScan(entry, lines, "image", false)
        check(viewer.tap(0.5, 0.25) && page.bar == null && misses == listOf(Answer.Line(file, 2)))
        val row = LogRowTarget(file, 3)
        check(page.tap(row) && page.bar == null && misses.size == 2 && misses.last() == row)
        check(viewer.tap(0.5, 0.5) && page.bar?.target == line)
        if (close) check(page.requestClose() && page.requestClose())
        val pending = checkNotNull(page.bar)
        val old = FinalAnswer(true, "WARN", screenReader = reader) { page.bar }
        val hold = if (reader) {
            check(old.press(pending, pending.onConfirmed) && old.armed)
            null
        } else checkNotNull(old.down(pending, 0, { error("old tick") }, pending.onConfirmed)).also {
            check(!old.advance(it, 399))
        }
        check(first.tick(399))
        val saved = if (pause) {
            page.pause()
            checkNotNull(first.pause(399))
        } else run.checkpoint()
        val now = if (pause) 900_399L else 399L
        val host = checkNotNull(run.restore(saved, now))
        check(!run.current(first) && !first.choose(now, 7, 0) && run.current(host))
        check(run.history() == listOf(RealtimeRun.Edit(0, Rate.Standard), RealtimeRun.Edit(100, Rate.Extended)))
        check(host.fuse(now, 7)?.remainingUnits == duration * 6 - 1198)
        var start = now
        val fresh = checkNotNull(paper.replace(misses::add) { target ->
            host.choose(start + 400, 7, options.indexOf(target))
        })
        val back = checkNotNull(fresh.bind())
        val returned = back.answerScan(entry, lines, "image", false)
        check(returned.select(lines.lines.last().target))
        val answer = checkNotNull(back.bar)
        check(answer !== pending && answer.target == pending.target && (answer.prompt != null) == close)
        val wrongFile = back.answerScan(PaperEntry(AssetId("other"), doc), lines, "image", false)
        val wrongDoc = back.answerScan(entry, ScanLines(doc.copy(), 2, regions), "image", false)
        for (other in listOf(wrongFile, wrongDoc)) {
            check(other.tap(0.5, 0.5) && other.available().isEmpty() && !other.perform(LineAction.ANSWER))
        }
        check(!back.tap(Answer.File(file)) && !back.tap(NoAnswer) && back.bar === answer)
        check(!viewer.perform(LineAction.ANSWER) && misses.size == 2)
        if (hold == null) check(!old.press(pending, pending.onConfirmed)) else check(!old.advance(hold, 400))
        old.depart()
        check(back.bar === answer && run.journal().isEmpty() && run.checkpoint().activeMs == 399L)
        var owner = fresh
        var live = back
        var preview = answer
        if (change != Change.HOST) {
            val control = FinalAnswer(true, "WARN", screenReader = reader) { back.bar }
            val ticket = if (reader) {
                check(control.press(answer, answer.onConfirmed) && control.armed)
                null
            } else checkNotNull(control.down(answer, now, { error("stale tick") }, answer.onConfirmed)).also {
                check(!control.advance(it, now + 399))
            }
            start += 399
            if (change == Change.REPUBLISH) {
                check(host.tick(start))
                val updated = doc.copy()
                entry.publish(updated)
                check(!fresh.open && fresh.replace({}, { true }) == null && fresh.bind() == null)
                check(back.bar == null && !back.tap(line) && !back.requestClose())
                owner = checkNotNull(entry.openPaper(options, "DONE", misses::add) { target ->
                    host.choose(start + 400, 7, options.indexOf(target))
                })
                live = checkNotNull(owner.bind())
                check(live.bar == null && live.answerScan(entry, lines, "image", false).tap(0.5, 0.5))
                check(live.bar == null && !answer.onConfirmed())
                val scan = live.answerScan(entry, ScanLines(updated, 2, regions), "image", false)
                check(scan.tap(0.5, 0.5) && live.bar?.target == line)
                if (close) check(live.requestClose())
            } else {
                check(host.change(now + 1, Rate.DoubleTime))
                check(host.fuse(start, 7)?.remainingUnits == duration * 6 - 2394)
                val firstPage = ScanLines(doc, 1, listOf(Region(0.0, 0.0, 1.0, 1.0)))
                val visible = back.answerScan(entry, firstPage, "image", false)
                val shown = checkNotNull(back.bar)
                check(shown !== answer && shown.target == answer.target && shown.prompt == answer.prompt)
                back.cancelClose(answer)
                check(back.bar === shown && visible.select(firstPage.lines.single().target))
                if (close) back.cancelClose(shown)
                check(back.bar?.target == line && visible.available() == setOf(LineAction.ANSWER))
                check(returned.available().isEmpty() && !returned.perform(LineAction.ANSWER))
                if (close) check(back.requestClose())
            }
            check(!answer.onConfirmed() && !pending.onConfirmed())
            if (ticket == null) check(!control.press(answer, answer.onConfirmed))
            else check(!control.advance(ticket, start + 1))
            check(run.journal().isEmpty() && misses.size == 2)
            preview = checkNotNull(live.bar)
        }
        val bar = FinalAnswer(true, "WARN", screenReader = reader) { live.bar }
        if (reader) {
            check(bar.press(preview, preview.onConfirmed) && run.journal().isEmpty())
            check(bar.press(preview, preview.onConfirmed) == !timeout)
        } else {
            var ticks = 0
            val current = checkNotNull(bar.down(preview, start, { ticks++ }, preview.onConfirmed))
            check(!bar.advance(current, start + 399) && ticks == 0 && run.journal().isEmpty())
            check(bar.advance(current, start + 400) == !timeout && ticks == if (timeout) 0 else 1)
            check(!bar.advance(current, start + 401))
        }
        val receipt = run.journal().single() as Decision
        val option = if (timeout) null else if (close) 1 else 0
        check(receipt == Decision(7, if (change == Change.HOST) 799 else 1198, option))
        check(!first.consume(receipt) && !host.consume(receipt.copy()))
        check(host.consume(receipt) && !host.consume(receipt))
        if (timeout) live.pause() else check(!owner.open)
        check(live.bar == null && !preview.onConfirmed() && !bar.press(preview, preview.onConfirmed))
        cases++
    }
    check(cases == 32)
    println("P33.14 linked ScanPage + FinalAnswer, $cases transfers, 8 republishes, 16 page turns, 8 expiry ties")
}
