package studio.engine.session

import kotlinx.collections.immutable.toPersistentList
import studio.engine.field.orderWords
import studio.engine.save.CurrentEpisode
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.address
import studio.engine.vm.messageRow
import studio.engine.vm.playerEvidence
import studio.engine.world.Attempt
import studio.engine.world.EpisodeResult
import studio.engine.world.Replay
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** Negative tags introduce the forms. A value from zero up is an option of the first book, counted through all questions. */
internal class ReplayCodes(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val result: EpisodeResult,
) {
    private val pins =
        result.carry.inventory.pins.keys
            .sortedBy { it.value }

    fun record(episode: CurrentEpisode): Replay {
        val compact = mutableListOf<Int>()
        val inputs = episode.journal.inputs
        // Target matching can depend on messages and optional windows at the precise input boundary.
        val resolve = inputs.any { it is Input.Act || it is Input.Submit }
        var before = if (resolve) Vm.run(pack, World.start(title, pack, episode.carry, episode.seed)).world else null
        for (input in inputs) {
            val step = before?.let { checkNotNull(Vm.applyRecorded(pack, it, input).getOrNull()) }
            when (input) {
                is Input.Act, is Input.Submit -> compact.selection(checkNotNull(before), checkNotNull(step))
                else -> compact.write(input)
            }
            before = step?.world
        }
        return Replay(episode.seed, compact.toPersistentList())
    }

    private fun MutableList<Int>.selection(
        before: World,
        after: Step,
    ) {
        val miss = after.emits.filterIsInstance<Emit.ToolMiss>().firstOrNull()
        if (miss != null) {
            add(MISS)
            add(miss.interaction)
            return
        }
        for ((index, attempt) in after.world.pending.attempts) {
            val prior = before.pending.attempt(index)
            if (attempt.answers.size == prior.answers.size) continue
            settled(index, attempt)
            return
        }
    }

    private fun MutableList<Int>.settled(
        index: Int,
        attempt: Attempt,
    ) {
        val option = attempt.answers.last().option
        when (val answer = attempt.answer) {
            is ClauseTarget -> composed(listOf(COMPOSED, index, option), answer)
            is Target.Sequence -> ordered(listOf(ORDERED, index, option), answer.orderWords())
            is Target.Pick -> addAll(listOf(ANSWER, index, option, answer.index))
            is SetOf -> laid(listOf(LAID, index, option), answer)
            else -> write(Input.Choose(index, option))
        }
    }

    /** Letter by letter, because a later episode quotes the paper and the option alone cannot say it. */
    private fun MutableList<Int>.composed(
        answer: List<Int>,
        paper: ClauseTarget,
    ) {
        addAll(answer + paper.picked.size)
        for (clause in paper.picked) word(clause)
    }

    private fun MutableList<Int>.ordered(
        answer: List<Int>,
        words: List<String>,
    ) {
        addAll(answer + words.size)
        for (word in words) word(word)
    }

    private fun MutableList<Int>.word(text: String) {
        add(text.length)
        text.mapTo(this) { it.code }
    }

    /** The number of the grounds comes first. Of a file it keeps the whole, not the line, and nothing of a group's page. */
    private fun MutableList<Int>.laid(
        answer: List<Int>,
        table: SetOf,
    ) {
        val papers = table.items.mapNotNull { paper(it) }
        addAll(answer + papers.size)
        papers.forEach(::addAll)
    }

    private fun paper(paper: Target): List<Int>? =
        when (paper) {
            is Target.Pick -> paper.option?.let { listOf(ANSWER, it, paper.index) }
            is Target.Pin -> named(PIN, paper.id.value)
            is Target.File -> named(FILE, paper.id.value)
            is Target.Line -> named(FILE, paper.file.value)
            is LogRowTarget -> named(FILE, paper.file.value)
            else -> paper.messageRow()?.let { (thread, seq) -> named(BOOKMARK, thread.value) + seq }
        }

    /** By its name and never by its place in a list: an update may put one more in front of it. */
    private fun named(
        kind: Int,
        name: String,
    ): List<Int> =
        buildList {
            add(kind)
            word(name)
        }

    @Suppress("CyclomaticComplexMethod")
    private fun MutableList<Int>.write(input: Input) {
        when (input) {
            Input.Send -> add(SEND)
            is Input.Choose -> addAll(listOf(CHOSEN, input.interaction, input.option))
            is Input.Present -> present(input)
            is Input.PinIt -> addAll(listOf(PIN, pins.position(input.pin)))
            is Input.SavePin -> pin(input.tag(), input.thread, input.seq, input.part, input.episode)
            is Input.DropPin -> pin(input.tag(), input.thread, input.seq, input.part, input.episode)
            is Input.Hint -> addAll(listOf(HINT, input.interaction))
            is Input.Timeout -> timeout(input)
            is Input.Dismiss -> addAll(listOf(DISMISS, input.interaction))
            is Input.Fill -> fill(input)
            is Input.Act, is Input.Submit -> error("Resolve targets before encoding")
        }
    }

    /** A part is written out letter by letter: a pin that was dropped again has left no trace in the result. */
    @Suppress("LongParameterList")
    private fun MutableList<Int>.pin(
        tag: Int,
        thread: ThreadId,
        seq: Int,
        part: Target?,
        episode: Int?,
    ) {
        addAll(listOf(tag, thread.value.code, seq))
        if (episode != null) add(episode)
        if (part != null || episode != null) word(part?.address.orEmpty())
    }

    private fun Input.SavePin.tag() =
        if (episode != null) {
            SAVE_EARLIER
        } else if (part != null) {
            SAVE_PART
        } else {
            SAVE
        }

    private fun Input.DropPin.tag() =
        if (episode != null) {
            DROP_EARLIER
        } else if (part != null) {
            DROP_PART
        } else {
            DROP
        }

    private fun MutableList<Int>.fill(input: Input.Fill) {
        if (input.signed == null) {
            addAll(listOf(FILL, input.page, input.values.size))
            addAll(input.values)
        } else {
            addAll(listOf(SIGNED, input.page, input.signed.size))
            input.signed.forEach { word(it) }
        }
    }

    private fun MutableList<Int>.timeout(input: Input.Timeout) {
        val taken = input.option
        addAll(if (taken == null) listOf(TIMEOUT, input.interaction) else listOf(SILENCE, input.interaction, taken))
    }

    private fun MutableList<Int>.present(input: Input.Present) {
        input.option?.let { addAll(listOf(SHOWN, it, input.left ?: Input.UNANSWERED)) }
        val saved = playerEvidence(input.pin.value)
        if (saved == null) {
            val place = pins.indexOf(input.pin).takeIf { it in pins.indices }
            addAll(listOf(PROOF, input.interaction, place ?: input.pin.value.code))
        } else {
            addAll(listOf(if (saved.part == null) BOOKMARK else BOOKMARK_PART, input.interaction))
            addAll(listOf(saved.thread.value.code, saved.seq))
            saved.part?.let { word(it.address) }
        }
    }

    private fun <T> List<T>.position(value: T): Int = indexOf(value).also { check(it in indices) }

    /** Null when the codes no longer fit the script they were written with. */
    fun journalOrNull(): Journal? =
        try {
            journal()
        } catch (_: IndexOutOfBoundsException) {
            null
        } catch (_: NoSuchElementException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    fun journal(): Journal {
        val reader = CodeReader(title, pack, pins, result.replay.codes)
        return Journal(reader.inputs().toPersistentList())
    }

    internal companion object {
        const val SEND = -1
        const val PROOF = -2
        const val BOOKMARK = -3
        const val PIN = -4
        const val SAVE = -5
        const val DROP = -6
        const val HINT = -7
        const val TIMEOUT = -8
        const val DISMISS = -9
        const val FILL = -10
        const val MISS = -11
        const val COMPOSED = -12
        const val ANSWER = -13
        const val SAVE_PART = -14
        const val DROP_PART = -15
        const val BOOKMARK_PART = -16
        const val LAID = -17
        const val SAVE_EARLIER = -18
        const val DROP_EARLIER = -19
        const val ORDERED = -20
        const val SILENCE = -21
        const val SIGNED = -22
        const val SHOWN = -23
        const val CHOSEN = -24

        // Only among the papers of a case.
        const val FILE = -1
    }
}

/** A place in a list moves when an update adds to it, a name does not. Below zero, so that no old place can be one. */
internal val String.code: Int get() = hashCode() or Int.MIN_VALUE
