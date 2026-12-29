package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext

/** Finds the people whom a narration names, by name, alias or first name, and the words it lets them say. */
internal class Faces(
    cast: Cast,
) {
    private val player = cast.contacts.find { it.kind == ContactKind.ME }?.id
    private val names: Map<String, ContactId> =
        buildMap {
            if (player != null) listOf("You", "you").forEach { put(it, player) }
            for (person in cast.contacts) (person.aliases + person.name).forEach { put(it, person.id) }
            for ((first, all) in cast.contacts.groupBy { it.name.substringBefore(' ') }) {
                all.singleOrNull()?.let { putIfAbsent(first, it.id) }
            }
        }.filterKeys(String::isNotBlank)

    private val pattern =
        names.keys
            .sortedByDescending { it.length }
            .joinToString("|", """(?<![\p{L}\p{M}\p{N}])(?:""", """)(?![\p{L}\p{M}\p{N}])""") { Regex.escape(it) }
            .toRegex()

    fun named(text: String): Set<ContactId> =
        mentions(text).mapNotNullTo(mutableSetOf()) { names[it.value] }.also { it.remove(player) }

    /** Every piece of direct speech with its speaker, as in `Name: "words"` or `"Words," says Name.` */
    fun spoken(text: String): List<Pair<ContactId?, String>> {
        val quotes = spoken.findAll(text).toList()
        return quotes.mapIndexed { index, quote ->
            val from =
                quotes
                    .getOrNull(index.dec())
                    ?.range
                    ?.last
                    ?.inc() ?: text.indices.first
            val until = quotes.getOrNull(index.inc())?.range?.first ?: text.length
            val lead = text.substring(from, quote.range.first).split(sentence).last()
            val tail = text.substring(quote.range.last.inc(), until).split(sentence).first()
            (speaker(lead) ?: speaker(tail)) to quote.value.trim { it in MARKS }
        }
    }

    /** Whoever is named first in a sentence speaks. Somebody's sister does not. */
    private fun speaker(sentence: String): ContactId? =
        mentions(sentence).firstOrNull()?.let { mention ->
            names[mention.value].takeUnless { owner.matchesAt(sentence, mention.range.last.inc()) }
        }

    private fun mentions(text: String): Sequence<MatchResult> =
        if (names.isEmpty()) emptySequence() else pattern.findAll(text)

    private companion object {
        const val MARKS = "\"“”«»"
        val spoken = Regex(""""[^"]+"|“[^”]+”|«[^»]+»""")
        val sentence = Regex("""[.!?…·\n]""")
        val owner = Regex("['’]s")
    }
}

/** Where each op of an episode happens and who stands near. A scene goes on through every narration up to the next message. */
internal class Halls(
    private val faces: Faces,
    private val pack: EpisodePack,
    private val blocks: List<Int?>,
) {
    /** One stretch of narration, and the branch of it. */
    private data class Hall(
        val began: Int,
        val block: Int?,
    )

    val contexts: List<OpContext> =
        buildList {
            for (op in pack.ops) add((op as? Op.Enter)?.context ?: lastOrNull() ?: OpContext.InScene)
        }

    private val began =
        pack.ops.indices.runningReduce { began, pc ->
            if (pack.ops[pc] is Op.Scene || pack.ops[pc] is Op.Say || pack.ops[began] is Op.Say) pc else began
        }

    private val asked: Map<Int, InteractionDef> =
        buildMap {
            pack.ops.forEachIndexed { pc, op -> if (op is Op.Ask) put(pc, pack.interactions[op.interaction]) }
        }

    private val named: Map<Hall, Set<ContactId>> =
        pack.ops.indices
            .groupBy { Hall(began[it], blocks[it]) }
            .mapValues { (_, ops) -> ops.flatMapTo(mutableSetOf()) { pc -> faces.named(pack.ops[pc].about) } }

    /** Whoever is told to his face stands in the first scene of the branch that this way opens. */
    private val met: Map<Hall, ContactId> =
        buildMap {
            for ((pc, question) in asked) {
                for (option in question.options.indices) {
                    val face = question.face(option) ?: continue
                    scene(pc, question.options[option].flags)?.let { put(Hall(began[it], blocks[it]), face) }
                }
            }
        }

    private fun scene(
        after: Int,
        flags: List<FlagId>,
    ): Int? =
        (after..pack.ops.indices.last).firstOrNull { pc ->
            val branch = blocks[pc]?.let { pack.ops[it] as Op.JumpUnless }
            pack.ops[pc].told.isNotEmpty() &&
                branch
                    ?.expr
                    ?.terms
                    .orEmpty()
                    .any { !it.negated && it.flag in flags }
        }

    /** Everybody who is named in this stretch, in this branch of it or with this option. Null when that is nobody. */
    fun near(
        pc: Int,
        option: Int?,
    ): Set<ContactId>? {
        val answer = option?.let { asked[pc]?.options?.get(it) }?.outcome.orEmpty()
        val here =
            faces.named(answer.joinToString("\n") { it.about }) + listOfNotNull(option?.let { asked[pc]?.face(it) })
        val halls = setOf(null, blocks[pc]).map { Hall(began[pc], it) }
        val stretch = halls.flatMap { named[it].orEmpty() + listOfNotNull(met[it]) }
        return (here + stretch).takeIf { it.isNotEmpty() }
    }

    /** A call names its people in the event. */
    private val Op.about: String get() = if (this is Op.Sys) event.fields.values.joinToString("\n") else told
}

/** The person whom this option tells it face to face. */
private fun InteractionDef.face(option: Int): ContactId? =
    (way(option) as? ContactTarget)?.takeIf { tool == Channels.TOOL }?.id

/** The words of a narration. */
internal val Op.told: String
    get() =
        when (this) {
            is Op.Narrate -> beats.joinToString("\n")
            is Op.Scene -> beats.joinToString("\n")
            else -> ""
        }
