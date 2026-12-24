package studio.script.cli

import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.ProblemCode
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.ast.Item
import studio.script.compiler.checkDraft
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path

internal const val SEARCH_COUNT = "LOOSE_SEARCH_COUNT"

internal data class LooseProblem(
    val code: String,
    val line: Int,
    val found: Int? = null,
)

internal data class LooseChapter(
    val number: Int,
    val counts: LooseCounts,
    val problems: List<LooseProblem>,
)

@Suppress("LongParameterList")
internal data class LooseCounts(
    val lines: Int,
    val messages: Int,
    val questions: Int,
    val answers: Int,
    val flagsSet: Int,
    val flagsRead: Int,
    val pieces: Int,
    val pictures: Int,
    val voiceNotes: Int,
    val films: Int,
    val notes: Int,
)

private const val PREFIX = 1
private val chapterName = Regex("e[0-9]{2}")

/** Only numbers and diagnostic keys can leave the in-memory checker. */
internal fun checkLoose(folder: Path): List<LooseChapter> {
    val drafts = readDrafts(folder)
    if (drafts.isEmpty()) return emptyList()
    val pieces = drafts.flatMap { draft -> draft.pieces.map { Piece(draft, it) } }
    val episodes = pieces.mapIndexed { index, piece -> piece.parse(index.inc()) }
    val owners = episodes.mapIndexed { index, episode -> episode.entry.file to pieces[index] }.toMap()
    for (problem in checkDraft(episodes, contacts(episodes))) {
        val owner = owners[problem.ref?.file?.substringAfterLast('/')] ?: pieces.first()
        if (problem.code == ProblemCode.SEMANTIC_EPISODE_NO_ENDING &&
            !owner.draft.needsEnding(owner.lines)
        ) {
            continue
        }
        owner.draft.record(problem)
    }
    return drafts.map { it.report() }
}

private fun readDrafts(folder: Path): List<LooseDraft> {
    require(Files.isDirectory(folder, NOFOLLOW_LINKS))
    val paths =
        Files.newDirectoryStream(folder).use { entries ->
            entries.filter { chapterName.matches(it.fileName.toString()) }.sorted()
        }
    val marks = mutableMapOf<String, Pair<String, String>>()
    return paths.mapNotNull { path ->
        require(Files.isDirectory(path, NOFOLLOW_LINKS))
        val script = path.resolve("${path.fileName}.txt")
        if (Files.notExists(script, NOFOLLOW_LINKS)) return@mapNotNull null
        require(Files.isRegularFile(script, NOFOLLOW_LINKS))
        val bytes = Files.newInputStream(script, NOFOLLOW_LINKS).use { it.readBytes() }
        LooseDraft(
            path.fileName
                .toString()
                .drop(PREFIX)
                .toInt(),
            marks,
        ).apply { read(bytes) }
    }
}

private data class Piece(
    val draft: LooseDraft,
    val lines: List<RawLine>,
) {
    fun parse(number: Int): SeasonEpisode {
        val file = "piece$number.txt"
        val result = EpisodeParser.parse(lines, file).flatMap(AstBuilder::build)
        val ast = result.getOrNull()
        if (ast != null && ast.number != draft.number) {
            draft.issue(ProblemCode.SEMANTIC_EPISODE_GAP.name, lines.first().line)
        }
        ast?.let(draft::countFlags)
        val entry = EpisodeRef(EpisodeId("piece$number"), number, file)
        return SeasonEpisode(entry, ast?.copy(number = number), result.problemsOrEmpty())
    }
}

private fun contacts(episodes: List<SeasonEpisode>): List<Contact> {
    val names = linkedSetOf("ME")
    for (item in episodes.asSequence().flatMap { it.ast?.items.orEmpty() }) {
        if (item is Item.Message) names.add(item.who)
        if (item !is Item.Choice) continue
        for (option in item.options) {
            val speaker = option.outcome.substringBefore(": ", "").trim()
            if (speaker.isNotEmpty()) names.add(speaker)
        }
    }
    return names.mapIndexed { index, name ->
        val kind = if (name == "ME") ContactKind.ME else ContactKind.PERSON
        Contact(ContactId("speaker$index"), name, kind = kind)
    }
}
