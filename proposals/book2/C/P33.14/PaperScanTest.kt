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
    for (republish in listOf(false, true))
    for (close in listOf(false, true)) for (pause in listOf(false, true)) for (reader in listOf(false, true)) {
        val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
        val first = checkNotNull(run.restore(run.checkpoint(), 0))
        check(first.open(0, 7, 2000, options.size) && first.change(100, Rate.Extended))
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
        check(host.fuse(now, 7)?.remainingUnits == 10_802L)
        val fresh = checkNotNull(paper.replace(misses::add) { target ->
            host.choose(now + 400, 7, options.indexOf(target))
        })
        val back = checkNotNull(fresh.bind())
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
        var start = now
        if (republish) {
            val control = FinalAnswer(true, "WARN", screenReader = reader) { back.bar }
            val ticket = if (reader) {
                check(control.press(answer, answer.onConfirmed) && control.armed)
                null
            } else checkNotNull(control.down(answer, now, { error("stale tick") }, answer.onConfirmed)).also {
                check(!control.advance(it, now + 399))
            }
            start += 399
            check(host.tick(start))
            val updated = doc.copy()
            entry.publish(updated)
            check(!fresh.open && fresh.replace({}, { true }) == null && fresh.bind() == null)
            check(back.bar == null && !answer.onConfirmed() && !pending.onConfirmed())
            check(!back.tap(line) && !back.requestClose() && !viewer.perform(LineAction.ANSWER))
            if (ticket == null) check(!control.press(answer, answer.onConfirmed))
            else check(!control.advance(ticket, start + 1))
            check(run.journal().isEmpty() && misses.size == 2)
            owner = checkNotNull(entry.openPaper(options, "DONE", misses::add) { target ->
                host.choose(start + 400, 7, options.indexOf(target))
            })
            live = checkNotNull(owner.bind())
            check(live.bar == null && live.answerScan(entry, lines, "image", false).tap(0.5, 0.5))
            check(live.bar == null && !answer.onConfirmed())
            val scan = live.answerScan(entry, ScanLines(updated, 2, regions), "image", false)
            check(scan.tap(0.5, 0.5) && live.bar?.target == line)
            if (close) check(live.requestClose())
            preview = checkNotNull(live.bar)
        }
        val bar = FinalAnswer(true, "WARN", screenReader = reader) { live.bar }
        if (reader) {
            check(bar.press(preview, preview.onConfirmed) && run.journal().isEmpty())
            check(bar.press(preview, preview.onConfirmed) && !bar.press(preview, preview.onConfirmed))
        } else {
            var ticks = 0
            val current = checkNotNull(bar.down(preview, start, { ticks++ }, preview.onConfirmed))
            check(!bar.advance(current, start + 399) && ticks == 0 && run.journal().isEmpty())
            check(bar.advance(current, start + 400) && ticks == 1 && !bar.advance(current, start + 401))
        }
        val receipt = run.journal().single() as Decision
        check(receipt == Decision(7, if (republish) 1198 else 799, if (close) 1 else 0))
        check(!first.consume(receipt) && !host.consume(receipt.copy()))
        check(host.consume(receipt) && !host.consume(receipt) && !owner.open)
        cases++
    }
    println("P33.14 linked ScanPage + FinalAnswer, $cases Line/Nothing transfers, 8 republished, hold and two-press, one receipt each")
}
