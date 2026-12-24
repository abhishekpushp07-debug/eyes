package studio.app.debug

import studio.app.RootHost
import studio.app.RootState
import studio.engine.save.SaveCodec
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.Hash

internal suspend fun RootHost.startProbe(): WorldProbe? {
    val installed = title.value ?: return null
    if (!flushActive()) return null
    val manifest = installed.manifest
    val season = manifest.seasons.first()
    val save = graph.store(manifest.id).load().getOrNull()
    val current = save?.current
    val key = current?.key ?: EpisodeKey(manifest.id, season.id, season.episodes.first().number)
    val pack = graph.packs.episode(key).getOrNull() ?: return null
    val start = World.start(installed, pack, current?.carry ?: Carry(), current?.seed ?: INITIAL_SEED)
    val replay = Replayer.replay(pack, start, current?.journal ?: Journal()) as? ReplayResult.Finished ?: return null
    val hash = save?.let { Hash.sha256(SaveCodec.encode(it)).hex }
    return WorldProbe(pack, replay.step, hash)
}

private suspend fun RootHost.flushActive(): Boolean {
    val session = (state.value as? RootState.InTitle)?.session ?: return false
    return session.flush()
}

private const val INITIAL_SEED = 0L
