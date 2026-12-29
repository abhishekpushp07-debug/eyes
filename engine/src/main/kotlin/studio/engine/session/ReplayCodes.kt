package studio.engine.session

import kotlinx.collections.immutable.toPersistentList
import studio.engine.field.orderWords
import studio.engine.field.wordsOrder
import studio.engine.save.CurrentEpisode
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.address
import studio.engine.vm.addressed
import studio.engine.vm.messageRow
import studio.engine.vm.playerEvidence
import studio.engine.world.Attempt
import studio.engine.world.EpisodeResult
import studio.engine.world.PlayerPin
import studio.engine.world.Replay
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** Nonnegative values index the pack's ordered options. Negative tags introduce other input forms. */
internal class ReplayCodes(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val result: EpisodeResult,
) {
    private val choices =
        pack.interactions.flatMapIndexed { question, def ->
            def.options.indices.map { option -> Input.Choose(question, option) }
        }
    private val pins =
        result.carry.inventory.pins.keys
            .sortedBy { it.value }
    private val threads = title.cast.threads.map { it.id }
    private val files by lazy {
        title.files
            ?.files
            .orEmpty()
            .map { it.id }
    }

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
        when (val answer = attempt.answer) {
            is ClauseTarget -> composed(index, answer)
            is Target.Sequence -> order(index, answer.orderWords())
            is Target.Pick -> addAll(listOf(ANSWER, index, answer.option ?: ANY, answer.index))
            is SetOf -> laid(index, answer)
            else -> write(Input.Choose(index, attempt.answers.last().option))
        }
    }

    /** Letter by letter, because a later episode quotes the paper and the option alone cannot say it. */
    private fun MutableList<Int>.composed(
        interaction: Int,
        paper: ClauseTarget,
    ) {
        addAll(listOf(COMPOSED, interaction, paper.picked.size))
        for (clause in paper.picked) word(clause)
    }

    private fun MutableList<Int>.order(
        interaction: Int,
        words: List<String>,
    ) {
        addAll(listOf(ORDERED, interaction, words.size))
        for (word in words) word(word)
    }

    private fun MutableList<Int>.word(text: String) {
        add(text.length)
        text.mapTo(this) { it.code }
    }

    /** The number of the grounds comes first. Of a file it keeps the whole, not the line, and nothing of a group's page. */
    private fun MutableList<Int>.laid(
        interaction: Int,
        table: SetOf,
    ) {
        val papers = table.items.mapNotNull { paper(it) }
        addAll(listOf(LAID, interaction, papers.size))
        papers.forEach(::addAll)
    }

    private fun paper(paper: Target): List<Int>? =
        when (paper) {
            is Target.Pick -> listOf(ANSWER, paper.option ?: ANY, paper.index)
            is Target.Pin -> listOf(PIN, pins.position(paper.id))
            is Target.File -> listOf(FILE, files.position(paper.id))
            is Target.Line -> listOf(FILE, files.position(paper.file))
            is LogRowTarget -> listOf(FILE, files.position(paper.file))
            else -> paper.messageRow()?.let { (thread, seq) -> listOf(BOOKMARK, threads.position(thread), seq) }
        }

    @Suppress("CyclomaticComplexMethod")
    private fun MutableList<Int>.write(input: Input) {
        when (input) {
            Input.Send -> add(SEND)
            is Input.Choose -> add(choices.position(input))
            is Input.Present -> present(input)
            is Input.PinIt -> addAll(listOf(PIN, pins.position(input.pin)))
            is Input.SavePin -> pin(input.tag(), input.thread, input.seq, input.part, input.episode)
            is Input.DropPin -> pin(input.tag(), input.thread, input.seq, input.part, input.episode)
            is Input.Hint -> addAll(listOf(HINT, input.interaction))
            is Input.Timeout -> addAll(listOf(TIMEOUT, input.interaction))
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
        addAll(listOf(tag, threads.position(thread), seq))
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
        addAll(listOf(FILL, input.page, input.values.size))
        addAll(input.values)
    }

    private fun MutableList<Int>.present(input: Input.Present) {
        val saved = playerEvidence(input.pin.value)
        if (saved == null) {
            addAll(listOf(PROOF, input.interaction, pins.position(input.pin)))
        } else {
            addAll(listOf(if (saved.part == null) BOOKMARK else BOOKMARK_PART, input.interaction))
            addAll(listOf(threads.position(saved.thread), saved.seq))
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
        val codes = result.replay.codes
        val source = codes.iterator()
        val inputs = mutableListOf<Input>()
        while (source.hasNext()) inputs.add(source.read(codes.size))
        return Journal(inputs.toPersistentList())
    }

    @Suppress("CyclomaticComplexMethod")
    private fun Iterator<Int>.read(limit: Int): Input =
        when (val tag = next()) {
            SEND -> Input.Send

            PROOF -> Input.Present(next(), pins[next()])

            BOOKMARK -> Input.Present(next(), PlayerPin(threads[next()], next(), pack.header.episode))

            PIN -> Input.PinIt(pins[next()])

            SAVE -> Input.SavePin(threads[next()], next())

            DROP -> Input.DropPin(threads[next()], next())

            BOOKMARK_PART -> Input.Present(next(), PlayerPin(threads[next()], next(), pack.header.episode, part(limit)))

            SAVE_PART -> Input.SavePin(threads[next()], next(), part(limit))

            DROP_PART -> Input.DropPin(threads[next()], next(), part(limit))

            SAVE_EARLIER -> earlier(limit).run { Input.SavePin(thread, seq, part, episode) }

            DROP_EARLIER -> earlier(limit).run { Input.DropPin(thread, seq, part, episode) }

            HINT -> Input.Hint(next())

            TIMEOUT -> Input.Timeout(next())

            DISMISS -> Input.Dismiss(next())

            FILL -> fill(limit)

            COMPOSED -> Input.Submit(next(), ClauseTarget(List(size(limit)) { word(limit) }))

            ORDERED -> Input.Submit(next(), List(size(limit)) { word(limit) }.wordsOrder())

            ANSWER -> Input.Submit(next(), number())

            LAID -> Input.Submit(next(), SetOf(List(size(limit)) { paper() }.toSet()))

            // The VM treats an empty, unaddressed message fragment as an unmatched target.
            MISS -> Input.Submit(next(), Target.Message(ThreadId("unmatched"), ""))

            else -> choices[tag]
        }

    /** The option first and then the place in it, so that an update may add to an earlier option. */
    private fun Iterator<Int>.number(): Target.Pick {
        val option = next().takeIf { it != ANY }
        return Target.Pick(next(), option)
    }

    private fun Iterator<Int>.paper(): Target =
        when (next()) {
            ANSWER -> number()
            PIN -> Target.Pin(pins[next()])
            FILE -> Target.File(files[next()])
            else -> Target.Sequence(listOf(Target.Thread(threads[next()]), Target.Pick(next())))
        }

    private fun Iterator<Int>.fill(limit: Int): Input.Fill {
        val page = next()
        return Input.Fill(page, List(size(limit)) { next() })
    }

    private fun Iterator<Int>.word(limit: Int): String = String(CharArray(size(limit)) { next().toChar() })

    private fun Iterator<Int>.part(limit: Int): Target = requireNotNull(addressed(word(limit)))

    /** No letters mean the whole row. */
    private fun Iterator<Int>.earlier(limit: Int): PlayerPin {
        val row = PlayerPin(threads[next()], next(), next())
        val part = word(limit)
        return if (part.isEmpty()) row else row.copy(part = requireNotNull(addressed(part)))
    }

    private fun Iterator<Int>.size(limit: Int): Int = next().also { require(it in ZERO..limit) }

    private companion object {
        const val ZERO = 0
        const val ANY = -1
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

        // Only among the papers of a case.
        const val FILE = -1
    }
}
