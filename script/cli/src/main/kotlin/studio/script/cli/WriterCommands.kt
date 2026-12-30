package studio.script.cli

import java.io.PrintStream
import java.nio.file.Path

/** Keep writer-only step rendering on the caller's streams. All compiler verbs retain the upstream entry point. */
internal class WriterCommands<W : Any, I : Any>(
    private val sim: SimCommand,
    private val step: StepCommand<W, I>,
    private val first: FirstCommand,
) {
    fun run(
        args: Array<String>,
        root: Path,
        input: () -> String?,
        output: PrintStream,
    ): Int {
        fun write(line: String) {
            output.appendLine(line)
        }
        return when (args.firstOrNull()) {
            "sim" -> sim.run(args.drop(COMMAND), ::write)
            "step" -> step.run(args.drop(COMMAND), input, ::write)
            "first" -> first.run(args.drop(COMMAND), ::write)
            else -> runCli(args, root, output)
        }
    }

    private companion object {
        const val COMMAND = 1
    }
}
