package studio.surfaces

import studio.surfaces.ReadingSemantics.Action
import studio.surfaces.answer.FinalAnswer
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.ClockLanes.Hit
import studio.surfaces.clock.ClockModel
import studio.surfaces.cross.GatherBoard
import studio.surfaces.lists.LinkerCarry
import studio.surfaces.lists.ListLinker
import studio.surfaces.tool.PictureRows.Span

/** One visible attempt on the UI thread. Re-read after each action. */
internal class ForensicsA11y(
    val words: Lexicon,
    commit: Boolean,
    private val announce: (String) -> Unit,
    private val currentPreview: () -> Any? = { Unit },
) {
    class Lexicon(
        val fromHere: String,
        val toHere: String,
        val selectRow: String,
        val tieSelected: String,
        val untie: String,
        val send: String,
        val confirm: String,
        val warning: String,
        val time: (Span) -> String,
        val summary: (entries: List<Pair<String, String>>, locked: Boolean) -> String,
        val lineNumber: (Int) -> String = Int::toString,
    )

    sealed interface Instrument { val answer: Action? }

    class Statement(
        val source: String, val time: String, val text: String, val selected: Boolean, val actions: List<Action>,
    )
    class Timeline(
        rows: List<Statement>, answer: Action?, lineNumber: (Int) -> String = Int::toString,
    ) : Instrument {
        val statements: List<Statement>
        override val answer: Action?

        init {
            val labels = hashSetOf<String>()
            if (rows.all { labels.add("${it.source}\n${it.time}\n${it.text}") }) {
                statements = rows
                this.answer = answer
            } else {
                // Number every row so an existing numbered literal stays distinct.
                val numbers = lineNumbers(rows.size, lineNumber)
                val selected = mutableListOf<String>()
                statements = rows.mapIndexed { index, row ->
                    val number = numbers[index]
                    if (row.selected) selected.add(number)
                    Statement(row.source, row.time, "$number. ${row.text}", row.selected, row.actions)
                }
                this.answer = answer?.let { Action("${it.label} ${selected.joinToString()}", it.perform) }
            }
        }
    }
    class Radio(val text: String, val selected: Boolean, val choose: Action?)
    class Group(val heading: String, val radios: List<Radio>)
    class Tie(val summary: String, val active: Boolean, val choose: Action?, val untie: Action?)
    class Board(
        val groups: List<Group>, val tieSelected: Action?, val ties: List<Tie>, override val answer: Action?,
    ) : Instrument
    class Picture(
        val earlier: String, val later: String, val places: List<Action>, override val answer: Action?,
    ) : Instrument

    private val bar = FinalAnswer(commit, words.warning, screenReader = true, currentPreview = currentPreview)
    private var current: Page? = null
    private var bound: Any? = null
    private var selection: Any? = null
    private var revision: Any? = null
    private var closed = false
    private var mounted: Mount<*>? = null
    private var reading = 0L

    init { bar.warning?.let(announce) }

    /** Feed revealed messages from the ordinary arrival stream, including arrivals staged while viewing. */
    fun arrival(spoken: String) {
        if (!closed) announce(spoken)
    }

    /** Capture at display time. A late reveal must not speak over the next page. */
    fun stagedArrival(): (String) -> Boolean {
        val page = current
        return { spoken -> page?.speak(spoken) == true }
    }

    /** Bind after composition commits. A late disposal cannot interrupt a newer mount. */
    inner class Mount<T : Any>(private val read: () -> T, private val show: (T?) -> Unit) {
        init {
            // Clearing the previous mount may synchronously install a newer one.
            val turn = reading + 1
            cancel()
            if (turn == reading) {
                mounted = this
                refresh()
            }
        }

        fun refresh() {
            if (mounted !== this) return
            val turn = ++reading
            val active = !closed && currentPreview() != null
            if (turn != reading) return
            if (!active) return dismiss()
            val page = read()
            if (turn == reading) show(page)
        }

        internal fun clear() = show(null)

        fun dismiss() {
            if (mounted === this) cancel()
        }
    }

    /** Retire displayed actions on interruption, including a pending second press. */
    fun cancel() {
        reading++
        bound = null
        selection = null
        revision = null
        current = null
        bar.cancel()
        val retired = mounted
        mounted = null
        retired?.clear()
    }

    fun depart() {
        closed = true
        cancel()
        bar.depart()
    }

    inner class Page(owner: Any, choice: Any? = owner, private val unchanged: () -> Boolean = { true }) {
        private val turn = reading
        private val preview = currentPreview()
        private var used = false
        val continued = !closed && preview != null && bound === owner && revision === preview
        val sameChoice = continued && selection === choice

        init {
            // A nested refresh during preview lookup owns the new page and its confirmation.
            if (turn == reading) {
                if (!sameChoice) bar.cancel()
                bound = owner
                selection = choice
                revision = preview
                current = this
            }
        }

        private fun live() = !closed && current === this

        private fun claim(): Boolean {
            if (!live() || preview == null || used) return false
            used = true
            // A preview lookup can replace the instrument while returning the same preview.
            if (!unchanged() || !live() || currentPreview() !== preview) return false
            return live() && unchanged() && live()
        }

        /** Passive updates share the page guard but never spend an activation or edit the answer. */
        fun observe(update: () -> Boolean): Boolean {
            if (!claim()) return false
            return try {
                update()
            } finally {
                used = false
            }
        }

        fun speak(spoken: String) = observe {
            announce(spoken)
            true
        }

        fun action(label: String, edit: Boolean = true, invoke: () -> Boolean) = Action(label) {
            if (!claim()) return@Action false
            current = null
            if (edit) bar.cancel()
            val mount = mounted
            invoke().also { mount?.refresh() }
        }

        fun answer(send: () -> Boolean): Action? {
            if (closed || preview == null) return null
            val armed = bar.armed
            // An action clears current. A synchronous redraw during the bar's own lookup sets it again.
            fun pending() = !closed && current == null && revision === preview
            fun valid() = pending() && unchanged() && pending()
            return action(if (armed) words.confirm else words.send, edit = false) {
                if (armed != bar.armed) return@action false
                val pressed = bar.press(preview) {
                    if (!valid()) return@press false
                    val accepted = send()
                    if (accepted) closed = true
                    accepted
                }
                if (pressed && bar.armed && !valid()) {
                    bar.cancel()
                    false
                } else pressed
            }
        }
    }

    inner class Lanes<T : Any>(
        model: ClockModel<T>,
        private val allowRow: Boolean,
        private val allowTime: Boolean,
        private val send: (ClockLanes.Answer<T>) -> Boolean,
    ) {
        private var clock = ClockLanes(model, allowRow, allowTime)
        private val started get() = clock.first != null && clock.answer == null
        private val order = timeOrder(model)

        private fun clearStart() {
            if (started) clock = ClockLanes(clock.model, allowRow, allowTime)
        }

        fun read(): Timeline {
            val page = Page(this)
            if (!page.continued) clearStart()
            val statements = order.map { hit ->
                val source = clock.model.lanes[hit.lane]
                val mark = source.statements[hit.index]
                val actions = buildList {
                    if (allowTime && mark.dot) {
                        add(page.action(words.fromHere) {
                            clearStart()
                            clock.tapDot(hit)
                        })
                        if (started) add(page.action(words.toHere) { clock.tapDot(hit) })
                    }
                    if (allowRow && mark.row != null) add(page.action(words.selectRow) {
                        clock.pickRow(hit)
                    })
                }
                val selected = hit == clock.first || hit == clock.second
                Statement(source.label, words.time(mark.minutes), mark.words, selected, actions)
            }
            val answer = clock.answer?.let { page.answer { clock.submit(it, send) } }
            return Timeline(statements, answer, words.lineNumber)
        }
    }

    /** Keep the locked positions with the exact linker that validated them. */
    inner class Lists<T : Any>(
        private val linker: ListLinker<T>,
        locked: Map<Int, Int> = emptyMap(),
        private val send: (GatherBoard.Answer<T>) -> Boolean,
    ) {
        private var carry: LinkerCarry<T>? = null
        constructor(carry: LinkerCarry<T>, send: (GatherBoard.Answer<T>) -> Boolean) :
            this(carry.linker, carry.locked, send) { this.carry = carry }

        private val prior = locked.toMap()
        private val selected = mutableMapOf<Int, Int>()

        init {
            require(prior.size != 1 && prior.all { (column, row) ->
                linker.columns.getOrNull(column)?.rows?.getOrNull(row) != null
            })
        }

        private fun summary(tie: Map<Int, Int>, locked: Boolean) = words.summary(
            tie.toSortedMap().map { (column, row) ->
                val source = linker.columns[column]
                source.heading to source.rows[row].words
            },
            locked,
        )

        fun read(): Board {
            val shownRevision = linker.revision
            val page = Page(this, shownRevision) { linker.revision === shownRevision }
            if (!page.sameChoice) selected.clear()
            val ties = linker.ties
            val full = ties.size >= linker.maxTies || ties.any { it.size < 2 }
            val groups = linker.columns.mapIndexed { column, source ->
                Group(source.heading, source.rows.mapIndexed { row, entry ->
                    val checked = selected[column] == row
                    val used = prior[column] == row || ties.any { it[column] == row }
                    val choose = if (used || full) null else page.action(entry.words) {
                        if (checked) selected.remove(column) else selected[column] = row
                        true
                    }
                    Radio(entry.words, checked, choose)
                })
            }
            val tie = if (selected.size < 2) null else page.action(words.tieSelected) {
                linker.tieSelected(selected.toMap())
            }
            val summaries = buildList {
                if (prior.isNotEmpty()) add(Tie(summary(prior, true), false, null, null))
                ties.forEachIndexed { index, items ->
                    val text = summary(items, false)
                    val active = linker.active == index
                    val choose = if (active) null else page.action(text) { linker.activate(index) }
                    val remove = page.action(words.untie) { linker.untie(index) }
                    add(Tie(text, active, choose, remove))
                }
            }
            val shown = linker.answer?.takeIf {
                selected.isEmpty() && ties.none { tie -> tie.any { (column, row) -> prior[column] == row } }
            }
            val answer = shown?.let {
                page.answer { carry?.submit(it, shownRevision, send) ?: linker.submit(it, shownRevision, send) }
            }
            return Board(groups, tie, summaries, answer)
        }
    }

    /** Supply the existing CompareDescriptions choices, including the final elsewhere action. */
    fun <R> picture(
        earlier: String,
        later: String,
        choices: List<R>,
        label: (R) -> String,
        activate: (R) -> Unit,
        revision: () -> Any,
        submit: (() -> Boolean)?,
    ): Picture {
        val shown = revision()
        val page = Page(shown) { revision() === shown }
        val places = choices.map { place ->
            page.action(label(place)) {
                activate(place)
                true
            }
        }
        return Picture(earlier, later, places, submit?.let(page::answer))
    }
}

/** Keep selection and confirmation unambiguous if a localized formatter loses the position. */
internal fun lineNumbers(count: Int, format: (Int) -> String): List<String> {
    val seen = hashSetOf<String>()
    return List(count) { index ->
        val label = format(index + 1).trim()
        if (label.isEmpty() || !seen.add(label.lowercase())) return List(count) { (it + 1).toString() }
        label
    }
}

internal fun <T : Any> timeOrder(model: ClockModel<T>) = model.lanes.flatMapIndexed { lane, source ->
    source.statements.indices.map { Hit(lane, it) }
}.sortedBy { model.lanes[it.lane].statements[it.index].minutes.from }
