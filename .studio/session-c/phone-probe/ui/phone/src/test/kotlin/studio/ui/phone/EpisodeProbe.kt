package studio.ui.phone

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContentHash
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.Fixtures
import studio.ui.phone.notify.Arrival
import kotlin.test.Test

internal data class Delivery(
    val row: Arrival<ThreadId>,
    val at: StoryInstant,
    val created: Boolean,
)

internal class Opening(
    val arrivals: List<Delivery>,
    val hosts: Map<ThreadId, AppId>,
    val second: Int,
    val replayHash: ContentHash,
    val stepHash: ContentHash,
    val groupIds: Set<ThreadId>,
    val metrics: Map<String, Int>,
)

// No director is present. This probe consumes only incoming thread bubbles and group-creation pills.
private fun Emit.ItemAdded.delivery(world: World): Delivery? {
    val id = (context as? OpContext.InThread)?.id ?: return null
    val source = item
    val body = when (source) {
        is Item.Bubble -> if (source.from == world.player) return null else source.body
        is Item.Pill -> if (source.event.kind == "group.created") null else return null
        else -> return null
    }
    val sender = when (source) {
        is Item.Bubble -> world.cast.contacts.firstOrNull { it.id == source.from }?.name.orEmpty()
        is Item.Pill -> source.event.fields["who"].orEmpty()
    }
    val preview = when (body) {
        is Body.Text -> body.text
        is Body.Media -> body.caption
        is Body.Forward -> body.what
        is Body.Doc -> body.name
        null -> "group.created"
    }
    val at = checkNotNull(source.at) { "no event minute" }
    return Delivery(Arrival(source.seq.toLong(), id, sender, preview), at, body == null)
}

private fun nextInput(block: Block): Input = when(block) {
    Block.NeedsSend -> Input.Send
    is Block.NeedsChoice -> Input.Choose(block.interaction, 0)
    is Block.NeedsPage -> error("unexpected page before boundary")
    Block.Ended -> error("unexpected end before boundary")
    Block.Faulted -> error("invalid engine state")
}

internal fun episodeProbe(): Opening {
    val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    val (title, pack) = replayPack(id)
    val start = World.start(title, pack)
    val hosts = title.cast.threads.associate { it.id to it.host }
    var step = Vm.run(pack, start)
    var journal = Journal()
    val rows = mutableListOf<Delivery>()
    var index = -1
    var tail = 0
    var hash: ContentHash? = null
    var stepHash: ContentHash? = null
    var steps = 0
    var sends = 0
    var decisions = 0
    var events = 0
    val groupIds = title.cast.threads.filter { it.kind == ThreadKind.GROUP }.map { it.id }.toSet()
    val groups = linkedSetOf<ThreadId>()
    while (steps++ < 200) {
        check(Invariants.check(pack, step.world).isEmpty()) { "engine invariant" }
        check(step.block != Block.Faulted) { "faulted episode" }
        val delivered = step.emits.filterIsInstance<Emit.ItemAdded>()
        events += delivered.size
        for ((i, event) in delivered.withIndex()) {
            (event.context as? OpContext.InThread)?.id?.takeIf { it in groupIds }?.let(groups::add)
            val entry = event.delivery(step.world) ?: continue
            rows += entry
            if (entry.created && groups.elementAtOrNull(1) == entry.row.context) {
                index = rows.lastIndex
                tail = delivered.lastIndex - i
                val replay = Replayer.replay(pack, start, journal)
                check(replay is ReplayResult.Finished) { "journal rejected" }
                hash = ContentHash(WorldHash.of(replay.step.world))
                stepHash = ContentHash(WorldHash.of(step.world))
                check(hash == stepHash) { "journal divergence" }
                sends = journal.inputs.count { it == Input.Send }
                decisions = journal.inputs.size - sends
            }
        }
        if (index >= 0 && rows.size >= 50) break
        val input = nextInput(step.block)
        val next = Vm.apply(pack, step.world, input).getOrNull()
        checkNotNull(next) { "input rejected at accepted-count ${journal.inputs.size}" }
        journal = journal.append(input)
        step = next
    }
    val metrics = mapOf(
        "opening-notices" to index + 1,
        "opening-sends" to sends,
        "opening-decisions" to decisions,
        "opening-step-tail" to tail,
        "engine-steps" to steps,
        "engine-events" to events,
        "notice-candidates" to rows.size,
        "eligible-threads" to rows.map { it.row.context }.distinct().size,
        "missing-hosts" to rows.count { it.row.context !in hosts },
        "opening-minute-matches" to if (rows.first().at.clock.minuteOfDay == 360) 1 else 0,
        "matching-journal-hashes" to if (hash != null) 1 else 0,
    )
    writeCounts("episode-policy", metrics)
    check(rows.size >= 50 && index >= 0 && hash != null) { "early termination" }
    check(rows.zipWithNext().all { (a,b) -> a.row.seq < b.row.seq }) { "nonmonotonic delivery" }
    return Opening(rows, hosts, index, hash, checkNotNull(stepHash), groupIds, metrics)
}

internal class EpisodeProbeTest {
    @Test
    fun journalAndTypedDeliveries() {
        val opening = episodeProbe()
        check(opening.arrivals.all { it.row.context in opening.hosts }) { "missing app host" }
    }
}
