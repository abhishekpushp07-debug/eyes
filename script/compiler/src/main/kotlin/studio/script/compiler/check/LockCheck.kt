package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode.BIND_TABLE_INVALID
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.story.PhoneStory
import studio.script.compiler.bind.story.Showings
import studio.script.compiler.bind.story.fault
import studio.script.compiler.bind.story.isBefore
import studio.script.compiler.bind.story.lockRows
import studio.script.compiler.bind.story.phones
import studio.script.compiler.bind.story.photoRows
import studio.script.compiler.bind.story.problem
import studio.script.compiler.bind.story.problems
import studio.script.compiler.bind.story.things
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.player
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.LockDef.Door
import studio.script.model.story.LockPad

private const val UNLOCK = "unlock"

/** A lock opens by reasoning: the player can know the code, cannot find it by trying, and has not seen what lies behind. */
internal object LockCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val showings = Showings(input)
        return showings.stories.values.flatMap { story ->
            val written = story.episode.tables.of(lockRows)
            val faults = written?.problems(written.value.faults(), BIND_TABLE_INVALID).orEmpty()
            val lock = LockRow(input, showings, story)
            faults.ifEmpty {
                val rows =
                    story.locks.mapIndexedNotNull { row, it ->
                        lock.fault(it)?.let { text -> written?.problem(lockRows.name, row, text, BIND_TABLE_INVALID) }
                    }
                rows.ifEmpty { story.unlocked() + lock.early() + lock.shut() }
            }
        }
    }

    private fun PhoneStory.unlocked(): List<Problem> =
        questions
            .filter { it.def.tool == UNLOCK && locks.none { lock -> lock.ask == it.pc } }
            .map { invalid(ref(it.pc), "[[lock]] is missing for this question, at = its words", BIND_TABLE_INVALID) }
}

