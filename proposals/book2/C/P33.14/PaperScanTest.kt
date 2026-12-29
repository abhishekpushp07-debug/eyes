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
    var cases = 0
    for (close in listOf(false, true)) for (pause in listOf(false, true)) for (reader in listOf(false, true)) {
        val run = RealtimeRun(60_000, StoryInstant(1), emptyList())
        val first = checkNotNull(run.restore(run.checkpoint(), 0))
        check(first.open(0, 7, 2000, options.size) && first.change(100, Rate.Extended))
        val misses = mutableListOf<Answer>()
        val paper = checkNotNull(openPaper(options, "DONE", misses::add) { error("old submit") })
        val page = checkNotNull(paper.bind())
        val viewer = page.answerScan(file, doc, lines, "image", false)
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
        val fresh = checkNotNull(paper.replace(misses::add) { target ->
            host.choose(now + 400, 7, options.indexOf(target))
        })
        val back = checkNotNull(fresh.bind())
        val answer = checkNotNull(back.bar)
        check(answer !== pending && answer.target == pending.target && (answer.prompt != null) == close)
        val wrongFile = back.answerScan(AssetId("other"), doc, lines, "image", false)
        val wrongDoc = back.answerScan(file, doc, ScanLines(doc.copy(), 2, regions), "image", false)
        for (other in listOf(wrongFile, wrongDoc)) {
            check(other.tap(0.5, 0.5) && other.available().isEmpty() && !other.perform(LineAction.ANSWER))
        }
        check(!back.tap(Answer.File(file)) && !back.tap(NoAnswer) && back.bar === answer)
        check(!viewer.perform(LineAction.ANSWER) && misses.size == 2)
        if (hold == null) check(!old.press(pending, pending.onConfirmed)) else check(!old.advance(hold, 400))
        old.depart()
        check(back.bar === answer && run.journal().isEmpty() && run.checkpoint().activeMs == 399L)
        val bar = FinalAnswer(true, "WARN", screenReader = reader) { back.bar }
        if (reader) {
            check(bar.press(answer, answer.onConfirmed) && run.journal().isEmpty())
            check(bar.press(answer, answer.onConfirmed) && !bar.press(answer, answer.onConfirmed))
        } else {
            var ticks = 0
            val current = checkNotNull(bar.down(answer, now, { ticks++ }, answer.onConfirmed))
            check(!bar.advance(current, now + 399) && ticks == 0 && run.journal().isEmpty())
            check(bar.advance(current, now + 400) && ticks == 1 && !bar.advance(current, now + 401))
        }
        val receipt = run.journal().single() as Decision
        check(receipt == Decision(7, 799, if (close) 1 else 0))
        check(host.consume(receipt) && !host.consume(receipt) && !fresh.open)
        cases++
    }
    println("P33.14 linked ScanPage + FinalAnswer, $cases Line/Nothing transfers, hold and two-press, one receipt each")
}
