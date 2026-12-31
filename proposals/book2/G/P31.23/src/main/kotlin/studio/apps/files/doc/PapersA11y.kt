package studio.apps.files.doc

/** One document surface. The host supplies lines in reading order and handles actions by stable line id. */
internal class PapersA11y(
    private val words: Lexicon,
    private val perform: (String, Action) -> Boolean,
    private val announce: (String) -> Boolean,
) {
    enum class Action { SELECT, SAVE, MARK_WORDS, USE_AS_ANSWER, DESCRIBE_PICTURE, OPEN_MAIL }

    data class Lexicon(
        val blank: String,
        val anotherHand: String,
        val unavailablePages: (Int) -> String,
        val actionName: (Action) -> String,
    )

    data class Line(val id: String, val body: Body)
    sealed interface Body
    data class Heading(val text: String) : Body
    data class Paragraph(val text: String, val number: String? = null) : Body
    data class Field(val label: String, val value: String) : Body
    data class RegisterRow(val headings: List<String>, val cells: List<String>) : Body
    data class Annotation(val text: String) : Body
    data class Scan(val transcript: String, val alternative: String) : Body

    /** Bind each row to its stable field when building the nodes. The host rechecks eligibility on invocation. */
    data class DetailAnswers(
        val heading: String,
        val panel: (() -> Boolean)? = null,
        val row: (Int) -> (() -> Boolean)? = { null },
    )

    data class CustomAction(val kind: Action, val label: String, val invoke: () -> Boolean)
    data class Node(
        val utterances: List<String>,
        val heading: Boolean = false,
        val actions: List<CustomAction> = emptyList(),
    )

    private var current = Any()

    fun dispose() {
        current = Any()
    }

    private fun pair(label: String, value: String) = listOf(label, value.ifBlank { words.blank })

    fun read(
        lines: List<Line>,
        details: List<Pair<String, String>> = emptyList(),
        unshownPages: Int = 0,
        answers: DetailAnswers? = null,
    ): List<Node> {
        require(unshownPages >= 0)
        val previous = current
        val ids = mutableSetOf<String>()
        val owner = Any()
        fun command(action: Action, invoke: () -> Boolean): CustomAction {
            val label = words.actionName(action)
            require(label.isNotBlank())
            return CustomAction(action, label) { current === owner && invoke() }
        }

        fun answerAction(submit: (() -> Boolean)?) =
            if (submit == null) emptyList() else listOf(command(Action.USE_AS_ANSWER, submit))

        val result = buildList {
            for ((id, body) in lines) {
                require(id.isNotBlank() && ids.add(id))
                val text = when (body) {
                    is Heading -> listOf(body.text)
                    is Paragraph -> listOfNotNull(body.number, body.text)
                    is Field -> pair(body.label, body.value)
                    is RegisterRow -> {
                        require(body.cells.isNotEmpty() && body.headings.size == body.cells.size)
                        body.cells.indices.flatMap { pair(body.headings[it], body.cells[it]) }
                    }
                    is Annotation -> listOf(words.anotherHand, body.text)
                    is Scan -> {
                        require(body.alternative.isNotBlank())
                        listOf(body.transcript)
                    }
                }
                val commands = buildList {
                    for (action in Action.entries) {
                        if (action == Action.OPEN_MAIL) continue
                        if (action == Action.DESCRIBE_PICTURE && body !is Scan) continue
                        add(command(action) {
                            if (action == Action.DESCRIBE_PICTURE && body is Scan) announce(body.alternative)
                            else perform(id, action)
                        })
                    }
                }
                add(Node(text, heading = body is Heading, actions = commands))
            }
            if (answers != null) {
                require(details.isNotEmpty())
                add(Node(listOf(answers.heading), heading = true, actions = answerAction(answers.panel)))
            }
            details.forEachIndexed { index, (label, value) ->
                if (current !== previous) return emptyList()
                add(Node(pair(label, value), actions = answerAction(answers?.row?.invoke(index))))
            }
            if (unshownPages > 0) add(Node(listOf(words.unavailablePages(unshownPages))))
        }
        // A translation or offer can synchronously close this reader or open a newer paper.
        if (current !== previous) return emptyList()
        require(result.all { node -> node.utterances.all { it.isNotBlank() } })
        // Replace only after validation. Old callbacks cannot operate on a different document with matching text.
        current = owner
        return result
    }
}
