package studio.script.cli

import studio.panel.PanelDay
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Path
import java.time.LocalDate

/** Writes the page once, or with `--watch` anew whenever something in the private folder has changed. */
internal fun pageCommand(
    call: PanelCall,
    folder: PanelFolder,
) {
    val title = call.file(call.operands.last())
    when (call.words.drop(call.operands.size)) {
        emptyList<String>() -> call.output.appendLine(writePage(folder, title))
        listOf(WATCH) -> watch(call, folder, title)
        else -> refuse("Expected nothing or $WATCH")
    }
}

/** Looks every second. A folder that is kept in step with a phone or another computer tells nobody of its changes. */
private fun watch(
    call: PanelCall,
    folder: PanelFolder,
    title: Path,
) {
    call.output.appendLine("Drop the players' files into the folder. Ctrl+C ends this.")
    var written: Any? = null
    var said: String? = null
    try {
        while (true) {
            val line =
                attempt {
                    val now = folder.state()
                    if (now == written) return@attempt null
                    written = now
                    writePage(folder, title)
                }
            if (line != null && line != said) call.output.appendLine(line)
            said = line
            Thread.sleep(LOOK_MS)
        }
    } catch (_: InterruptedException) {
        call.output.appendLine("Ended")
    }
}

/** A script in the middle of a change, a file that is still being copied or a folder that is away must not end the evening. */
private fun attempt(write: () -> String?): String? =
    try {
        write()
    } catch (refusal: Refusal) {
        "Not yet: ${refusal.message}"
    } catch (_: IOException) {
        AWAY
    } catch (_: UncheckedIOException) {
        AWAY
    }

private fun writePage(
    folder: PanelFolder,
    title: Path,
): String {
    val now = ScriptSheet.all(title)
    val kept = folder.sheets().associate { it.at to it.text() }
    now.filter { kept[it.at] != it.text() }.forEach { folder.write(it.file, it.text()) }
    val older = folder.sheets().filter { sheet -> now.none { it.at == sheet.at } }
    val sheets = (now + older).sortedWith(compareBy({ it.at.season }, { it.at.episode }))
    // Kept before the page is there: a page that nobody remembers could be held against the next one.
    val today = PanelDay(LocalDate.now().toEpochDay().toInt())
    val (files, strange) = folder.handedIn().partition { folder.knows(it) }
    val basis = folder.basis().next(files, today, PageLines(sheets)::placed).also { folder.save(it) }
    val page = PanelPage(PanelPapers(basis, sheets, folder.replies(), folder.bookOrNew(), today)).html()
    val told = "${files.size.of("file")}: ${folder.write(PanelFolder.PAGE, page)}"
    // Only to him who asked: on the page it would say that somebody has left.
    return if (strange.isEmpty()) told else "$told\n${strange.size.of("file")} $STRANGE"
}

private const val AWAY = "Not yet: a file could not be read"
private const val STRANGE = "bears a mark that is not in the book, and is not counted"
private const val WATCH = "--watch"
private const val LOOK_MS = 1_000L
