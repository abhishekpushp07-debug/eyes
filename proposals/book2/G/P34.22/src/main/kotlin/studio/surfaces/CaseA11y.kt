package studio.surfaces

import studio.surfaces.ForensicsA11y.Group
import studio.surfaces.ForensicsA11y.Radio
import studio.surfaces.ForensicsA11y.Statement
import studio.surfaces.ForensicsA11y.Timeline
import studio.surfaces.ReadingSemantics.Action
import studio.surfaces.clock.ClockLanes
import studio.surfaces.clock.LaneAnswer
import studio.surfaces.compare.HeardAgainstRead
import studio.surfaces.compare.HeardAgainstRead.Panel
import studio.surfaces.cross.CaseBoard
import studio.surfaces.cross.GatherBoard.Removal
import studio.surfaces.search.DaySearch

/** Bind the same question and answer controls used by the visible instrument. */
internal class CaseA11y(
    private val reader: ForensicsA11y,
    private val lineNumber: (Int) -> String = reader.words.lineNumber,
) {
    inner class Lanes<T : Any>(
        private val question: LaneAnswer<T>,
        private val send: (ClockLanes.Answer<T>) -> Boolean,
    ) {
        private val order = timeOrder(question.model)

        fun read(): Timeline {
            val shown = question.answer
            var first = question.first
            val page = reader.Page(question, shown) { question.answer === shown && question.first === first }
            if (!page.continued && shown == null && first != null) {
                // A replacement may already have started a new interval on the same dot during lookup.
                page.observe {
                    question.clearStart()
                    first = question.first
                    true
                }
            }
            val second = question.second
            val dotLabel = if (first != null && shown == null) reader.words.toHere else reader.words.fromHere
            val rows = order.map { hit ->
                val lane = question.model.lanes[hit.lane]
                val mark = lane.statements[hit.index]
                val time = reader.words.time(mark.minutes)
                val actions = buildList {
                    if (question.canTapDot(hit)) add(page.action(dotLabel) { question.tapDot(hit) })
                    if (question.canPick(hit)) add(page.action(reader.words.selectRow) { question.pickRow(hit) })
                }
                Statement(lane.label, time, mark.words, first == hit || second == hit, actions)
            }
            val ready = when (shown) {
                is ClockLanes.Row -> first?.let(question::canPick) == true
                is ClockLanes.Time -> second != null && question.canTapDot(second)
                null -> false
            }
            val answer = if (ready && shown != null) page.answer { question.submit(shown, send) } else null
            return Timeline(rows, answer, lineNumber)
        }
    }

    class Note(
        val heading: String,
        val control: Action?,
        val sentences: List<String>,
        val highlighted: List<Int>,
        private val changed: () -> Boolean,
        observe: (Boolean, Long) -> Boolean,
    ) {
        // A player sample may arrive between reading the page and attaching its view.
        var redraw: (() -> Unit)? = null
            set(value) {
                field = value
                refresh()
            }

        private fun refresh() {
            val draw = redraw ?: return
            if (changed()) draw()
        }

        val sample: (playing: Boolean, positionMs: Long) -> Boolean = { active, ms ->
            observe(active, ms).also { accepted ->
                if (accepted) refresh()
            }
        }
    }
    class Hearing(val document: Group?, val note: Note, val switch: Action?, val answer: Action?)

    private var lastPlayback: Pair<HeardAgainstRead<*>, Boolean>? = null

    fun <T : Any> hearing(
        question: HeardAgainstRead<T>,
        documentTitle: String,
        noteTitle: String,
        play: String,
        pause: String,
        request: (Boolean) -> Boolean,
        send: (T) -> Boolean,
        playbackState: ((Boolean) -> String)? = null,
    ): Hearing {
        val document = question.showDocument
        val transcript = question.showTranscript
        val shown = question.answer
        val playing = question.playing
        // Playback belongs to the question. Confirmation belongs to the exact visible selection.
        fun sameReading() =
            question.answer === shown && question.showDocument == document && question.showTranscript == transcript
        val previous = lastPlayback
        val page = reader.Page(question, if (document) shown else null, ::sameReading)
        // A redraw during numbering must not inherit playback from a retired preview.
        // A nested reading during preview lookup may already have published its own baseline.
        if (!page.continued && lastPlayback === previous) lastPlayback = null
        // Number the whole document on a collision. A literal line may already begin with a number.
        val seen = hashSetOf<String>()
        val numbers = if (document && question.lines.any { !seen.add(it.words) }) {
            lineNumbers(question.lines.size, lineNumber)
        } else null
        var selectedNumber: String? = null
        val lines = if (!document) null else Group(documentTitle, question.lines.mapIndexed { index, line ->
            val selected = line == shown
            val choose = if (!question.canChoose) null else page.action(reader.words.selectRow, edit = !selected) {
                selected || question.choose(index)
            }
            val number = numbers?.get(index)
            if (selected) selectedNumber = number
            Radio(if (number == null) line.words else "$number. ${line.words}", selected, choose)
        })
        val control = if (!question.playVisible) null else page.action(if (playing) pause else play, edit = false) {
            question.playing == playing && question.playPause(request)
        }
        val sentences = if (transcript) question.sentences else emptyList()
        val highlighted = sentences.indices.filter(question::highlighted)
        val note = Note(noteTitle, control, sentences, highlighted, changed = {
            // A playing note highlights all sentences, one timed sentence or none before its first mark.
            page.observe {
                playing != question.playing ||
                    highlighted.firstOrNull() != sentences.indices.firstOrNull(question::highlighted)
            }
        }) { active, ms ->
            // The preview lookup can synchronously replace the line or switch tabs.
            page.observe { sameReading() && question.playback(active, ms) }
        }
        val switch = when {
            !document -> page.action(documentTitle) { question.tab(Panel.DOCUMENT) }
            !transcript -> page.action(noteTitle) { question.tab(Panel.TRANSCRIPT) }
            else -> null
        }
        val answer = if (shown != null && question.canChoose) page.answer { question.submit(shown, send) } else null
        // Formatting may refresh or replace the view. Record the transition only with its live announcement.
        val changed = page.continued && previous?.first === question && previous.second != playing
        val spoken = if (changed && page.observe { question.playing == playing }) playbackState?.invoke(playing) else null
        page.observe {
            if (question.playing != playing) return@observe false
            lastPlayback = question to playing
            spoken?.let(reader::arrival)
            true
        }
        val commit = if (answer == null || selectedNumber == null) answer
            else Action("${answer.label} $selectedNumber", answer.perform)
        return Hearing(lines, note, switch, commit)
    }

    class Exhibit(val focusKey: Any, val name: String, val slot: Int?, val actions: List<Action>)
    class Board(val asker: String, val demand: String, val exhibits: List<Exhibit>, val commit: Action?)
    class BoardWords(
        val open: String,
        val place: String,
        val earlier: String,
        val later: String,
        val back: String,
        val order: (String, List<String>) -> String,
    )

    private var exhibitOrder: Pair<CaseBoard<*>, List<Any>>? = null

    fun <T : Any> board(
        question: CaseBoard<T>,
        words: BoardWords,
        name: (T) -> String,
        open: (T) -> Unit,
        requestReturn: (T, Removal) -> Unit,
        send: (CaseBoard.Closed<T>) -> Boolean,
    ): Board {
        val revision = question.revision
        val page = reader.Page(revision) { question.revision === revision && question.editable }
        val slots = question.slots
        val shown = question.answer
        val items = slots + question.tray
        val names = items.map(name)
        val seen = hashSetOf<String>()
        val numbers = if (names.any { !seen.add(it.trim().lowercase()) }) {
            // Number displayed exhibits, not slots. Swapping equal names must change the spoken order.
            val previous = exhibitOrder?.takeIf { it.first === question }?.second.orEmpty()
            val order = previous.filter { it in items } + items.filter { it !in previous }
            page.observe {
                exhibitOrder = question to order
                true
            }
            order.zip(lineNumbers(order.size, lineNumber)).toMap()
        } else null
        val entries = items.mapIndexed { index, item ->
            val placed = index in slots.indices
            val actions = buildList {
                if (!placed) {
                    add(page.action(words.open) { question.open(item, open) })
                    add(page.action(words.place) { question.place(item) })
                } else {
                    if (index > 0) add(page.action(words.earlier) { question.move(index, index - 1) })
                    if (index < slots.lastIndex) add(page.action(words.later) { question.move(index, index + 1) })
                    add(page.action(words.back) {
                        val ticket = question.beginReturn(item) ?: return@action false
                        requestReturn(item, ticket)
                        true
                    })
                }
            }
            val number = numbers?.get(item)
            val label = if (number == null) names[index] else "$number. ${names[index]}"
            Exhibit(question to item, label, if (placed) index + 1 else null, actions)
        }
        val commit = shown?.let { page.answer { question.submit(it, send) } }?.let {
            Action(words.order(it.label, entries.take(slots.size).map(Exhibit::name)), it.perform)
        }
        return Board(question.asker, question.demand, entries, commit)
    }

    class DaySection<T : Any>(
        val heading: String,
        val group: DaySearch.Group<T>,
        private val search: DaySearch<T>,
        private val page: ForensicsA11y.Page,
    ) {
        val rows get() = group.rows
        fun current() = page.observe { true }
        fun matches(sections: List<DaySection<T>>): Boolean {
            val shown = search.displayed
            return shown.size == sections.size && shown.indices.all { index ->
                val section = sections[index]
                section.page === page && section.group === shown[index]
            } && current()
        }
        fun speakHeading() = page.speak(heading)

        fun action(label: String, day: Int, month: Int, row: DaySearch.Row<T>, perform: (T) -> Boolean) =
            page.action(label) { search.route(day, month, group, row, perform) }
    }

    class DayAction<T : Any>(val label: String, val perform: (T) -> Boolean)
    class DayGroup<T : Any>(val section: DaySection<T>, val rows: List<ReadingSemantics.Row>)

    /** Bind once per committed wheel result. Touch and speech share each row and activation. */
    fun <T : Any> dayPanel(
        sections: List<DaySection<T>>,
        day: Int,
        month: Int,
        eligible: (DaySearch.Row<T>) -> List<DayAction<T>>,
    ): List<DayGroup<T>> {
        val snapshot = sections.toList()
        val first = snapshot.firstOrNull() ?: return emptyList()
        if (!first.matches(snapshot)) return emptyList()
        val groups = snapshot.map { section ->
            val rows = section.rows.map { row ->
                if (!section.current()) return emptyList()
                val actions = eligible(row).map { section.action(it.label, day, month, row, it.perform) }
                ReadingSemantics.Row(row.label, row.text, actions)
            }
            DayGroup(section, rows)
        }
        return if (first.matches(sections)) groups else emptyList()
    }

    /** Enter the displayed search. Bind each heading before its existing answerable, pinnable rows. */
    fun <T : Any> daySearch(
        search: DaySearch<T>,
        dayOnly: String,
        active: () -> Boolean = { true },
        year: (Int) -> String,
    ): List<DaySection<T>> {
        reader.cancel()
        val groups = search.displayed
        if (groups.isEmpty()) return emptyList()
        val page = reader.Page(groups) {
            // A visibility lookup can change the date without replacing the preview.
            search.displayed === groups && active() && search.displayed === groups
        }
        fun live() = page.observe { true }
        val sections = groups.map {
            if (!live()) return emptyList()
            DaySection(it.year?.let(year) ?: dayOnly, it, search, page)
        }
        return if (live()) sections else emptyList()
    }
}
