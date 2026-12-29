package studio.surfaces

import studio.surfaces.clock.ClockModel
import studio.surfaces.clock.ClockSurface
import studio.surfaces.compare.CompareState
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.cross.CrossState
import studio.surfaces.touch.TapTwin
import studio.surfaces.touch.TapTwin.Interval.Step
import studio.surfaces.touch.TapTwin.Picture.*

private fun intervals() {
    val model = ClockModel(linkedMapOf("A" to 10L, "B" to 30L, "C" to 10L, "D" to 0L))
    val rows = model.statements
    for ((a, from) in rows.withIndex()) for ((b, to) in rows.withIndex()) {
        val drag = ClockSurface(model)
        val expected = mutableListOf<LongRange>()
        check(drag.begin(from) && drag.finish(to, expected::add))
        val taps = TapTwin.Interval(model)
        for ((back, next, chosen) in listOf(
            Triple(Step.StartBack, Step.StartNext, a), Triple(Step.EndBack, Step.EndNext, b)
        )) {
            check(!taps.enabled(back) && !taps.step(back))
            repeat(rows.lastIndex) { check(taps.step(next)) }
            check(!taps.enabled(next) && !taps.step(next))
            repeat(rows.lastIndex - chosen) { check(taps.step(back)) }
        }
        check(taps.start == from && taps.end == to)
        val sent = mutableListOf<LongRange>()
        check(taps.submit {
            check(!taps.submit(sent::add))
            sent.add(it)
        })
        check(sent.single() == expected.single() && !taps.canSubmit)
        check(Step.entries.none { taps.step(it) })
    }
    val empty = TapTwin.Interval(ClockModel<String>(emptyMap()))
    check(!empty.canSubmit && empty.start == null && empty.end == null && Step.entries.none { empty.enabled(it) })
    val single = TapTwin.Interval(ClockModel(mapOf("A" to 10L)))
    check(single.canSubmit && Step.entries.none { single.step(it) })
    single.close()
    check(!single.submit { error("retired interval") })
}

// Test only the callback boundary. FillState owns values and signed status in the ledger app.
private fun dayPage() {
    val chips = listOf("A", "B", "?")
    var draft = listOf<String?>(null, "A", null)
    var signed = false
    val writes = mutableListOf<Pair<String, Int>>()
    val taps = TapTwin.Page(chips, { draft.takeUnless { signed } }) { word, index ->
        writes.add(word to index)
        draft = draft.mapIndexed { i, value -> if (i == index) word else value }
    }
    fun pick(i: Int) = checkNotNull(taps.chip(i, draft))
    for (chip in chips.indices) for (blank in draft.indices) {
        val before = draft
        val item = pick(chip)
        check(before === draft && taps.blank(item, blank) && !taps.blank(item, blank))
        check(writes.last() == chips[chip] to blank)
        check(draft == before.toMutableList().apply { set(blank, chips[chip]) })
        check(taps.chip(chip, before) == null)
    }
    check(draft == listOf("?", "?", "?") && writes.size == 9)
    check(taps.chip(-1, draft) == null && taps.chip(chips.size, draft) == null)
    val one = pick(1)
    val two = pick(2)
    taps.cancel(one)
    check(!taps.blank(one, 0) && taps.blank(two, 0))
    val old = pick(1)
    draft = draft.toList()
    check(!taps.blank(old, 1))
    val canceled = pick(0)
    taps.cancel(canceled)
    check(!taps.blank(canceled, 1))
    val invalid = pick(0)
    check(!taps.blank(invalid, -1) && !taps.blank(invalid, 0))
    val waiting = pick(0)
    signed = true
    check(taps.chip(0, draft) == null && !taps.blank(waiting, 0))
    signed = false
    val retired = pick(0)
    taps.close()
    check(taps.chip(0, draft) == null && !taps.blank(retired, 0) && writes.size == 10)
}

private fun board(size: Int): CrossState<String, String> {
    val state = CrossState<String, String>(listOf("1"), setOf(2, size))
    for (i in 0 until size) check(state.order.set(i, listOf("a", "b", "a", "c")[i]))
    return state
}

// Same synthetic builders as Book 1 CrossStateTest. Only the board can commit.
private fun submit(state: CrossState<String, String>): String {
    val sent = mutableListOf<String>()
    check(state.commit({ it.joinToString("+") }, { claim, evidence -> "$claim/$evidence" }, sent::add))
    return sent.single()
}

