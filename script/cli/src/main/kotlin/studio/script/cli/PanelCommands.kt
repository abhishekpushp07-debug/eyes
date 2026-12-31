package studio.script.cli

import studio.script.cli.round.roundCommand
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

/** One call of a command of the private panel. What is secret comes from the owner's environment, never from a flag. */
internal class PanelCall(
    val words: List<String>,
    val root: Path,
    val output: PrintStream,
    val environment: (String) -> String?,
) {
    /** `--name value` for each of [names], and what stands before the first of them. */
    fun options(vararg names: String): Map<String, String> {
        val rest = words.dropWhile { !it.startsWith(FLAG) }.chunked(PAIR)
        val known =
            rest.all { it.size == PAIR && it.first() in names } && rest.distinctBy { it.first() }.size == rest.size
        if (!known) refuse("Expected ${names.joinToString(" ") { "[$it ...]" }}")
        return rest.associate { (name, value) -> name to value }
    }

    val operands: List<String> get() = words.takeWhile { !it.startsWith(FLAG) }

    fun file(name: String): Path = root.resolve(name).toAbsolutePath().normalize()

    fun privateFile(name: String): Path {
        val file = file(name)
        if (!Files.isRegularFile(file)) refuse("There is no such private file")
        return outsideGit(file)
    }

    /** The panel book, by its own name or by that of its folder, as the panel commands ask for it. */
    fun privateBook(name: String): Path =
        privateFile(if (Files.isDirectory(file(name))) "$name/${PanelFolder.BOOK}" else name)

    fun privateFolder(name: String): Path {
        val folder = file(name)
        if (!Files.isDirectory(folder)) refuse("There is no such private folder")
        return outsideGit(folder)
    }

    /** Keys, codes and names live on the owner's computer only. In a checkout one careless commit would publish them. */
    private fun outsideGit(place: Path): Path {
        val real = place.toRealPath()
        if (generateSequence(real, Path::getParent).any { Files.exists(it.resolve(".git")) }) {
            refuse("A private file must not lie inside a git work tree. Move it to a folder outside every repository")
        }
        return real
    }

    private companion object {
        const val FLAG = "--"
        const val PAIR = 2
    }
}

private val commands: Map<String, (PanelCall) -> Int> =
    mapOf(
        "seal" to ::sealCommand,
        "seal-check" to ::sealCheckCommand,
        "keys" to ::keysCommand,
        "panel" to ::panelBookCommand,
        "trace" to ::traceCommand,
        "round" to ::roundCommand,
    )

/** Null when the command is not one of the panel's. */
internal fun panelCommand(
    arguments: Array<String>,
    root: Path,
    output: PrintStream,
    environment: (String) -> String? = System::getenv,
): Int? {
    val command = commands[arguments.firstOrNull()] ?: return null
    return try {
        command(PanelCall(arguments.drop(FIRST), root, output, environment))
    } catch (refusal: Refusal) {
        output.appendLine(refusal.message)
        CONTENT_ERROR
    }
}

private const val FIRST = 1
