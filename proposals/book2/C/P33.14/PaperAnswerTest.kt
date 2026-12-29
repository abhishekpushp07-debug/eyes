package studio.surfaces

import studio.surfaces.answer.PaperAnswer

private sealed interface Target {
    data class Row(val document: String, val index: Int) : Target
    data class Line(val document: String, val index: Int) : Target
    data object Nothing : Target
    data object Other : Target
}

// Synthetic P32.11 driver. The real bar owns gesture timing.
private fun PaperAnswer.Bar<Target>.hold(ms: Int) {
    if (ms >= 400) onConfirmed()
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
    first.hold(399)
    page.tap(Target.Row("d", 9))
    check(page.bar == null && misses == listOf(Target.Row("d", 9)))
    page.tap(row)
    first.hold(400)
    check(sent.isEmpty())
    val current = checkNotNull(page.bar)
    current.hold(400)
    current.hold(401)
    check(sent == listOf(row) && !question.open && question.bind() == null)

    sent.clear()
    val closing = checkNotNull(open(row, none))
    val front = checkNotNull(closing.bind())
    front.tap(row)
    val beforeClose = checkNotNull(front.bar)
    check(front.requestClose())
    val prompt = checkNotNull(front.bar)
    check(prompt.prompt == lexicon && prompt.target == none && front.requestClose() && front.bar === prompt)
    front.tap(row)
    beforeClose.onConfirmed()
    front.cancelClose()
    prompt.onConfirmed()
    check(front.bar?.target == row && sent.isEmpty())
    check(front.requestClose())
    val back = checkNotNull(front.bar)
    check(back.prompt == lexicon)
    back.hold(399)
    check(sent.isEmpty())
    back.hold(400)
    check(sent == listOf(none))

    sent.clear()
    val retained = checkNotNull(open(line, none))
    val old = checkNotNull(retained.bind())
    old.tap(line)
    val held = checkNotNull(old.bar)
    old.pause()
    held.onConfirmed()
    val resumed = checkNotNull(retained.bind())
    check(retained.open && resumed.bar?.target == line && sent.isEmpty())
    check(resumed.requestClose())
    val stale = checkNotNull(resumed.bar)
    val replacement = checkNotNull(retained.bind())
    resumed.pause()
    stale.onConfirmed()
    check(replacement.bar?.prompt == lexicon && retained.open && sent.isEmpty())
    replacement.cancelClose()
    checkNotNull(replacement.bar).onConfirmed()
    check(sent == listOf(line))
    val ordinary = checkNotNull(open(row)?.bind())
    check(!ordinary.requestClose() && ordinary.bar == null)
    println("P33.14 synthetic row, line, miss, close/back, cancel, pause, replacement and one-shot confirmation")
}
