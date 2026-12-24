package studio.app.debug

import studio.app.RootHost
import studio.engine.vm.Vm
import studio.engine.world.EpisodeKey
import studio.engine.world.World

internal suspend fun RootHost.startProbe(): WorldProbe? {
    val installed = title.value ?: return null
    val manifest = installed.manifest
    val season = manifest.seasons.first()
    val key = EpisodeKey(manifest.id, season.id, season.episodes.first().number)
    val pack = graph.packs.episode(key).getOrNull() ?: return null
    return WorldProbe(pack, Vm.run(pack, World.start(installed, pack)))
}
