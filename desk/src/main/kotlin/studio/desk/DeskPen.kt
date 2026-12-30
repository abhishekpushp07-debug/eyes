package studio.desk

import studio.kernel.Outcome
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.Stroke
import studio.sim.DeskBook

/** The hand that binds: it shows the words it would write, writes them after a yes, and takes them back. */
internal class DeskPen(
    book: DeskBook,
) {
    /** What the hand points at now, and what would change in the file, or why nothing can. */
    private class Pointing(
        val touch: Touch,
        val stroke: Stroke?,
        val refusal: String,
    )

    /** [first]: there was no file before it. */
    private class Written(
        val stroke: Stroke,
        val first: Boolean,
    )

    private val file = PenFile(book.binding, book.folder)
    private val written = mutableListOf<Written>()

    /** The file as it was when somebody last looked. What is shown and what is written is made from it. */
    private var text = file.read()
    private var pointing: Pointing? = null

    var book: DeskBook = book
        private set

    @Volatile
    var table: DeskTable = DeskTable(book)
        private set

    fun point(touch: Touch) {
        text = file.read()
        val refusal = table.refusal(touch.on)
        if (refusal != null) {
            pointing = Pointing(touch, null, refusal)
            return
        }
        val line = line(touch.answer)
        val outcome = book.hand.answer(text.orEmpty(), line, touch.on.pointed(line.file), touch.beside)
        val stroke = outcome.getOrNull()
        val same = "The answer has this already".takeIf { stroke != null && stroke.old == stroke.new }
        pointing = Pointing(touch, stroke, same ?: outcome.reason())
    }

    fun drop() {
        pointing = null
    }

    /** Writes what the hand points at, and says what came of it. */
    fun write(): String {
        val now = pointing?.takeIf { it.refusal.isEmpty() } ?: return ""
        val old = text
        if (!file.write(old, drawn())) {
            val words = turned("Nothing was written, because the file has changed on disk since you pointed")
            point(now.touch)
            return "$words. Look again"
        }
        now.stroke?.let { written += Written(it, old == null) }
        return turned("Written")
    }

    /** Takes the last change back. What somebody typed below it in the meantime stays. */
    fun undo(): String {
        val last = written.lastOrNull() ?: return ""
        val now = file.read()
        val outcome = last.stroke.undo(now.orEmpty())
        val before = outcome.getOrNull() ?: return outcome.reason()
        if (!file.write(now, before.takeUnless { last.first && it.isEmpty() })) return "The file is changing. Try again"
        written.removeLast()
        return turned("Taken back")
    }

    /** Compiles the title as it is now. While it does not compile, the desk plays the last one that did. */
    private fun turned(words: String): String {
        pointing = null
        text = file.read()
        val next = book.again()
        next.getOrNull()?.let {
            book = it
            table = DeskTable(it)
            return "$words. The title compiles"
        }
        return "$words. The title does not compile now: ${next.faults().first()}"
    }

    fun view(): PenView {
        val waiting =
            book.run.questions.flatMap { question ->
                question.answers.filter { !it.placed }.map { Waiting(it.label, it.line.line, question.line.line) }
            }
        val options =
            book.run.asked.flatMap { it.answers }.map {
                Option(it.label, it.line.line, book.hand.said(text.orEmpty(), it.line))
            }
        // Whoever goes to another question has let go of this one.
        if (options.none { it.line == pointing?.touch?.answer }) pointing = null
        val table = if (options.isEmpty()) null else table.view(text.orEmpty(), drawn())
        return PenView(waiting, options, table, pointing?.let(::draft), written.isNotEmpty())
    }

    private fun draft(now: Pointing): Draft {
        val words = if (now.refusal.isEmpty()) book.hand.said(drawn(), line(now.touch.answer)) else emptyList()
        return Draft(now.touch.answer, words, now.refusal)
    }

    /** The file as it would be after a yes. */
    private fun drawn(): String = pointing?.stroke?.on(text.orEmpty())?.getOrNull() ?: text.orEmpty()

    private fun line(number: Int): SourceRef =
        book.run.frame.lines.now
            .copy(line = number, column = null)
}

private fun Outcome<*>.errors() = problemsOrEmpty().filter { it.severity == Severity.ERROR }

private fun Outcome<*>.reason(): String = errors().firstOrNull()?.message.orEmpty()

/** What keeps a title from compiling, each with its place. */
internal fun Outcome<*>.faults(): List<String> =
    errors().map { fault -> fault.message + fault.ref?.let { " (${it.file}, line ${it.line})" }.orEmpty() }
