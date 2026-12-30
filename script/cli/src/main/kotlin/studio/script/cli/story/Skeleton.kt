package studio.script.cli.story

import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.ProblemCode
import studio.kernel.Slug
import studio.kernel.SourceRef
import studio.kernel.TitleId
import studio.script.cli.DraftSource
import studio.script.cli.contacts
import studio.script.cli.whole
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolveDraft
import studio.script.model.Cast
import studio.script.model.ThreadKind
import studio.script.model.Vocab
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readBytes
import kotlin.io.path.readText

/** All chapters of the title as the check reads them, new and old, with the words that open a tool. */
internal class LooseSeason(
    val chapters: List<SeasonEpisode>,
    val vocab: Vocab,
    val sources: List<DraftSource>,
    /** What each chapter is called in the title, by its number. */
    val files: Map<Int, String>,
) {
    companion object {
        fun read(
            chapters: List<ChapterFile>,
            vocab: Vocab,
        ): LooseSeason {
            val sources = chapters.map { DraftSource(it.number, it.file.readBytes()) }
            val whole = sources.map { it.whole() }
            val files = chapters.associate { it.number to it.name }
            return LooseSeason(resolveDraft(whole, contacts(whole), vocab).tree.episodes, vocab, sources, files)
        }
    }
}

/**
 * What a title needs beside its chapters, made from what the chapters say: every file by its path in the title.
 * Rows are only ever added at the end, so nothing the writer typed is touched. What only the writer knows ends in `# ?`.
 */
internal object Skeleton {
    /** Chapters or bindings lie in the title's folder, and the file that says what belongs together is gone. */
    const val GONE: String = "STORY_TITLE_GONE"
    const val RENAMED: String = "STORY_CHAPTER_RENAMED"

    fun of(
        season: LooseSeason,
        id: TitleId,
    ): Map<String, String> {
        val people = People(season.chapters, season.vocab)
        val head =
            mapOf(
                TITLE to season.head(id),
                CAST to "$HEAD\n${me(people)}",
                PHONES to "$HEAD\n",
            )
        return Rows(season, people, SEASON, Names(listOf(ME))).added().mapValues { (path, rows) ->
            head[path].orEmpty() + rows
        }
    }

    /** Only the files that change, whole. A second run over the same chapters gives none. */
    fun missing(
        title: TitleSource,
        season: LooseSeason,
    ): Map<String, String> {
        val written = title.manifest.seasons
        val people = People(season.chapters, title.manifest.vocab, title.written)
        val names =
            Names(
                title.written.contacts.map { it.id.value },
                title.written.threads.map { it.id.value },
                written.last().episodes.map { it.number },
                written.flatMap { it.episodes }.map { it.id.value },
                owned.findAll(title.titleDir.text(PHONES).orEmpty()).map { it.groupValues.last() }.toSet(),
            )
        val folder = title.titleDir
        return Rows(season, people, written.last().id.value, names, title.written)
            .added()
            .filter { (path, rows) -> rows.isNotEmpty() && !(path.endsWith(BINDINGS) && folder.resolve(path).exists()) }
            .mapValues { (path, rows) ->
                val old = folder.text(path) ?: "$HEAD\n"
                (if (old.endsWith("\n")) old else old + "\n") + rows
            }
    }

    /** Whether somebody has put anything into the seasons of the title at [folder]. */
    fun hasSeasons(folder: Path): Boolean =
        folder
            .resolve("seasons")
            .toFile()
            .walk()
            .any { it.isFile && !it.name.startsWith('.') }

    /** Chapters whose first line gives another name than title.toml, which the player reads in the list of episodes. */
    fun renamed(
        title: TitleSource,
        season: LooseSeason,
    ): List<Doubt> {
        val names =
            title.manifest.seasons
                .last()
                .episodes
                .associate { it.number to it.name }
        return season.chapters.filter { it.ast != null && it.ast?.title != names[it.number] }.map {
            Doubt(RENAMED, SourceRef(season.files.getValue(it.number), FIRST))
        }
    }

    /** What the title at [folder] has of its files by now. */
    fun files(folder: Path): Map<String, String> =
        listOf(TITLE, CAST, PHONES).mapNotNull { path -> folder.text(path)?.let { path to it } }.toMap()

    /** A line of these files that still holds `# ?` waits for the writer. */
    fun open(files: Map<String, String>): List<Doubt> =
        files.flatMap { (path, text) ->
            text.lines().mapIndexedNotNull { index, line ->
                Doubt(ProblemCode.STORY_TITLE_OPEN.name, SourceRef(path, index.inc())).takeIf { OPEN in line }
            }
        }

    private fun LooseSeason.head(id: TitleId): String {
        val name = id.value.split('-').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
        val words = vocab.tools.entries.map { (word, tool) -> "${word.key()} = ${tool.text()}" }
        val opened =
            chapters.flatMap { it.ast?.items.orEmpty() }.filterIsInstance<Item.ThreadSwitch>().map {
                it.name
                    .trim()
            }
        val apps = People.apps.filter { it in opened }
        return listOfNotNull(
            HEAD,
            "id = ${id.value.text()}",
            "name = ${name.text()} $OPEN What is the story called?",
            "version = 1",
            "engineApi = 1",
            "locale = \"en\" $OPEN Which language is it in? \"hi-Latn-IN\" is Hindi in Latin letters.",
            "blurb = \"\" $OPEN One line for the shelf that gives nothing away.",
            "",
            "[vocab]",
            "quotedSpeech = ${vocab.quotedSpeech}",
            apps.takeIf { it.isNotEmpty() }?.let { "appNames = [${it.joinToString { app -> app.text() }}]" },
            words.takeIf { it.isNotEmpty() }?.let { "tools = { ${it.joinToString()} }" },
            if (chapters.any { it.countsTrust() }) METER else null,
            "",
            "[[seasons]]",
            "id = ${SEASON.text()}",
            "name = \"Season 1\"",
            "",
        ).joinToString("\n")
    }

