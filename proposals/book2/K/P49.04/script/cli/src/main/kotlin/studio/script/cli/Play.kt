package studio.script.cli

/** Local writer streams only. Replay a candidate against one pinned episode before changing the journal. */
internal class PlayDraft(
    private val replay: (String, Int, List<String>) -> Frame?,
    private val load: (String) -> List<String>?,
    private val save: (String, List<String>) -> Boolean,
) {
    data class Arrival(val storyTime: String, val speaker: String, val text: String)

    // One opaque serialized Input, with an optional typed form visible to the writer.
    data class Move(val label: String, val token: String, val typed: String? = null)

    class Frame(
        arrivals: List<Arrival>,
        val lastItemLine: Int?,
        flags: Set<String> = emptySet(),
        open: Set<String> = emptySet(),
        val prompt: String? = null,
        moves: List<Move> = emptyList(),
    ) {
        private val delivered = arrivals.toList()
        val held = flags.sorted().joinToString().ifEmpty { "(none)" }
        val pending = open.sorted().joinToString().ifEmpty { "(none)" }
        private val choices = moves.toList()

        fun show(write: (String) -> Unit) {
            for (item in delivered) write("[${item.storyTime}] ${item.speaker}: ${item.text}")
            prompt?.let(write)
            choices.forEachIndexed { index, move ->
                val hint = move.typed?.let { " ($it)" }.orEmpty()
                write("${index + 1}. ${move.label}$hint")
            }
        }

        fun answer(command: String): String? {
            if (command.isBlank() || command.startsWith(':')) return null
            if (command.all { it in '0'..'9' }) {
                val number = command.toIntOrNull() ?: return null
                return choices.getOrNull(number - 1)?.token
            }
            return choices.singleOrNull { it.typed == command }?.token
        }
    }

    fun run(args: List<String>, read: () -> String?, write: (String) -> Unit): Int {
        if (args.size != 2 || args.first().isBlank()) return 2
        val title = args.first()
        val episode = args.last().toIntOrNull()?.takeIf { it > 0 } ?: return 2
        var journal = emptyList<String>()
        var frame = replay(title, episode, journal) ?: return 1
        frame.show(write)

        fun replace(candidate: List<String>?) {
            val lines = candidate?.toList()
            val next = if (lines != null && lines.all(::isInputLine)) replay(title, episode, lines.toList()) else null
            if (lines == null || next == null) {
                write("Input or route rejected. The current position is unchanged.")
                return
            }
            journal = lines
            frame = next
            next.show(write)
        }

        while (true) {
            val command = read()?.trim() ?: return 0
            when {
                command == ":quit" -> return 0
                command == ":where" -> write(frame.lastItemLine?.let { "Line $it" } ?: "No mapped item")
                command == ":flags" -> write(frame.held)
                command == ":open" -> write(frame.pending)
                command == ":restart" -> replace(emptyList())
                command == ":route" -> journal.forEach(write)
                command.startsWith(":load ") -> replace(load(command.substringAfter(' ').trim()))
                command.startsWith(":save ") -> {
                    if (!save(command.substringAfter(' ').trim(), journal.toList())) write("Route was not saved.")
                }
                else -> {
                    val token = frame.answer(command)
                    if (token == null) write("Choose one listed answer or enter a command.")
                    else replace(journal + token)
                }
            }
        }
    }
}

private fun isInputLine(value: String): Boolean = value.isNotBlank() && value.none { it.isISOControl() }
