package studio.script.cli

import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.MessageParser
import studio.script.compiler.parse.RawMessage
import studio.script.compiler.report.EmojiAudit
import studio.script.compiler.resolve.Media
import studio.script.compiler.resolve.MediaTags
import studio.script.model.Vocab

private val film = Regex("""\[video, [0-9]+\.[0-5][0-9]]""")
private val annotations = listOf("MEDIA:", "HOW:", "HINT 1:", "HINT 2:", "REAL TIME:", "TICKS:")

internal class LooseDraft(
    val number: Int,
    private val marks: MutableMap<String, Pair<String, String>>,
) {
    val pieces = mutableListOf(mutableListOf<RawLine>())
    private val problems = linkedSetOf<LooseProblem>()
    private val vocab = Vocab()
    private var phone = false
    private var away: Int? = null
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
        val findings =
            EmojiAudit.inspectScript("chapter.txt", bytes) { ref, text ->
                lines = ref.line
                val line = Lexer.lex(text, ref.line) ?: return@inspectScript
                if (line is RawLine.Note && annotation(line)) noteLines.add(ref.line) else accept(line)
            }
        findings.filterNot { it.ref?.line in noteLines }.forEach(::record)
        finishPiece()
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
        if (line is RawLine.Prompt) questions++
        if (line is RawLine.Option) answers++
        val message = (line as? RawLine.Candidate)?.let { MessageParser.parse(it, "chapter.txt", vocab).getOrNull() }
        if (line !is RawLine.Note) same?.let { match(it, message) }
        if (message == null) {
            pieces.last().add(line)
        } else {
            countMessage(message)
            // Only the agreed film tag is new. Other tags on this line still go to the compiler.
            pieces.last().add(RawLine.Candidate(line.line, line.text.replace(film, "")))
        }
    }

    private fun countMessage(message: RawMessage) {
        messages++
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
                nextPhone()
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

            annotations.none(text::startsWith) -> {
                return false
            }
        }
        notes++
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

    private fun nextPhone() {
        finishPiece()
        val first = pieces.first()
        if (phone || first.any { it !is RawLine.Header && it !is RawLine.Note }) {
            val header = first.firstOrNull() as? RawLine.Header
            pieces.add(listOfNotNull<RawLine>(header).toMutableList())
        }
        phone = true
    }

    private fun finishPiece() {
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
