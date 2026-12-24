package studio.script.cli

import java.io.IOException
import java.io.PrintStream
import java.nio.file.InvalidPathException
import java.nio.file.Path
import kotlin.system.exitProcess

internal const val SUCCESS = 0
internal const val CONTENT_ERROR = 1
internal const val USAGE = 2

/** Run in-process for tools and tests. Brief content goes to report files. */
public fun runCli(
    args: Array<String>,
    root: Path,
    output: PrintStream,
): Int {
    val request = Args.parse(args)
    if (request == null) {
        output.appendLine(
            "Usage: studioc <check|compile|stats|art-brief|voice-brief|writing-brief|explain|doctor> <title|code>",
        )
        output.appendLine("Usage: studioc diff <old-title-dir> <new-title-dir>")
        output.appendLine("Usage: studioc save <file> [--against <compiled-title-dir>]")
        return USAGE
    }
    return try {
        Commands(root.toAbsolutePath().normalize(), output).run(request)
    } catch (_: InvalidPathException) {
        output.appendLine("Invalid path")
        USAGE
    } catch (_: IOException) {
        output.appendLine("Unable to read or write title files")
        CONTENT_ERROR
    }
}

public fun main(args: Array<String>) {
    exitProcess(runCli(args, Path.of(""), System.out))
}
