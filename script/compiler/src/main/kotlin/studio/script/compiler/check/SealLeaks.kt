package studio.script.compiler.check

import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.Severity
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
        val beside =
            seal.input
                .flagReaders()
                .asSequence()
                .mapNotNull { beside(it, own) }
        val told = beside + readings(own).asSequence().mapNotNull { (place, flag) -> read(place, flag, "is read") }
        val open = mutableListOf<Problem>()
        val sure = told.onEach(open::add).firstOrNull { it.severity == Severity.ERROR }
        // Where the seal itself cannot be proved the writer has heard it already.
        return listOfNotNull(sure ?: open.firstOrNull()?.takeIf { seal.roads() is Outcome.Ok })
    }

    private fun beside(
        reader: FlagReader,
        own: Set<FlagId>,
    ): Problem? {
        val flag = reader.flags.firstOrNull(own::contains)
        val asked = reader.answers.any { Fact.Passed(it.episode, seal.asks(it)) == question }
        if (flag == null && !asked) return null
        val from = reader.from
        if (from?.isBehind(question) == true) return read(from, flag, reader.does).takeIf { from !in seal.openings }
        return seal.fault("${name(flag)} ${reader.does} at once.").takeUnless { reader.once }
    }

    private fun name(flag: FlagId?) = if (flag == null) "His answer" else "$flag, $SOME,"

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

    /** On some road he comes to [place] with the envelope still closed. Without a [flag] the answer itself is read. */
    private fun read(
        place: Fact.Passed,
        flag: FlagId?,
        does: String,
    ): Problem? {
        val fact = flag?.let(Fact::Flagged)
        val text = "${name(flag)} $does at ${seal.words.place(place)}"
        // What nobody can prove is not called fair.
        val roads =
            seal.roads(listOfNotNull(place, fact)).getOrNull()
                ?: return seal.fault("$text. $UNPROVEN").copy(severity = Severity.WARNING)
        val before = roads.at(place).filter(seal::isClosed)
        val road =
            before.minWithOrNull(compareBy({ fact != null && fact !in it.facts }, { it.turns.size })) ?: return null
        return seal.fault("$text, before it opens. What stands there tells him.${seal.words.example(road)}")
    }

    private companion object {
        const val SOME = "which only some of the options set"
        const val UNPROVEN = "There are too many roads to prove that the envelope is open by then."
        val ANYTHING = Grounds(emptyList())
    }
}
