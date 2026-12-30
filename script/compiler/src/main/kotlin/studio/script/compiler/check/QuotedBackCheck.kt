package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.ProblemCode.BIND_CLAUSE_INVALID
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.ClauseTarget.Companion.STRUCK
import studio.script.model.ir.Op
import studio.script.model.nearestKey
import studio.script.model.story.Clauses
import studio.script.model.story.EndingTable
import studio.script.model.story.LedgerBook
import studio.script.model.story.Quote
import studio.script.model.story.QuoteTable
import studio.script.model.story.Statement
import studio.script.model.story.question

/**
 * His own sentence, read out to him. The paper is signed before that line and says such a thing. The writer hears of the
 * road on which the line stands alone, and of whoever reads it out and can never have seen the paper.
 */
internal object QuotedBackCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val season = QuotedSeason(input)
        return input.episodes.flatMap { episode ->
            val written = episode.tables.of(QuoteTable.TABLE) ?: return@flatMap emptyList()
            val quotes = written.value.toList()
            quotes.flatMapIndexed { row, (id, quote) ->
                val above = quotes.take(row).any { (_, other) -> other.at == quote.at }
                QuoteRules(season, episode, quote) { written.at("${QuoteTable.TABLE.name}.$id$it") }.check(above)
            }
        }
    }
}

/** What all quotations of a season are held against, worked out once and only when there is one. */
private class QuotedSeason(
    val input: SeasonInput,
) {
    val papers: Map<AssetId, List<LoweredEpisode>> =
        input.episodes
            .flatMap { episode ->
                episode.paperIds().map { it to episode }
            }.groupBy({ it.first }, { it.second })
    val words = RoadWords(input.episodes)

    /** Null while the file of watchers has a fault: nobody knows then who reads along, and nobody is accused. */
    val readable: Readable? by lazy { input.takeIf { WatchBooks.check(it).isEmpty() }?.let(WatchBooks::readable) }

    /** Where the ledger says that the paper was shown: the lines of a [[fact]] that has its id. */
    val shown: Map<String, List<Speech>> by lazy {
        val book = input.books.of(LedgerBook.TABLE) ?: return@lazy emptyMap()
        LedgerLines(input, book).told.groupBy({ it.fact.value }, { it.speech })
    }
}