    /** On several phones ME is whoever holds one. On a single phone the player is somebody. */
    private fun me(people: People): String {
        val ask = if (people.owners.isEmpty()) " $OPEN Whose phone is it?" else ""
        return row("contacts", "id = \"$ME\"", "name = \"ME\"$ask", "kind = \"ME\"", "aliases = [\"ME\"]").trimStart()
    }

    private fun SeasonEpisode.countsTrust() =
        ast?.items.orEmpty().filterIsInstance<Item.Choice>().any { ask ->
            ask.options.any { TRUST.any(it.tokens::contains) }
        }

    /** What the title has already, so that no id is given twice. */
    private class Names(
        val contacts: List<String>,
        val threads: List<String> = emptyList(),
        val episodes: List<Int> = emptyList(),
        val rows: List<String> = emptyList(),
        val phones: Set<String> = emptySet(),
    )

    private class Rows(
        private val season: LooseSeason,
        private val people: People,
        private val folder: String,
        private val taken: Names,
        private val cast: Cast = Cast(emptyList()),
    ) {
        private val new = season.chapters.filter { it.number !in taken.episodes }.sortedBy { it.number }
        private val ids = named(people.fresh.map { it.name }, taken.contacts)

        fun added(): Map<String, String> =
            mapOf(
                TITLE to new.joinToString("", transform = ::episode),
                CAST to people.fresh.joinToString("") { contact(it.name) } + threads(),
                PHONES to
                    people.owners
                        .map(
                            ::id,
                        ).distinct()
                        .filterNot { it in taken.phones }
                        .joinToString("", transform = ::phone),
            ).filterNot { (path, rows) -> path == PHONES && rows.isEmpty() } +
                new.associate { "seasons/$folder/e${it.number}$BINDINGS" to "# $BINDING" }

        private fun episode(chapter: SeasonEpisode): String {
            val number = chapter.number
            val name = chapter.ast?.title.orEmpty()
            // A second season counts from one again.
            val id = "e$number".let { if (it in taken.rows) "$folder-$it" else it }
            return row(
                "seasons.episodes",
                "id = ${id.text()}",
                "number = $number",
                "file = ${season.files.getValue(number).text()}",
                "name = ${name.text()}",
            )
        }

        private fun contact(name: String): String {
            val kind = if (name.startsWith("+")) "UNKNOWN_NUMBER" else "PERSON"
            return row("contacts", "id = ${ids.getValue(name).text()}", "name = ${name.text()}", "kind = \"$kind\"")
        }

        private fun threads(): String {
            val open = people.headings.filter { it.written !in People.apps && cast.thread(it.written) == null }
            val given = named(open.map { it.written }, taken.threads)
            return open.joinToString("") { heading ->
                val direct = heading.direct && (heading.form.title in ids || cast.resolve(heading.form.title) != null)
                val others = if (direct) listOf(heading.form.title) else heading.senders.toList()
                val members = listOf(ME) + others.map(::id)
                val host =
                    if (heading.form.kind in
                        setOf(ThreadKind.SMS, ThreadKind.UNKNOWN_NUMBER)
                    ) {
                        "messages"
                    } else {
                        "chat"
                    }
                row(
                    "threads",
                    "id = ${given.getValue(heading.written).text()}",
                    "written = ${heading.written.text()}",
                    "title = ${heading.form.title.text()}",
                    "kind = \"${heading.form.kind}\"",
                    "host = \"$host\"",
                    "members = [${members.distinct().joinToString { it.text() }}]",
                )
            }
        }

        private fun phone(owner: String) =
            row("phone", "id = ${owner.replace("-", "").text()}", "owner = ${owner.text()}")

        private fun id(name: String): String = cast.resolve(name)?.id?.value ?: ids.getValue(name)
    }

    /** An id for each name, with a number behind it when two would be the same. */
    private fun named(
        names: List<String>,
        taken: List<String>,
    ): Map<String, String> {
        val used = taken.toMutableSet()
        return names.associateWith { name ->
            val slug = Slug.of(name)
            generateSequence(SECOND, Int::inc).map { "$slug-$it" }.let { sequenceOf(slug) + it }.first(used::add)
        }
    }

    private fun row(
        table: String,
        vararg fields: String,
    ) = "\n[[$table]]\n${fields.joinToString("\n")}\n"

    private val owned = Regex("""(?m)^\s*owner\s*=\s*"([^"]+)"""")
    private val bare = Regex("[A-Za-z0-9_-]+")

    private fun String.key() = if (bare.matches(this)) this else text()

    /** What JSON writes between quotes, TOML reads as the same text. */
    private fun String.text() = JsonPrimitive(this).toString()

    private fun Path.text(file: String): String? = resolve(file).takeIf { it.exists() }?.readText()

    private const val TITLE = "title.toml"
    private const val CAST = "cast.toml"
    private const val PHONES = "book/phones.toml"
    private const val BINDINGS = ".bind.toml"
    private const val SEASON = "s1"
    private const val ME = "me"
    private const val FIRST = 1
    private const val SECOND = 2
    private val TRUST = listOf("M+", "M-")
    private const val OPEN = "# ?"
    private const val HEAD = "# Made from the chapters, and yours to change: the studio only adds rows at the end."
    private const val BINDING = "Answers and pictures of this chapter, as in docs/bindings/README.md.\n"
    private const val METER = "\n[[meters]]\nid = \"trust\"\nup = \"M+\"\ndown = \"M-\"\nstart = 0\nmin = -3\nmax = 3"
}
