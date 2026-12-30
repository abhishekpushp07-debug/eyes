package studio.script.cli

import studio.panel.PanelBasis
import studio.panel.PanelBook
import studio.panel.PanelFile
import studio.panel.PanelGuest
import studio.panel.PanelReply
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.FileTime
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

    fun bookOrNew(): PanelBook = if (hasBook) book() else PanelBook()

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

    /** Whose files stood under the counts of the last page. Without it one more file would show one player. */
    fun basis(): PanelBasis =
        readBasis() ?: refuse(
            "$BASIS is damaged. It knows what the earlier pages told, so that no two of them give a player away. " +
                "Put back your last copy of it. Without one, delete it together with every page you have kept",
        )

    /** Nothing when it is damaged. To begin anew then would move the numbers by a single player. */
    private fun readBasis(): PanelBasis? {
        val kept = path.resolve(BASIS).takeIf(Files::exists)?.let(::text)
        return try {
            PanelBasis.read(kept.orEmpty())
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun save(basis: PanelBasis) = write(BASIS, basis.text())

    /** The answers the writer has saved so far. */
    fun replies(): List<PanelReply> {
        val file = path.resolve(PanelReply.FILE)
        if (!Files.exists(file)) return emptyList()
        return PanelReply.read(text(file)).ifEmpty { refuse("${PanelReply.FILE} holds no answer that can be read") }
    }

    fun sheets(): List<ScriptSheet> =
        others()
            .filter { it.parent == path && it.name.startsWith(ScriptSheet.NAME) }
            .mapNotNull { ScriptSheet.read(it.name, text(it)) }

    /** Changes as soon as anything but the page itself does. */
    fun state(): Map<Path, Pair<Long, FileTime>> =
        (others() + listOf(path.resolve(BOOK))).filter(Files::exists).associateWith {
            Files.size(it) to
                Files.getLastModifiedTime(it)
        }

    /** Removes every file that carries the guest's mark or code, and the page, on which his words may stand unmarked. */
    fun forget(guest: PanelGuest): Int {
        Files.deleteIfExists(path.resolve(PAGE))
        if (Files.exists(path.resolve(BASIS))) {
            // Whoever leaves is never kept because a file is damaged: then it goes as a whole.
            readBasis()?.let { save(it.without(guest.door.mark)) } ?: Files.delete(path.resolve(BASIS))
        }
        val signs = listOf(guest.door.mark, guest.door.code).flatMap { listOf(it, it.replace("-", "")) }
        val his =
            others().filter { file ->
                text(file).let { all -> signs.any { all.contains(it, ignoreCase = true) } }
            }
        his.forEach(Files::delete)
        return his.size
    }

    /** What only its name connects with the guest, and what is too large to be searched here. The owner looks himself. */
    fun unsure(guest: PanelGuest): List<Path> =
        Files.walk(path).use { all ->
            all
                .asSequence()
                .filter {
                    it != path &&
                        (it.name.contains(guest.name, ignoreCase = true) || Files.size(it) > LARGEST)
                }.toList()
        }

    private fun others(): List<Path> {
        val own = setOf(BOOK, PAGE, BASIS).map { path.resolve(it) }
        return Files.walk(path).use { all ->
            all.asSequence().filter { Files.isRegularFile(it) && it !in own }.toList()
        }
    }

    private fun text(file: Path) = if (Files.size(file) > LARGEST) "" else Files.readAllBytes(file).decodeToString()

    companion object {
        const val BOOK = "panel-book.json"
        const val PAGE = "panel-page.html"
        const val BASIS = "panel-counted.jsonl"
        private const val LARGEST = 16_000_000L
    }
}