private fun positions() {
    var cases = 0
    for (size in 2..4) for (from in 0 until size) for (to in 0 until size) {
        val direct = board(size)
        val clicked = board(size)
        val order = clicked.order
        val taps = TapTwin.Order(order)
        val revision = order.revision
        val pick = checkNotNull(taps.item(from, revision))
        check(order.revision == revision)
        check(direct.order.move(from, to) && taps.slot(pick, to))
        check(!taps.slot(pick, 0) && !taps.remove(pick))
        check(order.filled == direct.order.filled && order.revision == direct.order.revision)
        check((0 until size).all { order.identity(it) == direct.order.identity(it) })
        check(submit(clicked) == submit(direct))
        cases++
    }
    check(cases == 29)
}

private fun staleActions() {
    val state = board(4)
    val row = state.order
    val taps = TapTwin.Order(row)
    fun item(i: Int) = checkNotNull(taps.item(i, row.revision))
    val first = item(2)
    val second = item(2)
    taps.cancel(first)
    check(!taps.slot(first, 0) && taps.remove(second))
    check(!state.canCommit && taps.item(3, row.revision) == null)
    check(taps.remove(item(1)) && state.canCommit)
    val canceled = item(0)
    taps.cancel(canceled)
    check(!taps.slot(canceled, 1))
    val changed = item(0)
    check(row.set(0, "a"))
    check(taps.item(0, changed.revision) == null && !taps.slot(changed, 1))
    val invalid = item(0)
    check(!taps.slot(invalid, 4) && !taps.slot(invalid, 1))
    val pending = item(1)
    check(submit(state) == "1/a+c")
    check(taps.item(1, row.revision) == null)
    state.retry()
    check(!taps.slot(pending, 0))
    val retired = item(1)
    taps.close()
    check(!taps.remove(retired) && taps.item(1, row.revision) == null)
    check(row.filled == listOf("a", "c"))
}

private fun divider() {
    val view = CompareState()
    val direct = CompareState()
    fun click(button: TapTwin.Divider): Boolean = button.tap(view.divider) {
        val old = view.divider
        view.move(it)
        old != view.divider
    }
    repeat(12) {
        direct.move(direct.divider - 0.05f)
        click(TapTwin.Divider.Left)
        check(view.earlierClip == direct.earlierClip)
    }
    check(view.divider == 0f && !click(TapTwin.Divider.Left))
    repeat(22) {
        direct.move(direct.divider + 0.05f)
        click(TapTwin.Divider.Right)
        check(view.earlierClip == direct.earlierClip)
    }
    check(view.divider == 1f && !click(TapTwin.Divider.Right))
    check(!TapTwin.Divider.Left.tap(Float.NaN) { error("Invalid fraction reached Wipe") })
}

private fun picture() {
    val fit = SharedTransform(1f, ImagePoint(0f, 0f))
    val centre = ImagePoint(0.5f, 0.5f)
    var view = fit
    fun click(button: TapTwin.Picture) {
        view = button.tap(view, 3f, 0.25f)
    }
    for (button in listOf(Left, Right, Up, Down, Out)) {
        click(button)
        check(view == fit)
    }
    click(In)
    click(Left)
    click(Down)
    val direct = SharedTransform(2f, ImagePoint(-0.25f, 0.25f))
    check(view == direct && view.image(centre) == ImagePoint(0.625f, 0.375f))
    click(In)
    click(In)
    check(view.scale == 3f && view.image(centre) == direct.image(centre))
    repeat(10) {
        click(Right)
        click(Up)
    }
    check(view.pan == ImagePoint(1f, -1f))
    check(view.image(ImagePoint(0f, 1f)) == ImagePoint(0f, 1f))
    click(Out)
    check(view == SharedTransform(1.5f, ImagePoint(0.25f, -0.25f)))
    click(Out)
    check(view == fit)
    for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 0f)) {
        check(In.tap(view, invalid, 0.25f) === view && In.tap(view, 3f, invalid) === view)
    }
}

fun main() {
    intervals()
    dayPage()
    println("16 clock interval submissions matched begin/finish, 9 ledger callback pairs and stale actions passed")
    positions()
    staleActions()
    divider()
    picture()
    println("Four picture arrows, zoom buttons, centre and edge image coordinates, clamps and invalid input passed")
    println("29 order comparisons including commits, stale selections, removal, retry, 34 divider comparisons passed")
}
