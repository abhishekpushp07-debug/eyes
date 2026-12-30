package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.lower.StoryData
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.pack.StructureHash

private const val MARK = 12

/**
 * Two packs with one mark have the same questions at the same places. Words, pictures and what a question is answered with
 * may differ, for that is what a second look changes.
 */
internal fun EpisodePack.storyMark(): String {
    val questions = interactions.map { it.answered { _, _ -> emptyList() } }
    return StructureHash.of(EpisodePack(header, ops, questions, pages, pins)).takeLast(MARK)
}

/** What the tool writes down for [item] of this pack before anybody binds it again. */
internal fun EpisodePack.ask(item: String): SecondWord {
    val open = SecondWord.ask(item, storyMark(), emptyList())
    return SecondWord.ask(item, open.story, targets(open.question).orEmpty())
}

private fun EpisodePack.targets(question: Int?): List<List<Target>>? =
    question?.let(interactions::getOrNull)?.options?.map(OptionDef::targets)

/** The writer's answers. The last word on a beat counts. */
internal class SecondYes(
    private val words: List<SecondWord>,
) {
    /** False for what was said yes or no to, as long as it is still the same story. A later is asked again. */
    fun isOpen(
        pack: EpisodePack,
        item: String,
    ): Boolean =
        last(pack).none {
            it.item == item && it.story == pack.storyMark() &&
                it.said in setOf(Said.YES, Said.NO)
        }

    /** False when this story was never asked about [item], so that nothing is written into the file twice. */
    fun wasAsked(
        pack: EpisodePack,
        item: String,
    ): Boolean = last(pack).any { it.item == item && it.story == pack.storyMark() }

    /** What is wrong with the last word on an item of [pack], by its name. */
    fun faults(pack: EpisodePack): Map<String, String> =
        last(pack).mapNotNull { word -> word.fault(pack)?.let { word.item to it } }.toMap()

    /** A beat bound again keeps its earlier answers, because a save in the middle of the episode holds one of them. */
    fun apply(pack: EpisodePack): Outcome<EpisodePack> {
        val own = last(pack)
        val faults = faults(pack).map { (item, why) -> "$item $why" }
        if (faults.isNotEmpty()) {
            return Outcome.Err(
                faults.map { Problem(ProblemCode.BIND_INVALID, Severity.ERROR, it) },
            )
        }
        val yes = own.filter { it.said == Said.YES && it.question != null }.associateBy { it.question }
        if (yes.isEmpty()) return Outcome.Ok(pack)
        val questions =
            pack.interactions.mapIndexed {
                index,
                old,
                ->
                yes[index]?.was?.let { was -> old.answered { option, now -> (now + was[option]).distinct() } }
                    ?: old
            }
        return Outcome.Ok(pack.asking(questions))
    }

    /**
     * A yes of an earlier story, asked once more for this one. It takes the earlier answers along, because the question may
     * be bound to the new ones already.
     */
    fun askedAgain(pack: EpisodePack): List<SecondWord> =
        last(pack).filter { it.said == Said.YES && it.story != pack.storyMark() }.map { old ->
            val now = pack.ask(old.item)
            if (old.was.size == now.was.size) now.copy(earlier = old.earlier) else now
        }

    private fun last(pack: EpisodePack) = words.filter { it.isAbout(pack) }.associateBy { it.item }.values

    private fun SecondWord.fault(pack: EpisodePack): String? {
        val same = story == pack.storyMark()
        val now = pack.targets(question)
        return when {
            said == Said.YES && !same -> {
                "has a yes for a story that has changed since. Ask again."
            }

            question == null -> {
                null
            }

            now == null -> {
                "is no question of this story.".takeIf { same }
            }

            said == Said.YES -> {
                "would be right where an earlier answer was wrong. Bind it otherwise.".takeIf {
                    !now.gives(was)
                }
            }

            else -> {
                "was bound a second time without a yes.".takeIf { same && now != was }
            }
        }
    }

    companion object {
        fun of(books: StoryData?): SecondYes =
            SecondYes(
                books
                    ?.of(LookRows.TABLE)
                    ?.value
                    ?.look
                    .orEmpty(),
            )
    }
}

/** All episodes with what the writer said yes to. */
internal fun SecondYes.over(packs: List<EpisodePack>): Outcome<List<EpisodePack>> {
    val done = packs.map(::apply)
    val problems = done.flatMap { it.problemsOrEmpty() }
    return if (problems.isEmpty()) Outcome.Ok(done.mapNotNull { it.getOrNull() }) else Outcome.Err(problems)
}

/** None of the earlier answers may now belong to another option. */
private fun List<List<Target>>.gives(earlier: List<List<Target>>): Boolean =
    size == earlier.size &&
        earlier.withIndex().all { (option, old) ->
            withIndex().none { (other, now) -> other != option && now.any(old::contains) }
        }

/** The same question with the targets that [targets] gives for each option. */
private fun InteractionDef.answered(targets: (Int, List<Target>) -> List<Target>): InteractionDef =
    InteractionDef(
        present,
        tool,
        resolve,
        prompt,
        anchor,
        options.mapIndexed { index, option ->
            with(option) {
                OptionDef(label, say, result, pins, targets(index, this.targets), flags, meters, outcome, glyph)
            }
        },
        closesAt,
    )

private fun EpisodePack.asking(questions: List<InteractionDef>): EpisodePack =
    EpisodePack(header, ops, questions, pages, pins, places, assets, direction, infoPages, tables).withHashes()
