package studio.script.cli

import studio.panel.PanelBook
import studio.panel.PanelFile
import studio.panel.PanelGuest
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.io.path.name
import kotlin.streams.asSequence

/**
 * The owner's private folder, one for each season of a title: the book, the page for the writer, and every file that
 * players handed in, under any name and in any folder below.
 */
internal class PanelFolder(
    private val path: Path,
) {
    val hasBook: Boolean get() = Files.exists(path.resolve(BOOK))

    fun book(): PanelBook {
        if (!hasBook) refuse("There is no panel book here yet. `studioc panel invite` begins one")
        return PanelBook.read(text(path.resolve(BOOK)))
            ?: refuse("The panel book is damaged, or a later studioc wrote it. It was left as it is")
    }

    fun save(book: PanelBook) = write(BOOK, book.text())

    /** All or nothing, and readable by nobody else: a temporary file belongs to its owner only. */
    fun write(
        name: String,
        text: String,
    ): Path {
        val stage = Files.createTempFile(path, ".panel-", null)
        try {
            Files.writeString(stage, text)
            return Files.move(stage, path.resolve(name), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(stage)
        }
    }

    /** In the order in which they arrived. */
    fun handedIn(): List<PanelFile> =
        others().sortedBy { Files.getLastModifiedTime(it) }.mapNotNull { PanelFile.read(text(it)) }

    /** Removes every file that carries the guest's mark or code, and the page, on which his words may stand unmarked. */
    fun forget(guest: PanelGuest): Int {
        Files.deleteIfExists(path.resolve(PAGE))
        val signs = listOf(guest.door.mark, guest.door.code).flatMap { listOf(it, it.replace("-", "")) }
        val his =
            others().filter { file ->
                text(file).let { all -> signs.any { all.contains(it, ignoreCase = true) } }
            }
        his.forEach(Files::delete)
        return his.size
    }

    /** What only its name connects with the guest. Nothing in it says so for certain, so the owner decides. */
    fun namedAfter(guest: PanelGuest): List<Path> =
        Files.walk(path).use { all ->
            all.asSequence().filter { it != path && it.name.contains(guest.name, ignoreCase = true) }.toList()
        }

    private fun others(): List<Path> {
        val own = setOf(path.resolve(BOOK), path.resolve(PAGE))
        return Files.walk(path).use { all ->
            all.asSequence().filter { Files.isRegularFile(it) && it !in own }.toList()
        }
    }

    private fun text(file: Path) = Files.readAllBytes(file).decodeToString()

    companion object {
        const val BOOK = "panel-book.json"
        const val PAGE = "panel-page.html"
    }
}
