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
): Int =
    try {
        panelCommand(args, root, output)?.let { return it }
        if (args.firstOrNull() == "scan-bundle") {
            scanBundle(args.asList(), root, output)
        } else if (args.firstOrNull() in setOf("sim", "step", "first")) {
            writerCommands(root).run(args, root, ::readlnOrNull, output)
        } else {
            runCompiler(args, root, output)
        }
    } catch (_: InvalidPathException) {
        output.appendLine("Invalid path")
        USAGE
    } catch (_: IOException) {
        output.appendLine("Unable to read or write title files")
        CONTENT_ERROR
    }

private fun runCompiler(
    args: Array<String>,
    root: Path,
    output: PrintStream,
): Int {
    runBook(args.asList(), root, output)?.let { return it }
    val request = Args.parse(args)
    if (request == null) {
        output.appendLine(
            "Usage: studioc <check|compile|stats|missing|needs|art-brief|voice-brief|writing-brief|explain|doctor> <title|code>",
        )
        output.appendLine("Usage: studioc <branches|clues> <title> [--words]")
        output.appendLine("Usage: studioc <ledger|days> <title>")
        output.appendLine("Usage: studioc media <title> [--ask]")
        output.appendLine("Usage: studioc <missing|media> <title> --json")
        output.appendLine("Usage: studioc scan-bundle <file>")
        output.appendLine("Usage: studioc diff <old-title-dir> <new-title-dir>")
        output.appendLine("Usage: studioc story check --loose <folder> [--report <file>]")
        for ((name, command) in bookCommands) output.appendLine("Usage: studioc $name ${command.usage}")
        output.appendLine("Usage: studioc save <file> [--against <compiled-title-dir>]")
        output.appendLine("Usage: studioc sim <title> [--runs N] [--seed S] [--episode E]")
        output.appendLine(
            "Usage: studioc sim <title> --through E [--runs N] [--seed S] [--closed <s1.e4:120,...>] [--out <round folder>]",
        )
        output.appendLine("Usage: studioc sim <title> --through E --again <the seed of one season>")
        output.appendLine("Usage: studioc step <title> <episode> [--journal file]")
        output.appendLine("Usage: studioc first <title>")
        return USAGE
    }
    if (request.command == "loose") return runLoose(request, root, output)
    return Commands(root.toAbsolutePath().normalize(), output).run(request)
}

public fun main(args: Array<String>) {
    exitProcess(runCli(args, Path.of(""), System.out))
}
