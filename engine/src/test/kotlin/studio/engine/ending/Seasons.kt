package studio.engine.ending

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.randomPlay
import studio.engine.sample
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.compact
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import kotlin.test.assertIs

/** Plays whole seasons the way the session stores them: each episode from the carry of the last, then compacted. */
internal class Seasons(
    private val id: String,
) {
    val title: TitlePack = sample(id).first
    val episodes: IntRange =
        title.manifest.seasons
            .first()
            .episodes.indices
            .let { it.first.inc()..it.last.inc() }

    fun pack(episode: Int): EpisodePack = sample(id, episode).second

    fun play(seed: Long): SaveFile {
        var file = SaveFile(title.manifest.id, title.manifest.version)
        for (episode in episodes) {
            val start = World.start(title, pack(episode), file.season.carryFor(episode), seed)
            file = file.finish(episode, seed, randomPlay(pack(episode), start, seed + episode))
        }
        return file
    }

    /** Goes on from an open episode with [inputs], up to its end. */
    fun SaveFile.finish(
        episode: Int,
        seed: Long,
        inputs: List<Input>,
    ): SaveFile {
        val pack = pack(episode)
        val carry = season.carryFor(episode)
        val journal = Journal(inputs.toPersistentList())
        val start = World.start(title, pack, carry, seed)
        val world = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step.world
        val header = pack.header
        val director = DirectorSnapshot(revealed = world.seq, ended = true)
        val current =
            CurrentEpisode(world.episode, header.contentHash, header.structureHash, carry, seed, journal, director)
        return copy(current = current).compact(title, pack, world)
    }
}