private class LockRow(
    private val input: SeasonInput,
    private val showings: Showings,
    private val story: PhoneStory,
) {
    private val episode = input.episodes.indexOf(story.episode)
    private val roads by lazy { RoadsWithout(input.episodes, input.source.player) }

    fun fault(lock: LockDef): String? {
        val question = story.asked(lock.ask)?.takeIf { it.def.tool == UNLOCK }
        return if (question == null) {
            "at is no question that wants a code, name one with tool = \"$UNLOCK\""
        } else {
            door(lock) ?: answers(lock, question.def.options) ?: ends(question.def) ?: clues(lock) ?: guesses(lock)
                ?: seen(lock) ?: nameless(lock)
        }
    }

    private fun door(lock: LockDef): String? {
        val hand = story.hand(lock.ask)?.phone
        return when (val door = lock.before) {
            is Door.Phone -> {
                input.phones.fault(door.id) ?: elsewhere(door.id.takeIf { it != hand }?.value, lock)
            }

            is Door.Folder -> {
                door.id.unknown(
                    "folder",
                    showings.files
                        ?.folders
                        .orEmpty()
                        .map { it.id },
                )
            }

            is Door.Album -> {
                album(door, lock, hand?.value)
            }
        }
    }

    private fun album(
        door: Door.Album,
        lock: LockDef,
        hand: String?,
    ): String? {
        val albums = story.episode.albums()
        val phone = albums.firstOrNull { it.id == door.id }?.phone?.value
        return door.id.unknown("album", albums.map { it.id })
            ?: elsewhere(phone.takeIf { hand != null && it != hand }, lock)
    }

    private fun elsewhere(
        phone: String?,
        lock: LockDef,
    ) = phone?.let { "phone $it does not lie in the player's hand ${showings.place(showings.line(story, lock.ask))}" }

    private fun String.unknown(
        kind: String,
        known: List<String>,
    ) = if (this in known) null else "before = { $kind = \"$this\" } is unknown, write one of ${known.joinToString()}"

    /** Numbers only. The words of a mistake end up in logs, and there no code may stand. */
    private fun answers(
        lock: LockDef,
        options: List<OptionDef>,
    ): String? {
        val right = options.filter { it.result == ChoiceResult.RIGHT }.flatMap { it.codes() }
        val wrong = options.filter { it.result != ChoiceResult.RIGHT }.flatMap { it.codes() }
        val pad = lock.pad
        val size = right.map { it.length }.firstOrNull { it != pad.length }
        return when {
            right.isEmpty() -> "no right answer is a code, write targets = ['text(\"...\")'] on that option"
            right.distinct() != right.take(ONE) -> "the right answers name ${right.size} codes, one opens a lock"
            size != null -> "the right answer has $size keys, pad.length says ${pad.length}"
            !right.all(pad::takes) -> "no finger can enter the right answer on this ${pad.kind.name.lowercase()} lock"
            !wrong.all(pad::takes) -> "no finger can enter the code of a wrong answer, so nobody will ever give it"
            else -> right.firstNotNullOfOrNull { pad.marked(it) }
        }
    }

    /** With a flag on its right option a question is over after one answer, unless the writer says otherwise. */
    private fun ends(question: InteractionDef): String? {
        val wrong = question.options.any { it.result != ChoiceResult.RIGHT && it.codes().isNotEmpty() }
        if (!wrong || question.resolve == Resolution.RETRY) return null
        return "the first wrong code would end the question for good, write resolve = \"retry\" in its [[choice]]"
    }

    private fun OptionDef.codes() = targets.filterIsInstance<Target.Text>().map { it.folded }

    private fun LockPad.marked(code: String): String? {
        if (marks.isEmpty()) return null
        val keys = code.map(Char::digitToInt)
        val used = marks.distinct().sumOf { key -> minOf(marks.count { it == key }, keys.count { it == key }) }
        val clean = keys.distinct().count { it !in marks }
        return when {
            used < marks.size -> "the glass shows ${marks.size} marks, the right answer makes only $used of them"
            clean > NONE -> "the right answer uses $clean keys that marks does not name, name every key or none"
            else -> null
        }
    }

    private fun clues(lock: LockDef): String? {
        val clues = lock.clues.distinct()
        val count = clues.size + if (lock.pad.marks.isEmpty()) NONE else ONE
        val line = showings.line(story, lock.ask)
        val late = clues.indexOfFirst { !showings.surely(it, line) }
        return when {
            count < CLUES -> "has $count of $CLUES clues, name what tells the player the code, marks count as one"
            late < NONE -> null
            else -> "clue ${late.inc()} is not read on every road before the question ${showings.place(line)}"
        }
    }

    private fun guesses(lock: LockDef): String? {
        val purse = story.exam(lock.ask)?.minutes ?: return null
        val allowed = lock.pad.guesses()
        // The last try counts, even when it costs more than is left.
        val tries = purse.over(lock.minutes)
        return when {
            tries <= allowed -> {
                null
            }

            allowed == NONE -> {
                "the marks leave ${lock.pad.codes()} codes, one try is one too many, mark fewer keys"
            }

            else -> {
                "minutes = ${lock.minutes} allows $tries tries in $purse minutes, " +
                    "$allowed at most, write ${purse.over(allowed)}"
            }
        }
    }

    private fun Int.over(parts: Int): Int = (this + parts - ONE) / parts

    private fun seen(lock: LockDef): String? {
        val question = showings.line(story, lock.ask)
        return behind(lock.before).firstNotNullOfOrNull { id ->
            val before = showings.of(Target.File(id)).firstOrNull { it.isBefore(question) }
            before?.let { "$id lies behind this lock, but the player sees it ${showings.place(it)}" }
        }
    }

    /** Nobody looks for the code of a thing that he has never heard of. The lock screen of a phone speaks for itself. */
    private fun nameless(lock: LockDef): String? {
        val question = showings.line(story, lock.ask)
        val named = lock.before is Door.Phone || showings.names(story, lock.before).any { it.isBefore(question) }
        return if (named) {
            null
        } else {
            "before is in no list yet when the question comes, so nobody looks for its code: " +
                "let one thing in it come earlier, the lock still hides it"
        }
    }

    private fun behind(door: Door): List<AssetId> =
        when (door) {
            // Its messages may shine as notices, and its pictures may have been sent to somebody.
            is Door.Phone -> {
                emptyList()
            }

            is Door.Folder -> {
                showings.files
                    ?.files
                    .orEmpty()
                    .filter { it.details.folder == door.id }
                    .map { it.id }
            }

            is Door.Album -> {
                story.episode
                    .photos()
                    .filter { it.album == door.id }
                    .map { it.asset }
            }
        }

    /** Questions whose answer still lies behind a lock. */
    fun early(): List<Problem> =
        story.questions.mapNotNull { asked ->
            val things = asked.needs.flatten()
            val lock =
                story.locks.firstOrNull { it.ask > asked.pc && it.hides(things, asked) } ?: return@mapNotNull null
            val opens = showings.place(showings.line(story, lock.ask))
            val text = "[[lock]] ${lock.id} hides the answer and opens only $opens, ask this after it"
            invalid(story.ref(asked.pc), text, BIND_TABLE_INVALID)
        }

    /**
     * Questions behind locks that can have stayed shut. Whoever left them shut would stand there for good. All ways to an
     * answer are asked about at once: each may be open while only the lock of another one is shut.
     */
    fun shut(): List<Problem> =
        story.questions.mapNotNull { asked ->
            val ways = if (asked.endsItself()) emptyList() else asked.ways()
            if (ways.isEmpty() || ways.any { it.isEmpty() }) return@mapNotNull null
            val locks = ways.flatten().distinct().associateWith { Thing(it.id, it.opened()) }
            val found = roads.find(Spot(episode, asked.pc), ways.map { way -> way.map(locks::getValue) })
            // With too many flags the road may not be there at all, and this rule refuses the chapter.
            val open = found?.takeIf { it.tooMany == null } ?: return@mapNotNull null
            val where = open.roads.filter(String::isNotEmpty).joinToString(" or ")
            val on = if (where.isEmpty()) "" else " ($where)"
            val names = locks.keys.sortedBy { it.ask }.joinToString { it.id }
            val them = if (locks.size == ONE) "it" else "them"
            val text = "[[lock]] $names can have stayed shut here$on, and without $them nobody gets on: "
            invalid(story.ref(asked.pc), text + "ask this only where it was opened", BIND_TABLE_INVALID)
        }

    /** He may leave it, or a time runs out. So does a purse, and [ExamCheck] asks for the answer it takes then. */
    private fun PhoneStory.Question.endsItself(): Boolean {
        val fields =
            story.episode.pack.direction["choice.$pc"]
                .orEmpty()
        return def.resolve == Resolution.OPTIONAL || story.exam(pc)?.minutes != null || CLOCKS.any(fields::containsKey)
    }

    /** For each answer that leads on the locks before it. Nothing lies before an answer without a place. */
    private fun PhoneStory.Question.ways(): List<List<LockDef>> =
        def.options
            .filter { it.result == ChoiceResult.RIGHT || def.resolve != Resolution.RETRY }
            .flatMap { option -> option.targets.map { it.things() }.ifEmpty { listOf(emptyList()) } }
            .map { things -> story.locks.filter { it.ask < pc && it.hides(things, this) } }
            .distinct()

    private fun LockDef.opened(): Set<Spot> {
        val options =
            story
                .asked(ask)
                ?.def
                ?.options
                .orEmpty()
        return options.indices.filter { options[it].result == ChoiceResult.RIGHT }.mapTo(
            mutableSetOf(),
        ) { Spot(episode, ask, it) }
    }

    private fun LockDef.hides(
        things: List<Target>,
        asked: PhoneStory.Question,
    ): Boolean =
        when (val door = before) {
            is Door.Phone -> things.isNotEmpty() && story.hand(asked.pc)?.phone == door.id
            else -> behind(door).any { Target.File(it) in things }
        }

    private companion object {
        const val CLUES = 2
        const val ONE = 1
        const val NONE = 0

        /** Either of them ends a question by itself, or lets the player give it up. */
        val CLOCKS = listOf("deadline", "onTimeout")
    }
}

private fun LoweredEpisode.photos() =
    tables
        .of(photoRows)
        ?.value
        ?.photos
        .orEmpty()

private fun LoweredEpisode.albums() =
    tables
        .of(photoRows)
        ?.value
        ?.albums
        .orEmpty()
