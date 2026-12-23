package studio.script.compiler.ast

import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.parse.RawEpisode
import studio.script.compiler.parse.RawItem
import studio.script.compiler.parse.RawOption
import studio.script.compiler.parse.sourceRef

public object AstBuilder {
    public fun build(raw: RawEpisode): Outcome<EpisodeAst> =
        StoryDate.parse(raw.date).flatMap { date ->
            val builder = Builder(raw)
            val items = raw.items.mapNotNull(builder::item)
            if (builder.problems.any { it.severity == Severity.ERROR }) {
                Outcome.Err(builder.problems)
            } else {
                Outcome.Ok(EpisodeAst(raw.n, raw.title, date, raw.logline, items), builder.problems)
            }
        }
}

private class Builder(
    private val episode: RawEpisode,
) {
    val problems = mutableListOf<Problem>()

    fun item(raw: RawItem): Item? {
        val ref = episode.sourceRef(raw)
        return when (raw) {
            is RawItem.Message -> Item.Message(raw.time, raw.who, raw.text, raw.me, ref)
            is RawItem.Event -> Item.Event(raw.text, ref)
            is RawItem.Note -> Item.Note(raw.text, raw.isArt, ref)
            is RawItem.Pin -> definition(raw, ref)
            is RawItem.Choice -> Item.Choice(raw.prompt, raw.options.map(::option), ref)
            is RawItem.LedgerLine -> Item.LedgerLine(raw.text, raw.answers.toList(), ref)
            is RawItem.Notif -> Item.Notif(raw.text, ref)
            is RawItem.ThreadSwitch -> Item.ThreadSwitch(raw.name, ref)
            is RawItem.BranchOpen, is RawItem.BranchClose -> delimiter(raw, ref)
        }
    }

    private fun delimiter(
        raw: RawItem,
        ref: SourceRef,
    ): Item = if (raw is RawItem.BranchOpen) Item.BranchOpen(raw.expr, raw.desc, ref) else Item.BranchClose(ref)

    private fun definition(
        raw: RawItem.Pin,
        ref: SourceRef,
    ): Item.Pin? = pin(raw.id, ref)?.let { Item.Pin(it, raw.title, raw.desc, ref) }

    private fun pin(
        id: String,
        ref: SourceRef,
    ): PinId? {
        val result = PinId.of(id)
        problems.addAll(result.problemsOrEmpty().map { it.copy(ref = ref) })
        return result.getOrNull()
    }

    private fun option(raw: RawOption): Option {
        val ref = episode.sourceRef(raw)
        if (lookalike.containsMatchIn(raw.outcome)) {
            problems.add(
                Problem(
                    ProblemCode.PARSE_FLAG_LOOKALIKE,
                    Severity.WARNING,
                    "This looks like a flag. Use uppercase letters, digits or underscores inside braces.",
                    ref,
                ),
            )
        }
        val pins = raw.pins.mapNotNull { pin(it, ref) }
        return Option(raw.kind, pins, raw.result, raw.label, raw.outcome, raw.flags.toList(), ref)
    }

    private companion object {
        val lookalike = Regex("""\{[a-zA-Z0-9_+-]+}""")
    }
}
