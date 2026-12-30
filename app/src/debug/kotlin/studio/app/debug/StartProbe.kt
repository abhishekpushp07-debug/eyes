package studio.app.debug

import studio.app.RootHost
import studio.app.RootState
import studio.engine.save.SaveCodec
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Hash

/** Do not attach diagnostics to an unrelated or already completed episode. */
internal suspend fun RootHost.startProbe(): WorldProbe? {
    val active = (state.value as? RootState.InTitle) ?: return null
    val installed = title.value?.takeIf { it.manifest.id == active.titleId } ?: return null
    if (!active.session.flush()) return null
    val save = graph.store(active.titleId).load().getOrNull() ?: return null
    val current = save.current ?: return null
    val pack = graph.packs.episode(current.key).getOrNull() ?: return null
    val start = World.start(installed, pack, current.carry, current.seed)
    val replay = Replayer.replay(pack, start, current.journal) as? ReplayResult.Finished ?: return null
    if (state.value !== active || active.session.debugHash() != WorldHash.of(replay.step.world)) return null
    return WorldProbe(pack, replay.step, Hash.sha256(SaveCodec.encode(save)).hex, save.season)
}