/** One quotation. [at] is the line of a key, `.paper`. */
private class QuoteRules(
    private val season: QuotedSeason,
    private val episode: LoweredEpisode,
    private val quote: Quote,
    private val at: (String) -> SourceRef,
) {
    private val here = Fact.Passed(episode.pack.header.episode, quote.at.pc)

    fun check(taken: Boolean): List<Problem> {
        val op = episode.pack.ops[here.op]
        val homes = season.papers[quote.paper].orEmpty()
        val form = homes.firstNotNullOfOrNull(::form)
        val fault =
            when {
                op !is Op.Say && op !is Op.Narrate && op !is Op.Scene -> {
                    fault(".at", "Nobody says this. A quotation stands under a message or a line of the room")
                }

                taken -> {
                    fault(".at", "Another quotation stands under this line already, and he would only see that one")
                }

                homes.size > ONE -> {
                    fault(
                        ".paper",
                        "${homes.size} papers of this season are called \"${quote.paper}\". Give each its own id",
                    )
                }

                else -> {
                    form?.fault() ?: fault(".paper", unknown(homes.isNotEmpty())).takeIf { form == null }
                }
            }
        return if (fault != null || form == null) listOfNotNull(fault) else listOfNotNull(alone(form), stranger(form))
    }

    private inner class Form(
        val home: LoweredEpisode,
        val statement: Statement,
        val ask: Int,
    ) {
        val signed = Fact.Passed(home.pack.header.episode, statement.at.pc)
        private val question = home.pack.interactions[ask]
        private val rules = PageRules(statement, question) { invalid(at(""), it) }
        private val door = home.pack.guard(signed.op)
        private val answers: Map<Fact, List<List<String>>> by lazy {
            question.options.indices.associate { option ->
                Fact.Chose(EndingTable.Settled(signed.episode, ask, option)) to rules.heard(option)
            }
        }
        private val saying = statement.clauses.filter { quote.says in it.says }.map { it.id }

        val watched: Set<Fact> get() = answers.keys + door?.flags.orEmpty().map(Fact::Flagged)

        /** What he can have signed on this road. Nothing when he was never asked, or let it pass. */
        fun pages(road: Road): List<List<String>> =
            answers.entries
                .find { it.key in road.facts }
                ?.value
                .orEmpty()

        /** What he has signed there in place of a page with the sentence, and which answer took it. */
        fun instead(road: Road): String {
            val page = pages(road).firstOrNull { !holds(it) }
            val taker = answers.keys.indexOfFirst { it in road.facts }
            return when {
                page != null -> "\"${question.options[taker].label}\" takes this page:\n${rules.reads(page)}\n"
                door != null && door.failing(road).isNotEmpty() -> "he never signs, for the form lies under IF $door. "
                else -> "he never signs. "
            }
        }

        /** Whether whatever he can have signed on this road has the sentence. */
        fun isSure(road: Road): Boolean = pages(road).run { isNotEmpty() && all(::holds) }

        /** A line he struck is read out too, as one. */
        fun holds(page: List<String>): Boolean = page.any { it.removePrefix(STRUCK) in saying }

        fun fault(): Problem? =
            when {
                signed.episode > here.episode || (signed.episode == here.episode && signed.op >= here.op) -> {
                    fault(
                        ".paper",
                        "He signs this paper later, ${season.words.place(signed)}. Nobody can read it out yet",
                    )
                }

                saying.isEmpty() -> {
                    fault(".says", unsaid())
                }

                else -> {
                    null
                }
            }

        private fun unsaid(): String {
            val tags = statement.clauses.flatMap { it.says }.toSet()
            val named = statement.clauses.any { it.id == quote.says }
            val near = nearestKey(quote.says, tags)
            val way =
                when {
                    named -> "Give the sentence of that name says = [\"${quote.says}\"]"
                    near != null -> "Did you mean \"$near\"?"
                    else -> "Give a sentence says = [\"${quote.says}\"]"
                }
            return "No sentence of \"${quote.paper}\" says \"${quote.says}\". $way"
        }
    }

    private fun form(home: LoweredEpisode): Form? {
        val forms = home.tables.of(Clauses.TABLE)?.value ?: return null
        val statement = forms.values.find { it.paper?.id == quote.paper } ?: return null
        return home.pack.question(statement.at)?.let { Form(home, statement, it) }
    }

    private fun unknown(spoken: Boolean): String {
        if (spoken) return "\"${quote.paper}\" is a speech. Quote a statement: only its sentences have tags to ask for"
        val near = nearestKey(quote.paper.value, season.papers.keys.map { it.value })
        val way = near?.let { "Did you mean \"$it\"?" } ?: "There is no paper at all: it stands in a [statements.<id>]"
        return "No statement of this season has paper = { id = \"${quote.paper}\" }. $way"
    }

    /** The shortest road to the line on which the sentence is not on the paper, or on which there is no paper. */
    private fun alone(form: Form): Problem? {
        val packs =
            season.input.episodes
                .map { it.pack }
                .filter { it.header.episode <= here.episode }
        val roads =
            Roads.of(packs, form.watched + here, season.input.source.player).getOrNull()
                ?: return notChecked(
                    at(".at"),
                    "Does his paper always say \"${quote.says}\" by then, or does this line make sense alone?",
                )
        val all = roads.at(here)
        val road = all.filterNot(form::isSure).minByOrNull { it.turns.size } ?: return null
        val often = if (all.none { form.pages(it).any(form::holds) }) "On no road" else "Not on every road"
        val example = season.words.example(road).ifEmpty { null }
        return warning(
            "$often does his paper say \"${quote.says}\" here, and without it this line stands alone." +
                example?.plus(".").orEmpty() + " There ${form.instead(road)}Put the line under an IF that only " +
                "the right answers set, or leave it if it makes sense alone",
            BIND_CLAUSE_INVALID,
        )
    }

    /** Whoever reads it out was there when it was signed, reads along where that was, or has been shown the paper. */
    private fun stranger(form: Form): Problem? {
        val talk = season.readable?.talk ?: return null
        val line = episode.sources.refs[here.op]
        val moment = talk.moment(line) ?: return null
        val seen =
            talk.settled(form.home.sources.refs[form.signed.op]) + season.shown[quote.paper.value].orEmpty()
        val speakers = talk.said(line).mapNotNull { it.from }.distinct()
        if (talk.player in speakers) return null
        val reaches = speakers.map { it to Worlds(talk, seen, it, Judged(moment, met = true)).verdict().reach }
        val (who, reach) =
            reaches.firstOrNull()?.takeIf { reaches.none { (_, reach) -> reach == Reach.Yes } }
                ?: return null
        if (reaches.any { (_, reach) ->
                reach == Reach.Unknown
            }
        ) {
            return notChecked(at(".at"), "Does '$who' always know this paper by then?")
        }
        return stranger(who, reach)
    }

    private fun stranger(
        who: ContactId,
        reach: Reach,
    ): Problem {
        val how =
            when (reach) {
                is Reach.Unless -> reach.flags?.let { " IF $it" } ?: " on some roads"
                else -> ""
            }
        val paper = quote.paper
        return warning(
            "$who reads out \"$paper\" and cannot have seen it$how. Let $who be there when it is signed, or write " +
                "a [[fact]] with id = \"$paper\" in book/ledger.toml, told in the line that shows $who the paper",
            WatchCodes.QUOTE,
        )
    }

    private fun warning(
        text: String,
        code: ProblemCode,
    ) = Problem(code, Severity.WARNING, text, at(".at"))

    private fun fault(
        key: String,
        text: String,
    ): Problem = invalid(at(key), text, BIND_CLAUSE_INVALID)

    private companion object {
        const val ONE = 1
    }
}
