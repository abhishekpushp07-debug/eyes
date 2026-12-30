package studio.script.compiler.check

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.script.compiler.bind.SealPills
import studio.script.compiler.bind.question
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.story.CaseTable
import studio.script.model.story.ThreadBook

/** What tells him too early what the seal keeps quiet about. */
internal class SealLeaks(
    private val seal: SealedQuestion,
    private val def: InteractionDef,
) {
    private val question = seal.place

    /** What nobody foresaw comes back to him, and then he knows. */
    fun refusal(): Problem? {
        if (def.tool == CASE) return openHand()
        if (def.present != Presentation.PROOF) return null
        val listed = def.options.flatMap { it.pins }.toSet()
        val held = seal.packs.flatMap { it.pins }.map { it.id }
        val other = (held - listed).firstOrNull(::canHold) ?: return null
        val advice = "The refusal would tell him. Give an option for it."
        return seal.fault("He may also show pin($other) here, and no option takes it. $advice")
    }

    private fun canHold(pin: PinId): Boolean {
        val roads = Roads.of(seal.packs, listOf(question, Fact.Held(pin)), seal.player)
        return roads.getOrNull()?.at(question)?.any { Fact.Held(pin) in it.facts } != false
    }

    private fun openHand(): Problem? {
        val targets = def.options.flatMap { it.targets }
        if (targets.all { it is Target.Pick }) return null
        val written =
            seal.input.tree.episodes
                .first { it.number == question.episode }
                .bindings.overrides.choices
        val line = seal.episode(question.episode).sources.refs[question.op]
        val claims = written[line]?.block?.children("claim").orEmpty()
        val sentences = claims.mapNotNull { it["id"] }.ifEmpty { listOf(null) }
        val open = targets.filter { it.papers() == ANYTHING }.map { (it as? Target.Against)?.claim?.value }
        val closed = sentences.filterNot(open::contains)
        return if (closed.isEmpty()) null else refused(closed.first())
    }

    private fun Target.papers(): Target = (this as? Target.Against)?.target ?: this

    private fun refused(sentence: String?): Problem {
        val hand = if (sentence == null) "grounds(*)" else "against($sentence, grounds(*))"
        return seal.fault(
            "What fits no option would come back, and that tells him it is wrong. Let an option take the rest: $hand.",
        )
    }

    /** What he hears and loses at once has to be the same whatever he says. */
    fun told(): List<Problem> {
        val first = def.options.first()

        fun other(part: (OptionDef) -> Any) = def.options.firstOrNull { part(it) != part(first) }
        val found =
            listOfNotNull(
                other(::reply)?.let { it to "are answered differently" },
                other { it.meters }?.let { it to "move the meters differently" },
            )
        return found.map { (option, what) ->
            val advice = "Give both the same, or let the difference come behind the opening."
            seal.fault("\"${first.label}\" and \"${option.label}\" $what, and that tells him before it opens. $advice")
        }
    }

    /** His own line differs, of course. The rest is what others say and what the phone shows. */
    private fun reply(option: OptionDef): List<Op> = option.outcome.filterNot { it is Op.Say && it.from == seal.player }

    /** A flag that not every option sets speaks about his choice as soon as anything reads it. */
    fun read(): List<Problem> {
        val same = def.options.map { it.flags.toSet() }.reduce(Set<FlagId>::intersect)
        val own = def.options.flatMap { it.flags }.toSet() - same
        val phone = shown().flatMap { it.flags }.firstOrNull(own::contains)
        if (phone != null) return listOf(seal.fault("$phone, $SOME, changes the phone in title.toml at once."))
        val promise = promises().flatMap { it.flags }.firstOrNull(own::contains)
        if (promise != null) return listOf(seal.fault("$promise, $SOME, opens or keeps a promise at once."))
        return listOfNotNull(readings(own).firstNotNullOfOrNull { (place, flag) -> read(place, flag) })
    }

    /** What stands on his phone all the time under a condition. */
    private fun shown(): List<FlagExpr> {
        val phone = seal.input.source.manifest.phone
        val conditions = phone.indicators.map { it.condition } + phone.widgets.map { it.condition }
        return conditions.mapNotNull { FlagExpr.parse(it).getOrNull() }
    }

    /** What stands in his case file under a condition. A promise without words is for the writer alone. */
    private fun promises(): List<FlagExpr> {
        val book =
            seal.input.books
                .of(ThreadBook.TABLE)
                ?.value ?: return emptyList()
        return book.thread
            .filter { it.words != null }
            .flatMap { it.kept + it.made }
            .mapNotNull { it.flags }
    }

    private fun readings(own: Set<FlagId>): List<Pair<Fact.Passed, FlagId>> =
        seal.packs.flatMap { pack ->
            pack.ops.flatMapIndexed { pc, op ->
                val place = Fact.Passed(pack.header.episode, pc)
                val early = place.isBehind(question) && !pack.opensAt(pc)
                val flags =
                    (op as? Op.JumpUnless)
                        ?.expr
                        ?.flags
                        .orEmpty()
                        .intersect(own)
                flags.filter { early }.map { place to it }
            }
        }

    /** A branch that begins with the opening says nothing before it. */
    private fun EpisodePack.opensAt(branch: Int): Boolean =
        ops
            .drop(
                branch.inc(),
            ).firstOrNull { it !is Op.Enter && !waits(it) }
            ?.let { SealPills.opens(it, seal.row.id) } ==
            true

    private fun EpisodePack.waits(op: Op): Boolean =
        op is Op.Ask && interactions[op.interaction].tool == CaseTable.ENVELOPE

    private fun read(
        place: Fact.Passed,
        flag: FlagId,
    ): Problem? {
        val roads =
            when (val all = seal.roads(listOf(place, Fact.Flagged(flag)))) {
                is Outcome.Ok -> all.value
                is Outcome.Err -> return all.unproven(seal.at, "Does nothing speak of $flag before it opens?").first()
            }
        val before = roads.at(place).filter(seal::isClosed)
        val road =
            before.minWithOrNull(compareBy({ Fact.Flagged(flag) !in it.facts }, { it.turns.size })) ?: return null
        val text = "$flag, $SOME, is read at ${seal.words.place(place)}, before it opens."
        return seal.fault("$text What stands there tells him.${seal.words.example(road)}")
    }

    private companion object {
        const val SOME = "which only some of the options set"
        val ANYTHING = Grounds(emptyList())
    }
}
