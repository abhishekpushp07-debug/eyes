package studio.script.cli

/** Local writer streams only. Replay a candidate against one pinned episode before changing the journal. */
internal class PlayDraft(
    private val selected: (String, Int) -> Revision?,
    private val replay: (String, Int, List<String>) -> Frame?,
    private val load: (String) -> List<String>?,
    private val save: (String, List<String>) -> Boolean,
) {
    // A fresh occurrence owns the checked map, even when an earlier pack has identical bytes.
    class Revision(val generation: String, val packDigest: String, instructionLines: List<Int?>) {
        private val lines = instructionLines.toList()
        val valid = digest.matches(generation) && digest.matches(packDigest)
        fun line(instruction: Int?) = instruction?.let(lines::getOrNull)?.takeIf { it > 0 }
    }

    data class Arrival(val storyTime: String, val speaker: String, val text: String)

    // One opaque serialized Input, with an optional typed form visible to the writer.
    data class Move(val label: String, val token: String, val typed: String? = null)

    class Frame(
        val revision: Revision,
        arrivals: List<Arrival>,
        val lastItemInstruction: Int?,
        flags: Set<String> = emptySet(),
        open: Set<String> = emptySet(),
        val prompt: String? = null,
        moves: List<Move> = emptyList(),
    ) {
        private val delivered = arrivals.toList()
        val held = flags.sorted().joinToString().ifEmpty { "(none)" }
        val pending = open.sorted().joinToString().ifEmpty { "(none)" }
        private val choices = moves.toList()

        inline fun show(write: (String) -> Unit) {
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
        val pinned = selected(title, episode)?.takeIf { it.valid } ?: return 1
        fun live() = selected(title, episode) === pinned
        fun present(next: Frame): Boolean {
            if (!live() || next.revision !== pinned) return false
            next.show {
                write(it)
                if (!live()) return false
            }
            return true
        }

        var journal = emptyList<String>()
        var frame = replay(title, episode, journal) ?: return 1
        if (!present(frame)) return 1

        fun replace(candidate: List<String>?): Boolean {
            if (!live()) return false
            val lines = candidate?.toList()
            if (!live()) return false
            val next = if (lines != null && lines.all(::isInputLine)) replay(title, episode, lines.toList()) else null
            if (!live()) return false
            if (lines == null || next == null || next.revision !== pinned) {
                write("Input or route rejected. The current position is unchanged.")
                return true
            }
            journal = lines
            frame = next
            return present(next)
        }

        while (live()) {
            val command = read()?.trim()
            if (!live()) return 1
            when {
                command == null || command == ":quit" -> return 0
                command == ":where" -> {
                    val line = pinned.line(frame.lastItemInstruction)
                    write(line?.let { "Line $it" } ?: "No mapped item")
                }
                command == ":flags" -> write(frame.held)
                command == ":open" -> write(frame.pending)
                command == ":restart" -> if (!replace(emptyList())) return 1
                command == ":route" -> journal.forEach {
                    write(it)
                    if (!live()) return 1
                }
                command.startsWith(":load ") -> if (!replace(load(command.substringAfter(' ').trim()))) return 1
                command.startsWith(":save ") -> {
                    val saved = save(command.substringAfter(' ').trim(), journal.toList())
                    if (!live()) return 1
                    if (!saved) write("Route was not saved.")
                }
                else -> {
                    val token = frame.answer(command)
                    if (token == null) write("Choose one listed answer or enter a command.")
                    else if (!replace(journal + token)) return 1
                }
            }
        }
        return 1
    }
}

private val digest = Regex("[a-f0-9]{64}")
private fun isInputLine(value: String): Boolean = value.isNotBlank() && value.none { it.isISOControl() }
