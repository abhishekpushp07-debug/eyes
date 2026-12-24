package studio.script.compiler.parse

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.lex.RawLine
import studio.script.model.Vocab

public object EpisodeParser {
    public fun parse(
        lines: List<RawLine>,
        file: String,
        vocab: Vocab = Vocab(),
    ): Outcome<RawEpisode> =
        HeaderParser.parse(lines, file).flatMap { header ->
            Assembly(file, vocab).read(header, lines)
        }
}

private class Assembly(
    private val file: String,
    private val vocab: Vocab,
) {
    private val items = mutableListOf<RawItem>()
    private val problems = mutableListOf<Problem>()
    private val branches = BranchParser(file)
    private val options = mutableListOf<RawOption>()
    private var thread: String? = null
    private var prompt: RawLine.Prompt? = null
    private var awaitingAnswer = false

    fun read(
        header: RawHeader,
        lines: List<RawLine>,
    ): Outcome<RawEpisode> {
        for (line in lines) {
            if (line !is RawLine.Option) finishChoice()
            accept(line)
        }
        finishChoice()
        branches.finish().collect()
        if (problems.any { it.severity == Severity.ERROR }) return Outcome.Err(problems)
        val (number, title, date, logline) = header
        return Outcome.Ok(RawEpisode(number, title, date, logline, items.toList(), file), problems)
    }

    private fun accept(line: RawLine) {
        when (line) {
            is RawLine.Header -> {
                return
            }

            is RawLine.Thread -> {
                val name = line.text.trim()
                thread = name
                items.add(RawItem.ThreadSwitch(name, line.line, branches.current))
            }

            is RawLine.Prompt -> {
                prompt = line
                awaitingAnswer = true
            }

            is RawLine.Option -> {
                awaitingAnswer = false
                OptionParser.parse(line, file, prompt != null).collect()?.let(options::add)
            }

            is RawLine.BranchOpen -> {
                branches.open(line).collect()?.let {
                    items.add(RawItem.BranchOpen(it.name, it.desc, it.expr, it.line))
                }
            }

            is RawLine.BranchClose -> {
                branches.close(line).collect()?.let {
                    items.add(RawItem.BranchClose(it, line.line))
                }
            }

            else -> {
                content(line)?.let(items::add)
            }
        }
    }

    private fun content(line: RawLine): RawItem? {
        val branch = branches.current
        val n = line.line
        return when (line) {
            is RawLine.Candidate -> {
                MessageParser.parse(line, file, vocab).collect()?.let {
                    RawItem.Message(it, thread, branch)
                }
            }

            is RawLine.Note -> {
                val note = SimpleParsers.note(line)
                RawItem.Note(note.text, note.isArt, n, thread, branch)
            }

            is RawLine.Event -> {
                RawItem.Event(SimpleParsers.event(line), n, thread, branch)
            }

            is RawLine.Notif -> {
                RawItem.Notif(SimpleParsers.notification(line), n, thread, branch)
            }

            is RawLine.Pin -> {
                SimpleParsers.pin(line, file).collect()?.let {
                    RawItem.Pin(it.id, it.title, it.desc, n, thread, branch)
                }
            }

            is RawLine.Ledger -> {
                val ledger = SimpleParsers.ledger(line)
                RawItem.LedgerLine(ledger.text, ledger.answers, n, thread, branch)
            }

            else -> {
                null
            }
        }
    }

    private fun finishChoice() {
        val line = prompt ?: return
        if (awaitingAnswer) {
            problems.add(
                Problem(
                    ProblemCode.PARSE_CHOICE_EMPTY,
                    Severity.ERROR,
                    "Add at least one answer directly after the question.",
                    SourceRef(file, line.line),
                ),
            )
        }
        items.add(RawItem.Choice(line.text, options.toList(), line.line, thread, branches.current))
        prompt = null
        options.clear()
    }

    private fun <T> Outcome<T>.collect(): T? {
        problems.addAll(problemsOrEmpty())
        return getOrNull()
    }
}
