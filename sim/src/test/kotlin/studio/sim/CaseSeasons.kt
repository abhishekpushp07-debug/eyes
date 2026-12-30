package studio.sim

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Carry
import studio.engine.world.World

/** Whole seasons of the small title of phase 72, each evening on what the one before it left. */
internal class CaseSeasons(
    val title: CompiledInputs = LocalSimulation.load("p72"),
    private val sources: List<MoveSource> = MoveSources.all,
) {
    /** [after] hears of every evening in the order of the seasons, and [watch] of every step from several threads. */
    fun play(
        seasons: Int,
        watch: (Int, Step) -> Unit = { _, _ -> },
        after: (Int, RunTrace<World, Input>) -> Unit,
    ): CampaignReport<Input> =
        Campaign(
            title.episodes.size,
            { _, episode, trace -> after(episode, trace) },
        ) { _, episode, before, policy, rng ->
            val pack = title.episodes[episode.dec()]
            val start = World.start(title.title, pack, before?.result?.carry ?: Carry())
            VmRun(pack, title.title.manifest.vocab, sources) { watch(episode, it) }.play(start, policy, rng)
        }.run(seasons, SEED).report

    companion object {
        const val SEED = 72L
    }
}
