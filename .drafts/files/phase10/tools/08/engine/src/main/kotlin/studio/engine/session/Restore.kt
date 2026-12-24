package studio.engine.session

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.director.EpisodeEnding
import studio.engine.director.notice
import studio.engine.save.SaveFile
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Invariants
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.EpisodeResult
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

@Suppress("LongParameterList")
internal data class Restored(
    val pack: EpisodePack,
    val file: SaveFile?,
    val carry: Carry,
    val seed: Long,
    val step: Step,
    val point: DirectorSnapshot?,
)

internal fun rebuild(
    title: TitlePack,
    pack: EpisodePack,
    file: SaveFile?,
    seed: Long,
): Outcome<Restored> {
    val current = file?.current
    val done =
        file
            ?.season
            ?.results
            ?.lastOrNull()
            ?.takeIf { current == null }
    val carry = current?.carry ?: done?.carry ?: Carry()
    val origin = current?.seed ?: seed
    val start = World.start(title, pack, carry, origin)
    val boot =
        when {
            current != null -> restoreCurrent(title, pack, file, start)
            done != null -> Restored(pack, file, carry, origin, start.finished(done), DirectorSnapshot(ended = true))
            else -> Restored(pack, file, carry, origin, Vm.run(pack, start), null)
        }
    return boot.checked()
}

private fun restoreCurrent(
    title: TitlePack,
    pack: EpisodePack,
    file: SaveFile,
    start: World,
): Restored {
    val current = checkNotNull(file.current)
    val replay = Replayer.replay(pack, start, current.journal)
    val point = current.director.wording(title, replay.step)
    return Restored(pack, file, current.carry, current.seed, replay.step, point)
}

private fun Restored.checked(): Outcome<Restored> {
    val current = file?.current
    return when {
        current != null && current.key != step.world.episode -> issue(ProblemCode.SAVE_CORRUPT, "Wrong episode")
        Invariants.check(pack, step.world).isNotEmpty() -> issue(ProblemCode.SAVE_CORRUPT, "Invalid replay state")
        point != null && !point.valid(step) -> issue(ProblemCode.SAVE_CORRUPT, "Invalid reveal position")
        else -> Outcome.Ok(this)
    }
}

private fun DirectorSnapshot.valid(step: Step): Boolean =
    revealed in INITIAL..step.world.seq &&
        completedEmits in INITIAL..step.emits.size &&
        elapsedHoldMs >= ZERO_MS &&
        (!ended || step.world.status == Status.ENDED)

private fun World.finished(result: EpisodeResult): Step =
    Step(copy(status = Status.ENDED, result = result, stats = result.stats), persistentListOf(), Block.Ended)

/** Preview and lock text are deliberately absent on disk. Resolve them from the installed script. */
private fun DirectorSnapshot.wording(
    title: TitlePack,
    step: Step,
): DirectorSnapshot {
    val lock = step.emits.filterIsInstance<Emit.Locked>().lastOrNull { it.endsEpisode == (ending != null) }
    val pending = step.emits.filterIsInstance<Emit.ItemAdded>().firstOrNull { it.item.seq == revealed.inc() }
    val restored =
        notices.map { notice ->
            val item = pending?.takeIf { it.context == notice.context }
            val next = item?.let { title.notice(it.context, it.item) }
            if (next != null && next.sender == notice.sender && next.kind == notice.kind) next else notice
        }
    return copy(
        notices = restored.toPersistentList(),
        lockText = lock?.text.takeIf { lockText != null },
        ending = lock?.takeIf { ending != null }?.let { EpisodeEnding(it.text) },
    )
}

private const val ZERO_MS = 0L

internal fun SessionState.restoring(boot: Restored?): SessionState {
    val file = boot?.file ?: return this
    return copy(
        readThrough = file.view.readThrough,
        committedInputs =
            file.current
                ?.journal
                ?.inputs
                ?.size ?: INITIAL,
    )
}
