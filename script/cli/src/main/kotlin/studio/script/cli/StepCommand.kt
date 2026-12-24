package studio.script.cli

/** Story-aware rendering is injected by the local CLI only. No output is logged or included in reports. */
internal class StepDisplay<W : Any, I : Any>(
    val describe: (W) -> String,
    val label: (I) -> String,
    val dump: (W) -> String,
)

internal class StepCommand<W : Any, I : Any>(
    private val replay: (title: String, episode: Int, journal: List<I>) -> W?,
    private val moves: (W) -> List<I>,
    private val display: StepDisplay<W, I>,
    private val load: (String) -> List<I>?,
    private val save: (String, List<I>) -> Unit,
) {
    fun run(
        args: List<String>,
        read: () -> String?,
        write: (String) -> Unit,
    ): Int {
        val request = parse(args) ?: return USAGE
        val (title, episode, path) = request
        val initial = if (path == null) emptyList() else load(path)?.toList() ?: return ONE
        return interactive(initial, { replay(title, episode, it) }, read, write)
    }

    private fun parse(args: List<String>): Triple<String, Int, String?>? {
        if (args.size != TWO && (args.size != FOUR || args[TWO] != "--journal")) return null
        val title = args[ZERO].takeIf { it.isNotBlank() } ?: return null
        val episode = args[ONE].toIntOrNull()?.takeIf { it > ZERO } ?: return null
        return Triple(title, episode, args.getOrNull(THREE))
    }

    private fun interactive(
        initial: List<I>,
        step: (List<I>) -> W?,
        read: () -> String?,
        write: (String) -> Unit,
    ): Int {
        var journal = initial
        while (true) {
            val current = step(journal) ?: return ONE
            val available = moves(current)
            write(display.describe(current))
            available.forEachIndexed { i, input -> write("${i + ONE}. ${display.label(input)}") }
            val command = read()?.trim() ?: return ZERO
            when {
                command == "quit" -> {
                    return 0
                }

                command == "dump" -> {
                    write(display.dump(current))
                }

                command == "back" -> {
                    journal = journal.dropLast(ONE)
                }

                command.startsWith("save ") -> {
                    save(command.removePrefix("save ").trim(), journal.toList())
                }

                else -> {
                    val selected = command.toIntOrNull()?.takeIf { it in ONE..available.size }
                    if (selected == null) {
                        write("Select an available move")
                    } else {
                        journal = journal + available[selected - ONE]
                    }
                }
            }
        }
    }

    private companion object {
        const val USAGE = 2
    }
}

private const val FOUR = 4
private const val ONE = 1
private const val THREE = 3
private const val TWO = 2
private const val ZERO = 0
