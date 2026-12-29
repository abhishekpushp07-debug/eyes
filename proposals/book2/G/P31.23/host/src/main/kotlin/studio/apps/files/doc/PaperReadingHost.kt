package studio.apps.files.doc

import studio.apps.files.doc.PapersA11y.Action
import studio.apps.files.doc.PapersA11y.CustomAction
import studio.apps.files.doc.PapersA11y.Node
import studio.apps.files.scan.LineAction
import studio.apps.files.scan.LineActions
import studio.apps.files.scan.ScanPage

/** One UI-thread slot for the visible paper or its details. Rebind on document or question changes. */
internal class PaperReadingHost(
    private val words: PapersA11y.Lexicon,
    private val announce: (String) -> Boolean,
    private val actionsFor: (ScanPage) -> LineActions,
) {
    constructor(words: PapersA11y.Lexicon, announce: (String) -> Boolean, actions: LineActions) :
        this(words, announce, { actions })

    private var active = Any()

    fun close() {
        active = Any()
    }

    private fun live(owner: Any, current: () -> Boolean): Boolean {
        if (active !== owner) return false
        val visible = current()
        // A withdrawal retires this binding permanently. A synchronous replacement owns its own slot.
        if (active !== owner) return false
        if (!visible) close()
        return visible
    }

    private fun publish(previous: Any, owner: Any, nodes: List<Node>, current: () -> Boolean): List<Node> {
        // A page resolver, translation or detail offer can synchronously close or replace the reading.
        if (active !== previous) return emptyList()
        var busy = false
        var answered = false
        val result = nodes.map { node ->
            node.copy(actions = node.actions.map { action ->
                val answer = action.kind == Action.USE_AS_ANSWER
                CustomAction(action.kind, action.label) {
                    if (active !== owner || busy || (answer && answered)) return@CustomAction false
                    busy = true
                    try {
                        if (!live(owner, current)) return@CustomAction false
                        val accepted = action.invoke()
                        if (answer && accepted) answered = true
                        if (accepted && action.kind == Action.OPEN_MAIL && active === owner) close()
                        accepted
                    } finally {
                        busy = false
                    }
                }
            })
        }
        active = owner
        return result
    }

    /** Chat binds these callbacks to the exact forwarded event, file and attempt. */
    fun mail(
        forwarded: String,
        sender: String,
        date: String,
        preview: List<String>,
        open: () -> Boolean,
        save: () -> Boolean,
        answer: (() -> Boolean)?,
        current: () -> Boolean,
    ): List<Node> {
        val previous = active
        val header = listOf(forwarded, sender, date)
        require(header.all { it.isNotBlank() } && preview.size <= 2)
        val speech = header + preview.map { it.ifBlank { words.blank } }
        require(speech.all { it.isNotBlank() })
        fun action(kind: Action, invoke: () -> Boolean): CustomAction {
            val label = words.actionName(kind)
            require(label.isNotBlank())
            return CustomAction(kind, label, invoke)
        }
        val commands = listOfNotNull(
            action(Action.OPEN_MAIL, open),
            action(Action.SAVE, save),
            answer?.let { action(Action.USE_AS_ANSWER, it) },
        )
        return publish(previous, Any(), listOf(Node(speech, actions = commands)), current)
    }

    /** Use the measured sheets for printed number tokens and column roles, never for source addresses. */
    fun document(
        pages: List<ReaderView.Page>,
        layout: PageLayout,
        alternatives: Map<Int, String>,
        current: () -> Boolean,
    ): List<Node> {
        require(pages.isNotEmpty())
        val doc = pages.first().original.transcript.fallback
        require(pages.size == doc.pages.size && layout.sheets.size == pages.size)
        require(alternatives.all { (page, text) -> page in 1..pages.size && text.isNotBlank() })
        val previous = active
        val routes = mutableListOf<Triple<ScanPage, ReaderLine, LineActions>>()
        val owner = Any()
        val lines = buildList {
            var headings: List<String>? = null
            pages.forEachIndexed { index, page ->
                val original = page.original
                require(original.transcript.fallback === doc && original.transcript.page == index + 1)
                require(original.image == null || index + 1 in alternatives)
                val boxes = layout.sheets[index].lines.filter { it.source != null }
                require(boxes.size == page.lines.size)
                val actions = actionsFor(original)
                if (active !== previous) return emptyList()
                page.lines.forEachIndexed { offset, line ->
                    val box = boxes[offset]
                    require(box.source == line.marginNumber && line.marginNumber == size + 1)
                    val content = box.slots.filter { it.part != Part.NUMBER }
                    require(content.map { it.text } == line.runs.map { it.text })
                    val text = line.source.words.ifBlank { words.blank }
                    val body = when (content.first().part) {
                        Part.HEADING -> PapersA11y.Heading(text)
                        Part.COLUMN -> {
                            val columns = line.runs.map { it.text.ifBlank { words.blank } }
                            headings = columns
                            PapersA11y.Heading(columns.joinToString("\t"))
                        }
                        Part.CELL -> headings?.let { PapersA11y.RegisterRow(it, line.runs.map { run -> run.text }) }
                            ?: PapersA11y.Paragraph(text)
                        Part.LABEL -> PapersA11y.Field(line.runs.first().text, line.runs.last().text)
                        Part.ANNOTATION -> PapersA11y.Annotation(text)
                        else -> PapersA11y.Paragraph(text, box.slots.singleOrNull { it.part == Part.NUMBER }?.text)
                    }
                    routes.add(Triple(original, line, actions))
                    add(PapersA11y.Line(line.marginNumber.toString(), body))
                }
            }
        }
        var selected: ScanPage? = null
        val reader = PapersA11y(words, { id, action ->
            val (page, line, actions) = routes[id.toInt() - 1]
            if (!page.select(line.source.target)) return@PapersA11y false
            if (selected !== page) selected?.clear()
            selected = page
            val command = when (action) {
                Action.SELECT -> return@PapersA11y true
                Action.SAVE -> LineAction.SAVE
                Action.MARK_WORDS -> LineAction.MARK_WORDS
                Action.USE_AS_ANSWER -> LineAction.ANSWER
                Action.DESCRIBE_PICTURE, Action.OPEN_MAIL -> return@PapersA11y false
            }
            // A live availability check can replace the document before it returns.
            command in page.available() && live(owner, current) &&
                page.selected == line.source.target && actions.dispatch(line.source.target, command)
        }, announce)
        // Keep the transcript's structured roles even on a photograph of a form or register.
        val nodes = reader.read(lines, unshownPages = doc.stubPages).mapIndexed { index, node ->
            val page = routes.getOrNull(index)?.first?.transcript?.page
            val alt = alternatives[page] ?: return@mapIndexed node
            val label = words.actionName(Action.DESCRIBE_PICTURE)
            require(label.isNotBlank())
            node.copy(actions = node.actions + CustomAction(Action.DESCRIBE_PICTURE, label) { announce(alt) })
        }
        return publish(previous, owner, nodes, current)
    }

    fun details(
        panel: DocDetails,
        heading: String,
        offer: (DetailTarget) -> DetailAttempt?,
        current: () -> Boolean,
    ): List<Node> {
        val previous = active
        val owner = Any()
        var published = false
        fun eligible(target: DetailTarget): DetailAttempt? {
            if (!published && active !== previous) return null
            val attempt = offer(target) ?: return null
            if (published && !live(owner, current)) return null
            return attempt
        }
        val answers = PapersA11y.DetailAnswers(heading, panel.answer(current = ::eligible)) { index ->
            panel.answer(panel.lineTargets[index].field, ::eligible)
        }
        val reader = PapersA11y(words, { _, _ -> false }, announce)
        val nodes = reader.read(emptyList(), panel.rows, answers = answers)
        published = true
        return publish(previous, owner, nodes, current)
    }
}
