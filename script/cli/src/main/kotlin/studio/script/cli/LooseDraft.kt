package studio.script.cli

import studio.kernel.Fold
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.TitleId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.MessageParser
import studio.script.compiler.parse.OptionParser
import studio.script.compiler.parse.RawMessage
import studio.script.compiler.report.EmojiAudit
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaTags
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.TitleManifest
import studio.script.model.Vocab

private val film = Regex("""\[video, [0-9]+\.[0-5][0-9]]""")
private val annotations = listOf("MEDIA:", "HINT 1:", "HINT 2:", "REAL TIME:", "TICKS:", "SEEN:", "DRAFT:")
private val boundary = Regex("""^(?:\d{1,2}:\d{2} · )?(?:(?:Scene|Page) · .+|.+ · your day page)$""")
private const val DRAFT_VERSION = 1
private val events =
    EventGrammar(TitleManifest(TitleId("draft"), "Draft", DRAFT_VERSION, DRAFT_VERSION, seasons = emptyList()))
private val search = Regex("""HOW:\s+search\s+"([^"]*)"""")

internal class LooseDraft(
    val number: Int,
    private val marks: MutableMap<String, Pair<String, String>>,
) {
    val pieces = mutableListOf(mutableListOf<RawLine>())
    private val problems = linkedSetOf<LooseProblem>()
    private val vocab = Vocab()
    private var phone: String? = null
    private val history = mutableMapOf<String?, MutableList<String>>()
    private val searches = mutableListOf<LooseProblem>()
    private var away: Int? = null
    private var fuse: Int? = null
    private var needsThread = false
    private var lockNext = false
    private var lockedEnding = false
    private var same: RawLine.Note? = null
    private var lines = ZERO
    private var messages = ZERO
    private var questions = ZERO
    private var answers = ZERO
    private var sets = ZERO
    private var reads = ZERO
    private var pictures = ZERO
    private var voices = ZERO
    private var films = ZERO
    private var notes = ZERO

    fun read(bytes: ByteArray) {
        val noteLines = mutableSetOf<Int>()
        var inChoice = false
        val pendingNotes = mutableListOf<RawLine.Note>()
        val findings =
            EmojiAudit.inspectScript("chapter.txt", bytes) { ref, text ->
                lines = ref.line
                val line = Lexer.lex(text, ref.line) ?: return@inspectScript
                if (line is RawLine.Note) {
                    val known = annotation(line)
                    if (known) noteLines.add(ref.line)
                    if (inChoice) {
                        pendingNotes.add(line)
                    } else if (!known) {
                        accept(line)
                    }
                } else {
                    flush(pendingNotes, noteLines, line is RawLine.Option)
                    pendingNotes.clear()
                    inChoice = line is RawLine.Prompt || line is RawLine.Option
                    accept(line)
                }
            }
        flush(pendingNotes, noteLines, false)
        findings.filterNot { it.ref?.line in noteLines }.forEach(::record)
        finishPiece()
    }

    // A loose draft may close on a locked item instead of a notification.
    fun needsEnding(piece: List<RawLine>): Boolean = piece === pieces.last() && !lockedEnding

    private fun flush(
        pending: List<RawLine.Note>,
        annotations: Set<Int>,
        beforeAnswer: Boolean,
    ) {
        for (note in pending) {
            if (beforeAnswer) {
                issue("LOOSE_NOTE_BETWEEN", note.line)
            } else if (note.line !in annotations) {
                accept(note)
            }
        }
    }

    fun record(problem: Problem) = issue(problem.code.name, problem.ref?.line ?: FIRST)

    fun issue(
        code: String,
        line: Int,
    ) {
        problems.add(LooseProblem(code, line))
    }

    fun report(): LooseChapter {
        val counts =
            LooseCounts(lines, messages, questions, answers, sets, reads, pieces.size, pictures, voices, films, notes)
        return LooseChapter(number, counts, problems.sortedWith(compareBy({ it.line }, { it.code })))
    }

    fun countFlags(ast: EpisodeAst) {
        ast.items.forEach {
            if (it is Item.Choice) sets += it.options.sumOf { option -> option.flags.size }
            if (it is Item.BranchOpen) reads += it.expr.flags.size
        }
    }

    private fun accept(line: RawLine) {
        track(line)
        val message = (line as? RawLine.Candidate)?.let { MessageParser.parse(it, "chapter.txt", vocab).getOrNull() }
        if (line !is RawLine.Note) same?.let { match(it, message) }
        if (message == null) {
            val entry = if (line is RawLine.Thread) line.copy(text = line.text.removePrefix("CALL · ")) else line
            pieces.last().add(entry)
        } else {
            if (needsThread) issue("LOOSE_THREAD_NEEDED", line.line)
            countMessage(message)
            // Only the agreed film tag is new. Other tags on this line still go to the compiler.
            pieces.last().add(RawLine.Candidate(line.line, line.text.replace(film, "")))
        }
    }

    private fun track(line: RawLine) {
        lockedEnding = lockNext && line is RawLine.Event
        lockNext = false
        when (line) {
            is RawLine.Prompt -> {
                questions++
                problems.addAll(searches)
                searches.clear()
                finishFuse()
            }

            is RawLine.Option -> {
                answers++
                val option = OptionParser.parse(line, "chapter.txt", followsPrompt = true).getOrNull()
                if (option?.outcome?.startsWith('"') == true) issue("LOOSE_SPEAKER_MISSING", line.line)
            }

            is RawLine.Event -> {
                val body = line.text.trim()
                if (boundary.matches(body) || events.classify(body).kind == EventKinds.CALL_ENDED) needsThread = true
            }

            is RawLine.Thread -> {
                needsThread = false
            }

            else -> {
                return
            }
        }
    }

    private fun countMessage(message: RawMessage) {
        messages++
        history.getOrPut(phone) { mutableListOf() }.add(Fold.normalize(message.text))
        films += film.findAll(message.text).count()
        val ref = SourceRef("chapter.txt", message.line)
        val item = Item.Message(message.time, message.who, message.text, message.me, ref)
        for (media in MediaTags.extract(item).value.media) {
            when (media) {
                is Media.Voice -> voices++
                is Media.Photo -> pictures += media.count
                is Media.Screenshot -> pictures += media.count
                is Media.Scan -> pictures += media.count
                else -> Unit
            }
        }
    }

    private fun annotation(line: RawLine.Note): Boolean {
        val text = line.text.trim()
        when {
            text.startsWith("PHONE:") -> {
                nextPhone(text.substringAfter(':').substringBefore(',').trim())
                return true
            }

            text.startsWith("AWAY:") -> {
                away?.let { issue("LOOSE_AWAY_UNCLOSED", it) }
                away = line.line
            }

            text == "AWAY END" -> {
                if (away == null) issue("LOOSE_AWAY_UNEXPECTED", line.line)
                away = null
            }

            text.startsWith("SAME:") -> {
                same?.let { issue("LOOSE_SAME_MISSING", it.line) }
                same = line
            }

            !draftNote(text, line.line) -> {
                return false
            }
        }
        notes++
        return true
    }

    private fun draftNote(
        text: String,
        line: Int,
    ): Boolean {
        when {
            text.startsWith("HOW:") -> {
                search.matchEntire(text)?.let {
                    val key = Fold.normalize(it.groupValues[FIRST])
                    val found = history[phone].orEmpty().count { body -> key.isNotEmpty() && key in body }
                    if (found != FIRST) searches.add(LooseProblem(SEARCH_COUNT, line, found))
                }
            }

            text.startsWith("FUSE:") -> {
                finishFuse()
                fuse = line
            }

            text.startsWith("IF NO ANSWER:") -> {
                fuse = null
            }

            text.startsWith("LOCKED:") -> {
                lockNext = true
            }

            else -> {
                return annotations.any(text::startsWith)
            }
        }
        return true
    }

    private fun match(
        marker: RawLine.Note,
        message: RawMessage?,
    ) {
        same = null
        val id = marker.text.substringAfter(':').trim()
        if (id.isEmpty() || message == null) {
            issue("LOOSE_SAME_MISSING", marker.line)
            return
        }
        val content = message.time to message.text
        val previous = marks.putIfAbsent(id, content)
        if (previous != null && previous != content) issue("LOOSE_SAME_MISMATCH", message.line)
    }

    private fun nextPhone(name: String) {
        finishPiece()
        lockedEnding = false
        lockNext = false
        val first = pieces.first()
        if (phone != null || first.any { it !is RawLine.Header && it !is RawLine.Note }) {
            val header = first.firstOrNull() as? RawLine.Header
            pieces.add(listOfNotNull<RawLine>(header).toMutableList())
        }
        phone = name
    }

    private fun finishFuse() {
        fuse?.let { issue("LOOSE_FUSE_UNPAIRED", it) }
        fuse = null
    }

    private fun finishPiece() {
        searches.clear()
        finishFuse()
        needsThread = false
        away?.let { issue("LOOSE_AWAY_UNCLOSED", it) }
        same?.let { issue("LOOSE_SAME_MISSING", it.line) }
        away = null
        same = null
    }

    private companion object {
        const val ZERO = 0
        const val FIRST = 1
    }
}
