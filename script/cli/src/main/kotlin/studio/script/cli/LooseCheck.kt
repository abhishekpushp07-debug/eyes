package studio.script.cli

import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.TitleId
import studio.script.compiler.ast.AstBuilder
import studio.script.compiler.ast.Item
import studio.script.compiler.checkDraft
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.report.EmojiAudit
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.ThreadNames
import studio.script.model.TitleManifest
import studio.script.model.Vocab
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
private const val ZERO = 0
private const val DIGITS = 2
private val chapterName = Regex("e[0-9]{2}")
private val boundary = Regex("""^(?:\d{1,2}:\d{2} · )?(?:(?:Scene|Page) · .+|.+ · your day page)$""")
private val eventTime = Regex("""^\d{1,2}:\d{2} · """)
private val spoken = Regex("""([^:]+):\s*"[^"]*".*""")
private const val DRAFT_VERSION = 1
private val events =
    EventGrammar(TitleManifest(TitleId("draft"), "Draft", DRAFT_VERSION, DRAFT_VERSION, seasons = emptyList()))

/** Only numbers and diagnostic keys can leave the in-memory checker. */
internal fun checkLoose(folder: Path): List<LooseChapter> = checkLoose(readChapters(folder), folder)

internal fun checkLoose(
    sources: List<DraftSource>,
    folder: Path,
): List<LooseChapter> {
    val drafts = readDrafts(sources, declared(folder, "Places").map(Fold::normalize).toSet())
    if (drafts.isEmpty()) return emptyList()
    val pieces = drafts.flatMap { draft -> draft.pieces.map { Piece(draft, it) } }
    val episodes = pieces.mapIndexed { index, piece -> piece.parse(index.inc()) }
    val owners = episodes.mapIndexed { index, episode -> episode.entry.file to pieces[index] }.toMap()
    for (problem in checkDraft(episodes, contacts(episodes))) {
        // This cast comes from dialogue alone. A group member may never speak.
        if (problem.code == ProblemCode.SEMANTIC_CONTACT_UNKNOWN && problem.severity == Severity.WARNING) continue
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

internal fun leavesPhone(
    body: String,
    places: Set<String>,
    chats: Set<String>,
): Boolean {
    if (boundary.matches(body) || events.classify(body).kind == EventKinds.CALL_ENDED) return true
    val event = body.replaceFirst(eventTime, "")
    val place = event.substringBefore(" · ", "")
    val speaker = spoken.matchEntire(event)?.groupValues?.get(PREFIX)
    return Fold.normalize(place) in places || (speaker != null && Fold.normalize(speaker.trim()) !in chats)
}

/** The one place of a chapter among drafts, `e02/e02.txt`. */
internal fun Path.script(number: Int): Path {
    val name = "e${"$number".padStart(DIGITS, '0')}"
    return resolve(name).resolve("$name.txt")
}

internal fun readChapters(folder: Path): List<DraftSource> {
    require(Files.isDirectory(folder, NOFOLLOW_LINKS))
    val paths =
        Files.newDirectoryStream(folder).use { entries ->
            entries.filter { chapterName.matches(it.fileName.toString()) }.sorted()
        }
    return paths.mapNotNull { path ->
        require(Files.isDirectory(path, NOFOLLOW_LINKS))
        val script = path.resolve("${path.fileName}.txt")
        if (Files.notExists(script, NOFOLLOW_LINKS)) return@mapNotNull null
        require(Files.isRegularFile(script, NOFOLLOW_LINKS))
        val bytes = Files.newInputStream(script, NOFOLLOW_LINKS).use { it.readBytes() }
        val number =
            path.fileName
                .toString()
                .drop(PREFIX)
                .toInt()
        DraftSource(number, bytes)
    }
}

private fun readDrafts(
    sources: List<DraftSource>,
    places: Set<String>,
): List<LooseDraft> {
    val vocab = Vocab()
    val chats =
        sources
            .asSequence()
            .flatMap { it.lines }
            .filterIsInstance<RawLine.Thread>()
            .flatMap {
                val heading = it.chatName()
                sequenceOf(heading, ThreadNames.classify(heading, vocab).value.title)
            }.map(Fold::normalize)
            .toSet()
    val marks = mutableMapOf<String, Pair<String, String>>()
    return sources.map { source ->
        LooseDraft(source.number, marks, places, chats).apply {
            read(source.lines, source.findings, source.lineCount)
        }
    }
}

internal class DraftSource(
    val number: Int,
    bytes: ByteArray,
) {
    val lines = mutableListOf<RawLine>()
    val raw = mutableListOf<String>()
    var lineCount = ZERO
        private set
    val findings: List<Problem> =
        EmojiAudit.inspectScript("chapter.txt", bytes) { ref, text ->
            lineCount = ref.line
            raw.add(text)
            Lexer.lex(text, ref.line)?.let(lines::add)
        }
}

internal fun RawLine.Thread.chatName(): String = text.removePrefix("CALL · ").trim()

/** What RULES.md names on one line, as in `Places: Office, Courtyard`. */
internal fun declared(
    folder: Path,
    head: String,
): List<String> {
    val rules = folder.resolve("RULES.md")
    if (Files.notExists(rules, NOFOLLOW_LINKS)) return emptyList()
    require(Files.isRegularFile(rules, NOFOLLOW_LINKS))
    return Files.newInputStream(rules, NOFOLLOW_LINKS).bufferedReader().use { reader ->
        reader
            .lineSequence()
            .map(String::trim)
            .firstOrNull { it.startsWith("$head:") }
            ?.substringAfter(':')
            ?.split(',')
            .orEmpty()
            .map(String::trim)
            .filter(String::isNotEmpty)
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

internal fun contacts(episodes: List<SeasonEpisode>): List<Contact> {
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
