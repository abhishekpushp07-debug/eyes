package studio.desk

import studio.sim.SimStudio
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

private const val FAILED = 1
private const val FIRST = 1
private const val USE = "desk <title> [episode] [--light | --dark]"

/** `desk <title> [episode]` opens an episode at the writer's desk, dark or light as its phone is unless one is asked for. */
public fun main(args: Array<String>) {
    val words = args.filterNot { it.startsWith("--") }
    val title = words.firstOrNull() ?: stop(USE)
    val episode = words.getOrNull(FIRST)?.let { it.toIntOrNull() ?: stop(USE) } ?: FIRST
    val run =
        SimStudio(Path.of("").toAbsolutePath()).desk(title, episode)
            ?: stop("Compile $title first, or choose an episode it has: ./gradlew compileTitles")
    val dark = if ("--light" in args) false else "--dark" in args || run.phone.dark
    val server = DeskServer(DeskRobot(DeskPlay(run, "$title · episode $episode")), DeskColors(run.phone, dark))
    System.out.appendLine("The desk is open until you stop it with Ctrl+C: ${server.address}")
    browse(server.address)
}

/** Where no browser can be called, the printed address is enough. */
private fun browse(address: String) {
    val system = System.getProperty("os.name").lowercase()
    val opener =
        when {
            "mac" in system -> listOf("open")
            "windows" in system -> listOf("rundll32", "url.dll,FileProtocolHandler")
            else -> listOf("xdg-open")
        }
    try {
        ProcessBuilder(opener + door(address).toString())
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
    } catch (_: IOException) {
        System.out.appendLine("Open it in your browser.")
    }
}

/** Every user of a computer can read how a program was called. So the browser gets a file that only this user can open. */
internal fun door(address: String): Path =
    Files.createTempFile("desk", ".html").also {
        it.toFile().deleteOnExit()
        Files.writeString(it, "<!doctype html><meta http-equiv=\"refresh\" content=\"0;url=$address\">")
    }

private fun stop(words: String): Nothing {
    System.err.appendLine(words)
    exitProcess(FAILED)
}
