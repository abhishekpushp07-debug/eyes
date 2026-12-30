package studio.surfaces

import studio.engine.query.GuidanceTable
import studio.engine.query.StuckFacts
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.lexicon.HintWords
import studio.script.model.lexicon.KindWord
import studio.script.model.lexicon.PlaceWord
import studio.surfaces.guide.*
import studio.surfaces.tool.ToolFallback

internal val baseFacts = StuckFacts(0, 0, 0, 0, 0)
internal val group = ShapeHint(KindWord.Group, 3, HintPlace(7, "A7", PlaceWord.Paper, "P8"))
internal val labels = Lexicon(mapOf(
    LexKeys.HINT_TITLE to "Hints",
    LexKeys.HINT_LINK to "Need a nudge?",
    LexKeys.HINT_NEXT to "Show next hint",
    LexKeys.HINT_REMAINING to "Hints remaining: {count}",
    LexKeys.DECISION_SHOW_OPTIONS to "Show options",
))

internal fun HintLadder.view(
    facts: StuckFacts = baseFacts,
    words: HintWords = HintWords(),
    send: (HintTaken) -> Boolean = { true },
) = sheet(facts, GuidanceTable(3), words, labels, send)

private fun presentationChange() {
    val prompt = Any()
    var view: Any? = Any()
    val events = mutableListOf<HintTaken>()
    val ladder = HintLadder(1, 7, emptyList(), group, true, ToolFallback.Never, prompt = prompt)
    fun show(owner: Any = prompt, facts: () -> StuckFacts = { baseFacts.copy(hintSteps = events.size) }) =
        ladder.sheetFor(owner, { view }, facts, GuidanceTable(3), HintWords(), labels) {
            view = Any()
            events.add(it)
        }
    check(show(Any()) { error("Foreign facts") } == null)
    val stale = checkNotNull(show()?.request)
    view = null
    stale()
    check(show() { error("Covered facts") } == null)
    view = Any()
    check(show { view = Any(); baseFacts } == null)
    stale()
    check(events.isEmpty())
    val next = checkNotNull(show()?.request)
    next()
    next()
    check(events.single() == HintTaken(1, 7, 0, HintType.Kind))
    check(show()?.line == HintWords().kind(KindWord.Group, 3))
}

private fun restoredSteps() {
    val prompt = Any()
    val events = mutableListOf<HintTaken>()
    var ladder = HintLadder(9, 13, listOf("W0", "W1"), group, true, ToolFallback.AfterMisses(1), prompt = prompt)
    fun page() = checkNotNull(ladder.page(baseFacts.copy(misses = 1, hintSteps = events.size)) {
        check(ladder.restore(prompt, 9, 13) == null)
        events.add(it)
    })
    fun restore() {
        val old = ladder
        val before = page()
        check(old.restore(Any(), 9, 13) == null)
        check(old.restore(prompt, 8, 13) == null)
        check(old.restore(prompt, 9, 14) == null)
        ladder = checkNotNull(old.restore(prompt, 9, 13))
        check(old.restore(prompt, 9, 13) == null && old.view() == null)
        before.request?.invoke()
        val after = page()
        check(before.current == after.current && before.remaining == after.remaining)
    }
    restore()
    val stale = checkNotNull(page().request)
    check(ladder.view(baseFacts.copy(hintSteps = 1)) == null)
    stale()
    check(events.isEmpty())
    val expected = listOf(HintType.Written, HintType.Written, HintType.Kind, HintType.Place, HintType.Options)
    for ((ordinal, kind) in expected.withIndex()) {
        val tap = checkNotNull(page().request)
        tap()
        restore()
        tap()
        check(events.size == ordinal + 1 && events.last() == HintTaken(9, 13, ordinal, kind))
    }
    check(ladder.view(baseFacts.copy(hintSteps = 5)) == null)
    check(page().current == HintStep.Options && page().request == null)
    ladder.close()
    check(ladder.restore(prompt, 9, 13) == null)
}

