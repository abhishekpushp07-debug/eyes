package studio.script.compiler.lower

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.ContactKind
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart

/** Candidate pools contain only this episode's participants and visible facts. */
internal class LedgerPages(
    source: TitleSource,
    episode: EpisodeAst,
    season: SeasonTree,
    grammar: EventGrammar,
) {
    // The notebook reader requires a unique host, regardless of its ID or display name.
    private val host = source.manifest.apps.singleOrNull { it.kind == "ledger" }
    private val seed = Rng(SEED).fork(source.manifest.id.value).fork(episode.number.toString())
    private val unknown = source.manifest.vocab.unknownToken
    private val times =
        episode.items
            .mapNotNull {
                season.resolved.times[it.ref]
                    ?.clock
                    ?.format()
            }.distinct()
    private val names = participants(source, episode, season)
    private val places =
        episode.items
            .filterIsInstance<Item.Event>()
            .mapNotNull {
                val event = grammar.classify(it.text)
                event.fields["place"]?.takeIf { event.kind == EventKinds.LOCATION }?.trim()
            }.distinct()
    private val numbers =
        episode.items
            .flatMap { item ->
                val text =
                    when (item) {
                        is Item.Message -> item.text
                        is Item.Event -> item.text
                        is Item.Pin -> item.description
                        is Item.LedgerLine -> item.text
                        else -> ""
                    }
                digits.findAll(text).map { it.value }
            }.distinct()

    fun hostProblem(ref: SourceRef): Problem? {
        if (host != null) return null
        return Problem(
            ProblemCode.SEMANTIC_APP_UNKNOWN,
            Severity.ERROR,
            "Declare exactly one app of kind ledger to use a notebook page.",
            ref,
        )
    }

    fun page(
        index: Int,
        lines: List<Item.LedgerLine>,
    ): PageDef {
        val rng = seed.fork(index.toString())
        val answers = lines.flatMap { it.answers }.distinct()
        val bank = answers.toMutableSet()
        unknown?.let(bank::add)
        for (answer in answers) {
            val pool = candidates(answer, answers).filterNot(bank::contains)
            val choices = rng.fork(answer).shuffled(pool).first
            bank.addAll(choices.take(DISTRACTORS))
        }
        return PageDef(lines.map { parts(it.text) }, rng.shuffled(bank.toList()).first)
    }

    private fun candidates(
        answer: String,
        answers: List<String>,
    ): List<String> =
        when {
            clock.matches(answer) -> if ('.' in answer) times.map { it.replace(':', '.') } else times
            digits.matches(answer) -> numbers
            answer in names -> names
            answer in places -> places
            else -> answers
        }

    private fun parts(text: String): List<PagePart> =
        buildList {
            var cursor = START
            for (match in blank.findAll(text)) {
                if (cursor < match.range.first) add(PagePart.Text(text.substring(cursor, match.range.first)))
                add(PagePart.Blank(match.groupValues.last()))
                cursor = match.range.last.inc()
            }
            if (cursor < text.length) add(PagePart.Text(text.substring(cursor)))
        }

    private companion object {
        const val SEED = 0L
        const val START = 0
        const val DISTRACTORS = 2
        val blank = Regex("""\[([^]]+)]""")
        val digits = Regex("""\b\d+\b""")
        val clock = Regex("""\d{1,2}[:.]\d{2}""")

        fun participants(
            source: TitleSource,
            episode: EpisodeAst,
            season: SeasonTree,
        ): List<String> {
            val speakers = episode.items.mapNotNull { season.resolved.speakers[it.ref] }.toSet()
            return source.cast.contacts
                .filter { it.id in speakers && it.kind == ContactKind.PERSON }
                .map { contact ->
                    contact.aliases.firstOrNull { it.all(Char::isLetter) } ?: contact.name.substringBefore(' ')
                }.distinct()
        }
    }
}
