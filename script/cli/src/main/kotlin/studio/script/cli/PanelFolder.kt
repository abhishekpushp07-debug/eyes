package studio.script.cli

import studio.panel.PanelBasis
import studio.panel.PanelBook
import studio.panel.PanelFile
import studio.panel.PanelGuest
import studio.panel.PanelReply
import studio.panel.SaidOfEnding
import java.io.IOException
import java.nio.file.FileVisitResult.CONTINUE
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.FileTime
import kotlin.io.path.fileVisitor
import kotlin.io.path.name
import kotlin.streams.asSequence

/** What went with somebody who left. */
internal class Forgotten(
    val files: Int,
    val pages: Int,
    /** What only the owner can decide about: why, and where it lies. */
    val open: List<String>,
)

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

    /** Whoever has left stands in the sums already, and nothing here remembers that. So an old file of his counts no more. */
    fun knows(file: PanelFile): Boolean = !hasBook || book().find(file.mark.shown) != null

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

    /**
     * Removes every file that carries the guest's mark or code, and what was made here in which his words stand unmarked:
     * the endings, and each page under any name. An older page beside a new one tells what he did. Everything else is the
     * owner's own. It stays, and is named when it may hold something of him.
     */
    fun forget(guest: PanelGuest): Forgotten {
        SaidOfEnding.forget(path.toFile())
        val signs = listOf(guest.door.mark, guest.door.code).flatMap { listOf(it, it.replace("-", "")) }
        val all = everything()
        val his = all.filter { look(it).orEmpty().let { text -> signs.any { text.contains(it, ignoreCase = true) } } }
        val pages = (all - his).filter { it == path.resolve(PAGE) || PageStyle.isPage(look(it).orEmpty()) }
        val gone = (his + pages).toSet()
        // As long as his files are here, they say what he wrote. So they go last.
        val words = HisWords(his.flatMap { PanelFile.readWords(look(it).orEmpty()) }.map { it.text })
        val open =
            all.mapNotNull { file ->
                val why = if (file in gone) LINK.takeIf { target(file) != file } else doubt(file, guest, words)
                why?.let { "$it: ${target(file)}" }
            }
        pages.forEach(Files::delete)
        if (Files.exists(path.resolve(BASIS))) {
            // Whoever leaves is never kept because a file is damaged: then it goes as a whole.
            readBasis()?.let { save(it.without(guest.door.mark)) } ?: Files.delete(path.resolve(BASIS))
        }
        his.forEach(Files::delete)
        return Forgotten(his.size, pages.size, open)
    }

    /** Why the owner has to look himself, or nothing. */
    private fun doubt(
        file: Path,
        guest: PanelGuest,
        words: HisWords,
    ): String? {
        val text = look(file)
        return when {
            text != null && !isKnown(file, text) && words.areIn(text) -> "His words stand in it"
            text == null || NO_TEXT.any(text::contains) -> "It could not be searched"
            PageStyle.NAME in text -> "It looks like a page of ours"
            file.name.contains(guest.name, ignoreCase = true) -> "It bears his name"
            else -> null
        }
    }

    /** What others handed in, and the script. The same words are not his there. */
    private fun isKnown(
        file: Path,
        text: String,
    ) = PanelFile.read(text)?.skipped == NONE || ScriptSheet.read(file.name, text)?.text() == text

    /** Files, folders and links, without the book and the counts. A link to something in here is no second thing. */
    private fun everything(): List<Path> {
        val all = mutableListOf<Path>()
        Files.walkFileTree(
            path,
            fileVisitor {
                onPreVisitDirectory { folder, _ -> CONTINUE.also { all.add(folder) } }
                onVisitFile { file, _ -> CONTINUE.also { all.add(file) } }
                onVisitFileFailed { file, _ -> CONTINUE.also { all.add(file) } }
            },
        )
        val own = setOf(path, path.resolve(BOOK), path.resolve(BASIS))
        return all.filter { it !in own && it.name != LISTING && (target(it) == it || !target(it).startsWith(path)) }
    }

    /** Where a link leads, and everything else itself. */
    private fun target(file: Path): Path =
        if (Files.isSymbolicLink(file)) file.resolveSibling(Files.readSymbolicLink(file)).normalize() else file

    /** Nothing when it cannot be searched here: too large, locked, or behind a link that leads to a folder or nowhere. */
    private fun look(file: Path): String? =
        try {
            when {
                Files.isDirectory(file, NOFOLLOW_LINKS) && Files.isReadable(file) -> ""
                Files.isRegularFile(file) && Files.size(file) <= LARGEST -> text(file)
                else -> null
            }
        } catch (_: IOException) {
            null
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
        private const val NONE = 0
        private const val LINK = "Only the link to it was deleted"

        /** What a Mac notes down of every folder. */
        private const val LISTING = ".DS_Store"

        /** A picture, a packed file, or a text in an older writing. */
        private val NO_TEXT = listOf('\u0000', '\uFFFD')
    }
}