private fun selectedAgain() {
    val prompt = Any()
    fun fresh() = HintLadder(2, 9, listOf("W0", "W1"), group, true, ToolFallback.AfterMisses(1), prompt = prompt)
    val expected = listOf(HintType.Written, HintType.Written, HintType.Kind, HintType.Place, HintType.Options)
        .mapIndexed { ordinal, kind -> HintTaken(2, 9, ordinal, kind) }
    val lines = listOf(
        null, "W0", "W1", HintWords().kind(KindWord.Group, 3), HintWords().place(PlaceWord.Paper, "P8"), null
    )
    for (count in lines.indices) {
        val facts = baseFacts.copy(misses = 1, hintSteps = count)
        val prefix = expected.take(count).toMutableList()
        val blank = fresh()
        val stale = checkNotNull(blank.view { error("Retired") }?.request)
        check(blank.resume(Any(), facts, prefix) == null)
        check(blank.resume(prompt, facts.copy(hintSteps = count + 1), prefix) == null)
        val live = checkNotNull(blank.resume(prompt, facts, prefix))
        check(blank.resume(prompt, facts, prefix) == null)
        stale()
        prefix.clear()
        val sent = mutableListOf<HintTaken>()
        val sheet = checkNotNull(live.view(facts, send = sent::add))
        check(sent.isEmpty() && sheet.line == lines[count] && sheet.remaining == "Hints remaining: ${5 - count}")
        if (count == 4) check(sheet.action == HintAction.OpenApp(7, "A7"))
        if (count == 5) {
            check(sheet.action == HintAction.Options(2, "Show options") && sheet.request == null)
            check(live.view(facts.copy(misses = 0)) == null && sheet.action == null)
            check(live.view(facts)?.action is HintAction.Options)
        } else {
            val next = checkNotNull(sheet.request)
            next()
            next()
            check(sent.single() == expected[count])
            check(live.resume(prompt, baseFacts, emptyList()) == null)
        }
    }
    val first = expected.first()
    fun reject(list: List<HintTaken>) {
        check(fresh().resume(prompt, baseFacts.copy(hintSteps = list.size), list) == null)
    }
    reject(listOf(first.copy(interaction = 3)))
    reject(listOf(first.copy(occurrence = 8)))
    reject(listOf(first.copy(kind = HintType.Options)))
    reject(listOf(first, first))
    reject(expected.drop(1))
    reject(expected + expected.last().copy(ordinal = 5))

    val live = fresh()
    val tap = checkNotNull(live.view()?.request)
    val borrowed = object : AbstractList<HintTaken>() {
        override val size = 1
        override fun get(index: Int): HintTaken {
            tap()
            return first
        }
    }
    val once = baseFacts.copy(hintSteps = 1)
    check(live.resume(prompt, once, borrowed) == null && live.view(once)?.line == "W0")
}

private fun failedValidation() {
    val prompt = Any()
    val prefix = listOf(HintTaken(2, 9, 0, HintType.Kind), HintTaken(2, 9, 1, HintType.Place))
    val next = HintTaken(2, 9, 2, HintType.Options)
    val facts = baseFacts.copy(hintSteps = prefix.size)
    val failure = IllegalStateException("Late facts")
    for (duringSend in listOf(false, true)) {
        val blank = HintLadder(2, 9, emptyList(), group, true, ToolFallback.Always, prompt = prompt)
        val ladder = checkNotNull(blank.resume(prompt, facts, prefix))
        val sent = mutableListOf<HintTaken>()
        val retry = checkNotNull(ladder.view(facts, send = sent::add)?.request)
        val page = checkNotNull(ladder.page(facts, {
            retry()
            check(ladder.restore(prompt, 2, 9) == null && sent.isEmpty())
            if (!duringSend) throw failure
            facts
        }) {
            sent.add(it)
            throw failure
        })
        check(runCatching(checkNotNull(page.request)).exceptionOrNull() === failure)
        check(sent.size == if (duringSend) 1 else 0)
        retry()
        retry()
        check(sent == listOf(next)) { "Options after failed validation or send: $sent" }
        val replacement = ladder.restore(prompt, 2, 9)
        if (duringSend) check(replacement == null)
        else check(replacement?.view(facts.copy(hintSteps = 3))?.action is HintAction.Options)
    }
}

