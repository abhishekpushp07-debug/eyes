package studio.script.compiler.book

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.FileDeclarations
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bindSeason
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.FileOrigin
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The practice cast with a script of the test's own: Ash plays, Nell and Kit write. */
@Suppress("LongParameterList")
internal class SmallTitle(
    private val folder: Path,
    private val scripts: List<String>,
    private val bindings: List<String> = emptyList(),
    files: String? = null,
    history: String? = null,
    patterns: String = "",
    book: String? = null,
) {
    init {
        val model = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val title = Files.readString(model.resolve("title.toml"))
        val entries =
            scripts.indices.joinToString {
                "{id=\"e${it.inc()}\", number=${it.inc()}, file=\"e${it.inc()}.story\"}"
            }
        val list = title.substringAfter("episodes = [").substringBefore("\n]")
        put("title.toml", title.replace(list, entries) + patterns)
        val cast = Files.readString(model.resolve("cast.toml"))
        put("cast.toml", if (history == null) cast else cast.replace(CHATS, "$0\npreexisting = true"))
        history?.let { put("seeds.toml", it) }
        files?.let { put("files.toml", it) }
        book?.let { put(TimelineBook.FILE, it) }
        scripts.forEachIndexed { index, text -> put("seasons/s1/e${index.inc()}.story", text.trimIndent() + "\n") }
        bindings.forEachIndexed { index, text -> put("seasons/s1/e${index.inc()}.bind.toml", text) }
    }

    val source: TitleSource = assertNotNull(ManifestReader.read(folder).getOrNull())
    val tree: SeasonTree = bindSeason(source, source.manifest.seasons.single(), false)
    val season: CheckedSeason by lazy { checkSeason(source, source.manifest.seasons.single()) }
    val directory: FileDeclarations? = source.fileDeclarations().getOrNull()

    fun input(season: CheckedSeason = this.season) = input(source, season)

    fun episode(number: Int): FileOrigin = FileOrigin(tree.season.id, number)

    fun read(book: String): Outcome<TimelineBook> {
        put(TimelineBook.FILE, book)
        val toml = assertNotNull(TomlSource.read(folder.resolve(TimelineBook.FILE)).getOrNull())
        return TimelineBook.read(toml, source, listOf(tree), directory)
    }

    fun book(text: String): TimelineBook {
        val result = read(text)
        assertEquals(emptyList(), result.problemsOrEmpty())
        return assertNotNull(result.getOrNull())
    }

    private fun put(
        name: String,
        text: String,
    ) {
        val path = folder.resolve(name)
        Files.createDirectories(path.parent)
        Files.writeString(path, text)
    }

    private companion object {
        val CHATS = Regex("kind = \"(CHAT|GROUP)\"")
    }
}

/** What was said, and the text of the line it was said about. */
internal fun Problem.at(book: String): Pair<String, String> =
    message to book.lines()[assertNotNull(ref).line.dec()].trim()

/** The one thing that is wrong with [book]: what the writer reads, and the line it stands at. */
internal fun SmallTitle.refused(book: String): Pair<String, String> {
    val problems = read(book).problemsOrEmpty()
    return assertNotNull(problems.singleOrNull(), "$problems").at(book)
}

/** A checked season as the rules of the phases see it. */
internal fun input(
    source: TitleSource,
    season: CheckedSeason,
) = SeasonInput(source, season.tree, season.episodes)
