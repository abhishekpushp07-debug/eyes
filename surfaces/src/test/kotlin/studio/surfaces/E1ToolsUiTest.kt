package studio.surfaces

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.apps.files.FilesPage
import studio.engine.query.selectors
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.surfaces.card.DecisionPrompt
import studio.surfaces.card.DecisionRow
import studio.surfaces.card.DecisionSheet
import studio.surfaces.clock.ClockQuestion
import studio.surfaces.clock.ClockRequest
import studio.surfaces.clock.ClockSource
import studio.surfaces.search.SearchResults
import studio.surfaces.search.SearchScope
import studio.surfaces.search.SearchSurface
import studio.surfaces.search.displayText
import studio.surfaces.search.lookup
import studio.surfaces.tool.MountedTool
import studio.surfaces.tool.showOptions
import kotlin.test.Test

internal class E1ToolsUiTest {
    @Test
    fun findingAndOpeningTheLineSetsTheReasonFlag() =
        withSearch { search ->
            val target = message(ZERO)
            val flag =
                choice.options
                    .first()
                    .flags
                    .single()
            check(flag !in step.world.flags)
            val seq = find(search, target)
            answer(search, target.thread, seq)
            check(flag in step.world.flags)
            prove()
            verify()
        }

    @Test
    fun presentingTheVoiceNoteKeepsTheSecondChance() =
        withSearch { search ->
            val target = message(ONE)
            val flag =
                choice.options
                    .first()
                    .flags
                    .single()
            val voice = bubbles(target.thread).single { (it.body as? Body.Media)?.kind == "voice" }
            answer(search, target.thread, voice.seq)
            check(flag !in step.world.flags)
            prove()
            check(choice.present == Presentation.REPLY && flag in choice.options.first().flags)
            verify()
        }

    @Test
    fun unrelatedMessageOnlyShowsAMiss() =
        withSearch { search ->
            val thread = message(ZERO).thread
            val unrelated =
                bubbles(thread).first { row ->
                    row.body is Body.Text &&
                        choice.options.indices.none { position ->
                            val target = message(position)
                            target.thread == thread &&
                                Fold.normalize(target.fragment) in Fold.normalize(row.body.displayText())
                        }
                }
            val before = state.committedInputs
            val hash = checkNotNull(session.debugHash())
            var missed = false
            check(search.confirm(state, thread, unrelated.seq, { missed = true }, { error("Unexpected input") }))
            settle()
            check(missed && state.committedInputs == before && hash == session.debugHash())
        }

    private fun withSearch(run: ToolSession.(PhoneSearch) -> Unit) {
        ToolSession(::beforeComparison).use { host ->
            host.toSearch()
            PhoneSearch(host.session, host.title).use { run(host, it) }
        }
    }
}

internal fun ToolSession.toSearch() {
    var opened = false
    var clock = false
    var compared = false
    repeat(LIMIT) {
        if (takeOffer()) return@repeat
        when (val waiting = step.block) {
            Block.NeedsSend -> {
                play(Input.Send)
            }

            is Block.NeedsPage -> {
                fill(waiting.page)
            }

            is Block.NeedsChoice -> {
                val files = FilesPage.open(session, title)
                when {
                    choice.tool == "search" -> {
                        check(opened && clock && compared)
                        return
                    }

                    files?.question != null -> {
                        openFiles(files)
                        opened = true
                    }

                    choice.tool == "clock" -> {
                        readClock()
                        clock = true
                    }

                    choice.tool == "compare" -> {
                        compareFallback()
                        compared = true
                    }

                    choice.present == Presentation.PROOF -> {
                        prove()
                    }

                    else -> {
                        play(Input.Choose(index, ZERO))
                    }
                }
            }

            else -> {
                error("Search was not reached")
            }
        }
    }
    error("Input limit exceeded")
}

private fun ToolSession.takeOffer(): Boolean {
    val offer =
        state.view.offers.keys
            .firstOrNull()
    if (offer != null) {
        play(Input.PinIt(offer))
        return true
    }
    val open = state.interaction ?: return false
    if (open.present != Presentation.ACTION) return false
    play(Input.Act(open.actTargets.filterIsInstance<Target.Thread>().single()))
    check(state.view.offers.isNotEmpty())
    return true
}