fun main() {
    failedValidation()
    changedPolicy()
    presentationChange()
    restoredSteps()
    selectedAgain()
    val source = mutableListOf("  W0", "W1\n")
    val ladder = HintLadder(9, 12L, source, group, true, ToolFallback.Always)
    source.clear()
    val events = mutableListOf<HintTaken>()
    lateinit var tap: () -> Unit
    fun shown(facts: StuckFacts = baseFacts) = checkNotNull(ladder.view(facts) {
        events.add(it)
        tap() // Reentrant delivery cannot take a second step.
        true
    })
    val first = shown()
    check(first.line == null && first.action == null && first.link == HintLink.Overflow)
    check(first.remaining == "Hints remaining: 5" && events.isEmpty())
    check(shown(baseFacts.copy(misses = 1)).link == HintLink.Bar)
    check(shown(baseFacts.copy(waitingMs = 25_000)).link == HintLink.Bar)
    val stale = checkNotNull(first.request)
    val kinds = listOf(HintType.Written, HintType.Written, HintType.Kind, HintType.Place, HintType.Options)
    val expected = listOf(
        "  W0", "W1\n", HintWords().kind(KindWord.Group, 3), HintWords().place(PlaceWord.Paper, "P8"), null,
    )
    for ((index, type) in kinds.withIndex()) {
        tap = checkNotNull(shown().request)
        tap()
        stale()
        check(events.size == index + 1 && events.last() == HintTaken(9, 12L, index, type))
        val sheet = shown()
        check(sheet.line == expected[index] && sheet.remaining == "Hints remaining: ${4 - index}")
        val action = when (type) {
            HintType.Place -> HintAction.OpenApp(7, "A7")
            HintType.Options -> HintAction.Options(9, "Show options")
            else -> null
        }
        check(sheet.action == action)
    }
    check(shown().request == null && shown().next == null)

    fun route(shape: ShapeHint?, allowed: Boolean, written: List<String> = emptyList()): List<HintType> {
        val policy = if (allowed) ToolFallback.Always else ToolFallback.Never
        val test = HintLadder(9, 13L, written, shape, true, policy)
        val result = mutableListOf<HintType>()
        repeat(6) {
            test.view { result.add(it.kind) }?.request?.invoke() ?: return result
        }
        error("No terminal step")
    }
    check(route(group, true) == kinds.drop(2))
    check(route(group.copy(place = null), true) == listOf(HintType.Kind, HintType.Options))
    check(route(group, false) == listOf(HintType.Kind, HintType.Place))
    check(route(null, true, listOf("W")) == listOf(HintType.Options))
    check(route(null, false, listOf("W")).isEmpty())
    val delayed = HintLadder(1, 5, emptyList(), null, true, ToolFallback.Always, ToolFallback.AfterMisses(2))
    check(delayed.view(baseFacts.copy(misses = 1)) == null)
    check(delayed.view(baseFacts.copy(misses = 2))?.request != null)
    val revoked = checkNotNull(delayed.view(baseFacts.copy(misses = 2)) { error("Revoked") }?.request)
    check(delayed.view(baseFacts.copy(misses = 1)) == null)
    revoked()
    check(delayed.view(baseFacts.copy(misses = 2))?.request != null)
    revoked()
    check(HintLadder(1, 6, emptyList(), null, false, ToolFallback.Never).view() == null)
    check(route(group.copy(count = null), true) == listOf(HintType.Options))
    check(route(group.copy(kind = KindWord.File), true) == listOf(HintType.Options))
    val fallback = HintLadder(1, 6, emptyList(), group, false, ToolFallback.Never)
    check(fallback.view()?.remaining == "Hints remaining: 3")
    val retry = HintLadder(1, 7, emptyList(), group, true, ToolFallback.Always)
    checkNotNull(retry.view { false }?.request).invoke()
    check(retry.view()?.line == null)
    val late = checkNotNull(retry.view { error("Closed occurrence dispatched") }?.request)
    checkNotNull(retry.view()?.request).invoke()
    check(retry.view()?.line == expected[2])
    val next = checkNotNull(retry.view { error("Closed occurrence dispatched") }?.request)
    retry.close()
    late()
    next()
    check(retry.view() == null)
    println("P40.10 PASS 5 ordered taps, 6 transfers, 6 writer prefixes, 6 invalid lists, settings, policy, fallback")
    println("P40.10 late facts · 1 retry, 1 uncertain send held, 2 nested requests blocked")
}

private fun changedPolicy() {
    val prompt = Any()
    val events = mutableListOf<HintTaken>()
    var facts = baseFacts.copy(misses = 2)
    var ladder = HintLadder(8, 4, emptyList(), null, true, ToolFallback.Always, ToolFallback.Never, prompt)
    fun show() = ladder.sheetFor(prompt, { prompt }, { facts }, GuidanceTable(3), HintWords(), labels, events::add)
    fun change(policy: ToolFallback) {
        ladder = checkNotNull(ladder.restore(prompt, 8, 4, policy))
    }
    check(show() == null)
    change(ToolFallback.AfterMisses(2))
    val stale = checkNotNull(show()?.request)
    facts = facts.copy(misses = 1)
    stale()
    facts = facts.copy(misses = 2)
    stale()
    check(events.isEmpty())
    val retired = checkNotNull(show()?.request)
    change(ToolFallback.AfterDelay(5_000))
    retired()
    facts = facts.copy(waitingMs = 4_999)
    check(show() == null)
    facts = facts.copy(waitingMs = 5_000)
    val preparing = checkNotNull(ladder.page(facts) {
        check(ladder.acceptsPrompt(prompt))
        check(ladder.view(facts.copy(waitingMs = 4_999)) == null)
        check(ladder.view(facts)?.request != null)
        check(!ladder.acceptsPrompt(prompt)) { "Revoked preparation retained the writer" }
        false
    }?.request)
    preparing()
    check(ladder.acceptsPrompt(prompt))
    checkNotNull(show()?.request)()
    facts = facts.copy(hintSteps = 1)
    val accepted = checkNotNull(show())
    check(accepted.action is HintAction.Options)
    facts = facts.copy(waitingMs = 0)
    check(accepted.action == null)
    facts = facts.copy(waitingMs = 5_000)
    check(accepted.action == null && show()?.action is HintAction.Options)
    change(ToolFallback.Never)
    check(show() == null)
    change(ToolFallback.Always)
    check(show()?.action is HintAction.Options && show()?.request == null)
    check(events.single() == HintTaken(8, 4, 0, HintType.Options))
}
