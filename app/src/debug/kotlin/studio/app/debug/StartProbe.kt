package studio.app.debug

import kotlinx.collections.immutable.toPersistentMap
import studio.app.RootHost
import studio.app.RootState
import studio.engine.save.SaveCodec
import studio.engine.save.SaveFile
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.Hash
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

/** Do not attach diagnostics to an unrelated or already completed episode. */
internal suspend fun RootHost.startProbe(): WorldProbe? {
    val active = (state.value as? RootState.InTitle) ?: return null
    val installed = title.value?.takeIf { it.manifest.id == active.titleId } ?: return null
    if (!active.session.flush()) return null
    val save = graph.store(active.titleId).load().getOrNull() ?: return null
    val current = save.current ?: return null
    val pack = graph.packs.episode(current.key).getOrNull() ?: return null
    val probe = save.probe(installed, pack) ?: return null
    return probe.takeIf { state.value === active && active.session.debugHash() == WorldHash.of(it.step.world) }
}

/** Where the save stands. Null when it has no open episode, or its answers no longer fit the [pack]. */
internal fun SaveFile.probe(
    title: TitlePack,
    pack: EpisodePack,
): WorldProbe? {
    val open = current ?: return null
    val start = World.start(title, pack, open.carry, open.seed)
    val replay = Replayer.replay(pack, start, open.journal) as? ReplayResult.Finished ?: return null
    return WorldProbe(pack, replay.step, Hash.sha256(SaveCodec.encode(this)).hex, season, open.journal.inputs.size)
}

internal enum class CarryPreset { DEFAULT, LOW, HIGH }

internal fun CarryPreset.build(title: TitlePack): Carry =
    Carry(
        meters =
            title.manifest.meters
                .associate { meter ->
                    val level =
                        when (this) {
                            CarryPreset.DEFAULT -> meter.start
                            CarryPreset.LOW -> meter.min
                            CarryPreset.HIGH -> meter.max
                        }
                    meter.id to level
                }.toPersistentMap(),
    )

/** Developer jumps are isolated simulations. They never overwrite an automatic slot. */
internal suspend fun RootHost.preview(
    number: Int,
    preset: CarryPreset,
    seed: Long,
): WorldProbe? {
    val installed = title.value ?: return null
    val manifest = installed.manifest
    val season = manifest.seasons.firstOrNull { it.episodes.any { ref -> ref.number == number } } ?: return null
    val key = EpisodeKey(manifest.id, season.id, number)
    val pack = graph.packs.episode(key).getOrNull() ?: return null
    return WorldProbe(pack, Vm.run(pack, World.start(installed, pack, preset.build(installed), seed)))
}
