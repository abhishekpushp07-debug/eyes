package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_TABLE_INVALID
import studio.kernel.ProblemCode.STORY_ANSWER_UNCHECKED
import studio.kernel.Severity
import studio.script.compiler.bind.story.PhoneStory
import studio.script.compiler.bind.story.PhoneStory.Question
import studio.script.compiler.bind.story.Showings
import studio.script.compiler.bind.story.things
import studio.script.compiler.lower.player
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.LockDef.Door
import studio.script.model.story.StoryLine

/**
 * The questions of an episode whose answers lie behind its locks. He may have left a lock shut, and then he must get on
 * without what lies there. Refused is only what would hold him for good: a writer who is right has to get through.
 */
internal class ShutLocks(
    private val input: SeasonInput,
    private val showings: Showings,
    private val story: PhoneStory,
) {
    private val episode = input.episodes.indexOf(story.episode)
    private val doors = story.locks.map { it.before }
    private val roads by lazy { RoadsWithout(input.episodes, input.source.player) }
    private val meant by lazy { input.tree.episodes.flatMapTo(mutableSetOf()) { it.meant() } }

    /** Something an answer needs. Any of these [locks] gives it to him, and so does any line that shows it [elsewhere]. */
    private data class Kept(
        val locks: List<LockDef>,
        val elsewhere: Set<Spot> = emptySet(),
    )

    fun problems(): List<Problem> = story.questions.mapNotNull { asked -> late(asked) ?: shut(asked) }

    /** Whatever he does, no right answer can be in his hand yet. Whoever only presses one gets on, so that is a warning. */
    private fun late(asked: Question): Problem? {
        val ways = asked.ways { it.result == ChoiceResult.RIGHT }
        val late = ways.mapNotNull { way -> way.firstOrNull { it.comesAfter(asked) }?.locks?.minBy { it.ask } }
        if (late.isEmpty() || late.size < ways.size) return null
        val lock = late.first()
        val opens = showings.place(showings.line(story, lock.ask))
        val text = "[[lock]] ${lock.id} hides the answer and opens only $opens, ask this after it"
        return Problem(
            BIND_TABLE_INVALID,
            if (asked.isFound()) Severity.ERROR else Severity.WARNING,
            text,
            story.ref(asked.pc),
        )
    }

    private fun Kept.comesAfter(asked: Question) = locks.all { it.ask > asked.pc }

    /**
     * On some road every way to an answer is shut. All ways are asked about at once: each may be open while only the lock of
     * another one is shut.
     */
    private fun shut(asked: Question): Problem? {
        if (!asked.isFound() || asked.endsItself()) return null
        val ways = asked.ways { it.result == ChoiceResult.RIGHT || asked.def.resolve != Resolution.RETRY }
        if (ways.isEmpty()) return null
        val kept = ways.flatten().distinct()
        val things = kept.associateWith { Thing("", it.locks.flatMap(::opened).toSet() + it.elsewhere) }
        val here = Spot(episode, asked.pc)
        val open = roads.find(here, ways.map { way -> way.map(things::getValue) }) ?: return null
        val on =
            open.roads
                .filter(String::isNotEmpty)
                .joinToString(" or ")
                .let { if (it.isEmpty()) "" else " ($it)" }
        // A lock that he had to open to come here is none that he could have left shut.
        val left = things.filterValues { roads.find(here, listOf(listOf(it))) != null }.keys
        val locks = left.flatMap { it.locks }.distinct().sortedBy { it.ask }
        val names = locks.joinToString { it.id }
        // The road may not be there at all, so nothing is refused. But the writer hears that nobody has looked, until he has.
        if (open.tooMany != null) {
            val many = "this question hangs on ${open.tooMany} flags, more than the studio can follow"
            val text = "[[lock]] Not checked: $many. Is $names always open by then? $MEANT"
            val ref = story.ref(asked.pc)
            return Problem(STORY_ANSWER_UNCHECKED, Severity.WARNING, text, ref).takeIf { ref !in meant }
        }
        val them = if (locks.size == ONE) "it" else "them"
        val text = "[[lock]] $names can have stayed shut here$on, and without $them nobody gets on: $ASK_LATER"
        return Problem(BIND_TABLE_INVALID, Severity.ERROR, text, story.ref(asked.pc))
    }

    /** Only a tool hides its answers. On a card and in a conversation they stand there and are pressed. */
    private fun Question.isFound() = def.present == Presentation.TOOL || def.present == Presentation.ACTION

    /** He may leave it, or an answer comes by itself when a time runs out. For a purse [ExamCheck] asks for that answer. */
    private fun Question.endsItself(): Boolean {
        val fields =
            story.episode.pack.direction["choice.$pc"]
                .orEmpty()
        return def.resolve == Resolution.OPTIONAL || story.exam(pc)?.minutes != null || ON_TIMEOUT in fields
    }

    /** What each way to one of these answers still needs. Nothing, when he has it all, and for an answer without a place. */
    private fun Question.ways(answers: (OptionDef) -> Boolean): List<List<Kept>> =
        def.options
            .filter(answers)
            .flatMap { option ->
                option.targets
                    .flatMap { it.ways() }
                    .ifEmpty { listOf(emptyList()) }
            }.map { way -> way.flatMap { it.things() }.flatMap { kept(it) }.distinct() }
            .distinct()

    private fun Question.kept(thing: Target): List<Kept> {
        val phone = story.hand(pc)?.phone
        val glass = story.locks.filter { (it.before as? Door.Phone)?.id?.let { id -> id == phone } == true }
        val places = story.locks.filter { thing in showings.behind(it.before, story) }
        return glass.map { Kept(listOf(it)) } +
            if (places.isEmpty()) emptyList() else listOf(Kept(places, elsewhere(thing)))
    }

    private fun Question.elsewhere(thing: Target): Set<Spot> {
        val id = (thing as? Target.File)?.id ?: return emptySet()
        return showings.past(doors, id, story.hand(pc)?.phone).mapTo(mutableSetOf(), ::spot)
    }

    private fun spot(line: StoryLine) =
        Spot(input.episodes.indexOfFirst { it.pack.header.episode == line.episode }, line.pc)

    private fun opened(lock: LockDef): Set<Spot> {
        val options =
            story
                .asked(lock.ask)
                ?.def
                ?.options
                .orEmpty()
        return options.indices
            .filter { options[it].result == ChoiceResult.RIGHT }
            .mapTo(mutableSetOf()) { Spot(episode, lock.ask, it) }
    }

    private companion object {
        const val ONE = 1
        const val ASK_LATER = "ask this only where it was opened"
        const val ON_TIMEOUT = "onTimeout"
    }
}