private fun ToolSession.openFiles(page: FilesPage) {
    val entries = checkNotNull(page.directory).files
    check(entries.size == THREE && entries.all { page.open(it.id) === it })
    play(Input.Choose(index, ZERO)) { check(page.choose(ZERO) { check(it) }) }
    check(page.directory == null)
}

private fun ToolSession.readClock() {
    val owner = checkNotNull(MountedTool.open(session, time.scope) { _, accepted -> check(accepted) })
    owner.start()
    val host = checkNotNull(owner.present())
    play(Input.Choose(index, ZERO)) {
        val group = pack.infoPages.single().thread
        val source = ClockSource.Info(group) { id -> id.value }
        val page = checkNotNull(runBlocking { ClockQuestion.open(ClockRequest(session, host, source)) })
        check(page.statements.isNotEmpty() && page.choose(ZERO))
    }
    owner.retire()
}

/** Phase 21 deliberately omits the comparison renderer. Exercise the decision-sheet fallback. */
private fun ToolSession.compareFallback() {
    val frame = state
    val prompt = checkNotNull(frame.interaction)
    check(prompt.index == index && showOptions(hasBoundTargets = false, misses = ZERO, elapsedMs = NO_ELAPSED))
    val rows = prompt.options.map { DecisionRow(it.index, it.label, enabled = !it.tried) }
    val sheet = DecisionSheet(DecisionPrompt.parse(prompt.prompt, emptySet()), rows)
    val first = sheet.rows.first().id
    var submitted = false
    play(Input.Choose(index, first)) {
        val selected =
            sheet.choose(first) { position ->
                session.playFrom(frame, Input.Choose(prompt.index, position)) { allowed, _ ->
                    check(allowed)
                    submitted = true
                }
            }
        check(selected && !sheet.visible)
    }
    check(submitted)
}

private fun ToolSession.fill(page: Int) {
    val form = pack.pages[page]
    val blanks = form.lines.flatten().filterIsInstance<PagePart.Blank>()
    play(Input.Fill(page, blanks.map { form.bank.indexOf(it.answer) }))
}

private fun ToolSession.prove() {
    while (step.block == Block.NeedsSend) play(Input.Send)
    check(choice.present == Presentation.PROOF)
    val frame = state
    val held = runBlocking { session.selectors.pins.first() }.held
    val right = choice.options.first { it.result == ChoiceResult.RIGHT }
    val target = right.targets.filterIsInstance<Target.Pin>().first { it.id in held }
    val pins = pack.pins.filter { it.id in held }.map { ProofPin(it.id.value, it.title, "", it.description) }
    val input = Input.Present(index, target.id)
    val picker =
        ProofPicker(pins, emptySet(), emptyList(), { frame === state }) { key ->
            check(key == target.id.value)
            session.intent(Intent.Play(input))
        }
    play(input) { check(picker.choose(target.id.value)) }
}

private fun ToolSession.message(position: Int) = choice.options[position].targets.single() as Target.Message

private fun ToolSession.bubbles(thread: ThreadId) =
    state.view.items(OpContext.InThread(thread)).filterIsInstance<Item.Bubble>()

private fun ToolSession.find(
    search: PhoneSearch,
    target: Target.Message,
): Int {
    var opened: Pair<ThreadId, Long>? = null
    val navigation = SearchSurface<ThreadId> { thread, seq -> opened = thread to seq }
    SearchResults(session, navigation).use { results ->
        val fragment = Fold.normalize(target.fragment)
        val word = fragment.split(' ').maxBy(String::length)
        results.change(word, SearchScope(), NO_ELAPSED)
        check(runBlocking { results.refresh(DEBOUNCE) { search.lookup(it, state) } })
        val row =
            results.rows.single {
                it.address.thread == target.thread &&
                    fragment in Fold.normalize(checkNotNull(it.current(state)).body.displayText())
            }
        check(results.open(row) && opened == target.thread to row.address.seq)
        return row.address.seq.toInt()
    }
}

private fun ToolSession.answer(
    search: PhoneSearch,
    thread: ThreadId,
    seq: Int,
) {
    var completed = false
    play(Input.Submit(index, thread, seq)) {
        check(search.confirm(state, thread, seq, { error("Unexpected miss") }, { completed = it }))
    }
    check(completed)
}

private const val NO_ELAPSED = 0L
private const val LIMIT = 100
private const val DEBOUNCE = 80L
