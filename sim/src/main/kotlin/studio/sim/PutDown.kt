package studio.sim

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack

/** What somebody was in the middle of when he put the phone down. */
public enum class Pause {
    /** A message lies ready, and nothing goes on until he sends it. */
    WAIT,
    QUESTION,
    PROOF,

    /** A question that runs out. */
    CLOCK,
    PAGE,
}

/** A season that did not go on as it had stood when it was put down in [episode], such as `s1.e2`, on [line]. */
public data class WentApart(
    /** Alone it plays the season again, put down at the same places. */
    val seed: Long,
    val episode: String,
    val line: Int?,
)

/** Every season is played through, and played again with the same answers and the phone put down in every episode. */
public data class PutDown(
    val seasons: Int,
    val pauses: Map<Pause, Int>,
    val apart: List<WentApart>,
)

/** The phone is closed on the bytes that [write] makes of a save. They alone are there when he comes back. */
internal class PutDownRun(
    private val title: TitlePack,
    private val episodes: List<LoweredEpisode>,
    private val write: (SaveFile) -> ByteArray = SaveCodec::encode,
) {
    private val pauses = sortedMapOf<Pause, Int>()
    private val apart = mutableListOf<WentApart>()
    private var root = Rng(NONE.toLong())
    private val campaign =
        Campaign<Evening, Input>(episodes.size, ::observe) { _, episode, previous, policy, rng ->
            play(episodes[episode.dec()], previous?.world, policy, rng)
        }

    fun play(
        seasons: Int,
        seed: Long,
    ): PutDown {
        root = Rng(seed)
        pauses.clear()
        apart.clear()
        campaign.run(seasons, seed, PolicyMix.alone())
        return PutDown(seasons, pauses.toMap(), apart.toList())
    }

    /** The first episode of one season that went another way. */
    fun again(seed: Long): WentApart? {
        val evenings = campaign.replay(seed, PolicyMix.alone()).map { it.world }
        val at = evenings.indexOfFirst { it.apart }
        return evenings.getOrNull(at)?.let { WentApart(seed, episodes[at].pack.address, it.line) }
    }

    private fun observe(
        season: Int,
        episode: Int,
        trace: RunTrace<Evening, Input>,
    ) {
        val evening = trace.world
        evening.pauses.forEach { pauses.merge(it, ONCE, Int::plus) }
        if (evening.apart) {
            val seed = root.fork(season.toString()).state
            apart.add(WentApart(seed, episodes[episode.dec()].pack.address, evening.line))
        }
    }

    private fun play(
        episode: LoweredEpisode,
        before: World?,
        policy: Policy<Input>,
        rng: Rng,
    ): RunTrace<Evening, Input> {
        val pack = episode.pack
        val carry = before?.takeIf { it.episode.season == pack.header.season }?.result?.carry ?: Carry()
        val start = World.start(title, pack, carry)
        val run = VmRun(pack, title.manifest.vocab).play(start, policy, rng)
        val evening = Sitting(pack, carry, Vm.run(pack, start), run.journal).putDown(rng.fork("put down"), episode)
        return RunTrace(run.journal, evening, ExecutionCounts(run.ops, run.picks, run.counts), run.stop)
    }

    /** One episode that was already played with [inputs]. */
    private inner class Sitting(
        private val pack: EpisodePack,
        private val carry: Carry,
        first: Step,
        private val inputs: List<Input>,
    ) {
        private val steps =
            inputs.runningFold(
                Place(first, Journal()),
            ) { place, input -> checkNotNull(place.next(input)) }

        private fun Place.next(input: Input): Place? {
            val after = Vm.apply(pack, step.world, input).getOrNull() ?: return null
            return Place(after, journal.append(input, step.world, after))
        }

        /** First what he is in the middle of and then where, so that a rare kind of place gets its share. */
        fun putDown(
            rng: Rng,
            episode: LoweredEpisode,
        ): Evening {
            val last = steps.last()
            val kinds = inputs.indices.groupBy { pack.pause(steps[it].step) }.toSortedMap()
            val (chosen, next) = rng.pick(kinds.entries.toList())
            val (kind, places) = chosen ?: return Evening(last.step.world)
            val (index, end) = next.nextInt(places.size)
            val at = places[index]
            val times = if (end.nextInt(TWICE_IN).first == NONE) TWICE else ONCE
            val back = (ONCE..times).fold<Int, Place?>(steps[at]) { place, _ -> place?.let(::reopened) }
            val done = inputs.drop(at).fold(back) { place, input -> place?.next(input) }
            val same = done != null && done.hash() == last.hash() && done.keeps(last)
            val line = episode.line(pack.place(steps[at].step))
            return Evening(last.step.world, List(times) { kind }, !same, line)
        }

        /** Written, read and played up to the same place, as the phone does it. Nothing when that place is another one. */
        private fun reopened(place: Place): Place? {
            val saved = SaveCodec.decode(write(place.file())).getOrNull()?.current ?: return null
            val start = World.start(title, pack, saved.carry, saved.seed)
            val replay = Replayer.replay(pack, start, saved.journal) as? ReplayResult.Finished ?: return null
            return Place(replay.step, saved.journal).takeIf { it.hash() == place.hash() }
        }

        /** Of a wrong answer a save keeps that it was wrong and not what it was, so two journals can mean the same evening. */
        private fun Place.keeps(other: Place) =
            journal == other.journal || SaveCodec.encode(file()).contentEquals(SaveCodec.encode(other.file()))

        private fun Place.file() = SaveFile(title.manifest.id, title.manifest.version, current = save())

        private fun Place.save(): CurrentEpisode =
            CurrentEpisode(
                step.world.episode,
                pack.header.contentHash,
                pack.header.structureHash,
                carry,
                journal = Journal(journal.inputs.toPersistentList()),
                director = DirectorSnapshot(revealed = step.world.seq, completedEmits = step.emits.size),
                opIndex = step.world.cursor.pc,
                totalOps = pack.ops.size,
            )
    }

    private class Place(
        val step: Step,
        val journal: Journal,
    ) {
        fun hash(): String = WorldHash.of(step.world)
    }

    /** How an evening ended that was not interrupted, and what became of the other one. */
    private class Evening(
        val world: World,
        val pauses: List<Pause> = emptyList(),
        val apart: Boolean = false,
        val line: Int? = null,
    )
}

/** A question that waits for its answer has let the cursor go past it. */
private fun EpisodePack.place(step: Step): Int {
    val asked = (step.block as? Block.NeedsChoice)?.interaction ?: return step.world.cursor.pc
    return ops.indexOfFirst { it is Op.Ask && it.interaction == asked }
}

private fun EpisodePack.pause(step: Step): Pause {
    val asked = (step.block as? Block.NeedsChoice)?.interaction
    return when {
        step.block is Block.NeedsPage -> Pause.PAGE
        asked == null -> Pause.WAIT
        direction["choice.${place(step)}"].orEmpty().keys.any(clocks::contains) -> Pause.CLOCK
        interactions[asked].present == Presentation.PROOF -> Pause.PROOF
        else -> Pause.QUESTION
    }
}

private val clocks = setOf("deadline", "onTimeout")
private const val NONE = 0
private const val ONCE = 1
private const val TWICE = 2
private const val TWICE_IN = 4
