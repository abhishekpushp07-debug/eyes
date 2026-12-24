package studio.engine

import studio.engine.query.mediaThreadRows
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack

/** Test-only independent first-right replay and access to the real list preview classification. */
public class ListBestRoute {
    private val fixture = sample(referenceId)
    public val title: TitlePack = fixture.first
    public val pack: EpisodePack = fixture.second
    public val words: Lexicon = Lexicon.layered(Lexicons.defaults, Lexicon(title.lexicon))
    public val milestones: List<Int>
    public val inputs: List<Input>
    public val app: AppId
    public val groupKinds: List<Boolean>
    public val replay: List<World>

    init {
        val trace = mutableListOf<Input>()
        val groups = title.cast.threads.filter { it.kind == ThreadKind.GROUP }.associateBy { it.id }
        val seen = linkedSetOf<ThreadId>()
        val positions = mutableListOf<Int>()
        val worlds = mutableListOf<World>()
        val creations = mutableListOf<Boolean>()
        var step = Vm.run(pack, World.start(title, pack))
        while (true) {
            for (event in step.emits.filterIsInstance<Emit.ItemAdded>()) {
                val thread = (event.context as? OpContext.InThread)?.id ?: continue
                if (thread !in groups || seen.size == 2 || !seen.add(thread)) continue
                positions += event.item.seq
                creations += (event.item as? Item.Pill)?.event?.kind == "group.created"
                worlds += step.world
            }
            if (step.world.status == Status.ENDED) break
            check(trace.size < 500)
            val input = checkNotNull(FirstRight(fixture, step))
            step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
            trace += input
        }
        check(seen.size == 2 && positions.last() < step.world.seq)
        app = groups.getValue(seen.first()).host
        check(groups.getValue(seen.last()).host == app)
        positions += step.world.seq
        worlds += step.world
        milestones = positions.toList()
        inputs = trace.toList()
        groupKinds = creations.toList()
        replay = worlds.toList()
    }

    public fun acceptsAction(session: TitleSession, inputIndex: Int): Boolean {
        val state = session.state.value
        return session.world.seq == state.view.revealed && session.journal.inputs.size == inputIndex
    }

    public fun compare(session: TitleSession): Boolean =
        session.journal.inputs == inputs && WorldHash.of(session.world) == WorldHash.of(replay.last())

    public fun previewKinds(state: SessionState): Map<ThreadId, String?> =
        state.view.mediaThreadRows(title, state.director, state.readThrough.mapValues { it.value.toLong() }, words)
            .associate { it.id to it.activity.preview?.kind?.name }
}
