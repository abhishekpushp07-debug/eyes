package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.authoredClock
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId

/** One episode with the way back from each operation to the writer's line. */
internal class WrittenEpisode(
    tree: SeasonTree,
    lowered: LoweredEpisode,
) {
    val pack: EpisodePack = lowered.pack
    val origin = FileOrigin(pack.header.season, pack.header.episode)
    private val refs = lowered.sources.refs
    private val times = tree.resolved.times
    private val episode = tree.episodes.find { it.number == pack.header.episode }
    private val items =
        episode
            ?.ast
            ?.items
            .orEmpty()
            .associateBy { it.ref }

    /** A line that goes back in time is told already. It may be a memory, and a memory is nobody's whereabouts. */
    private val back =
        (tree.problems + episode?.problems.orEmpty())
            .filter { it.code == ProblemCode.SEMANTIC_CLOCK_BACK }
            .mapNotNullTo(mutableSetOf()) { it.ref }

    val scenes: List<SourceRef> =
        pack.ops.indices
            .filter { pack.ops[it] is Op.Scene }
            .map(refs::get)

    fun ref(pc: Int): SourceRef = refs[pc]

    fun first(ref: SourceRef): Int? = refs.indexOf(ref).takeIf { it in refs.indices }

    fun at(pc: Int) = times[refs[pc]].takeIf { refs[pc] !in back }

    /** Whether the writer put a clock on this very line. The others only follow the line above. */
    fun timed(pc: Int): Boolean = items[refs[pc]]?.authoredClock { null } != null
}

/** Where the scene stands. It has no [place] while nobody can say on which way the player came here. */
private data class Stage(
    val place: PlaceId? = null,
    val opened: SourceRef? = null,
    val timed: Boolean = false,
    val far: Boolean = false,
) {
    fun joined(other: Stage) =
        if (place != other.place || opened != other.opened) {
            Stage()
        } else {
            copy(timed = timed && other.timed, far = far || other.far)
        }
}

/** Reads one episode from top to bottom and notes who is where, and who writes when. */
internal class SceneWalk(
    private val index: Int,
    private val chapter: WrittenEpisode,
    private val voices: Voices,
    private val player: ContactId,
) {
    private val found = mutableListOf<Presence>()
    private var stage = Stage()
    private var context: OpContext = OpContext.InScene

    fun read(): List<Presence> {
        val ahead = mutableMapOf<Int, Stage>()
        for ((pc, op) in chapter.pack.ops.withIndex()) {
            ahead.remove(pc)?.let { stage = stage.joined(it) }
            when (op) {
                // It carries the clock of the line below, which may open another scene.
                is Op.Enter -> context = op.context

                is Op.JumpUnless -> ahead[op.to] = ahead[op.to]?.joined(stage) ?: stage

                else -> line(pc, op)
            }
        }
        return found
    }

    private fun line(
        pc: Int,
        op: Op,
    ) {
        if (op is Op.Scene) stage = Stage(op.place, chapter.ref(pc))
        if (chapter.timed(pc)) stage = stage.copy(timed = true)
        if (op is Op.Sys && op.event.kind in ELSEWHERE) stage = stage.copy(far = true)
        note(pc, op)
    }

    private fun note(
        pc: Int,
        op: Op,
    ) {
        val spot = Spot(index, pc)
        when (val where = context) {
            is OpContext.InThread -> each(spot, op) { at, ops -> ops.forEach { message(at, it, where) } }
            is OpContext.InScene -> if (stage.place != null && stage.timed) scene(spot, op)
            is OpContext.InApp -> Unit
        }
    }

    private fun scene(
        spot: Spot,
        op: Op,
    ) {
        if (chapter.timed(spot.pc)) stand(player, spot, opening(op))
        each(spot, op) { at, ops -> heard(at, ops.flatMap { it.beats() }) }
    }

    /** The operation itself, or what follows each option of a question. */
    private fun each(
        spot: Spot,
        op: Op,
        read: (Spot, List<Op>) -> Unit,
    ) {
        val question = chapter.pack.asked(spot.pc) ?: return read(spot, listOf(op))
        for ((option, def) in question.options.withIndex()) read(spot.copy(option = option), def.outcome)
    }

    /** A voice counts when it is in the room. After a call or a recorder nobody can tell from the script. */
    private fun heard(
        spot: Spot,
        beats: List<String>,
    ) {
        if (stage.far) return
        for ((who, words) in voices.of(beats)) stand(who, spot, words)
    }

    private fun stand(
        who: ContactId,
        spot: Spot,
        words: String,
    ) {
        val at = chapter.at(spot.pc) ?: return
        val fact = LaneFact(Target.Pick(spot.pc), LaneId(who.value), at, place = stage.place)
        val ref = chapter.ref(spot.pc)
        found.add(Presence(fact, spot, ref, words, stage.opened ?: ref))
    }

    /** What somebody writes says when, and never where. */
    private fun message(
        spot: Spot,
        op: Op,
        thread: OpContext.InThread,
    ) {
        if (op !is Op.Say) return
        val at = chapter.at(spot.pc)?.takeUnless { op.meta.dated } ?: return
        val words = op.body.printed()
        val source = Target.Message(thread.id, words)
        found.add(Presence(LaneFact(source, LaneId(op.from.value), at), spot, chapter.ref(spot.pc), words))
    }

    private fun opening(op: Op): String =
        when (op) {
            is Op.Scene -> "You are at ${chapter.pack.places[op.place] ?: op.place}"
            is Op.Narrate -> op.beats.firstOrNull().orEmpty()
            else -> chapter.pack.places[stage.place].orEmpty()
        }

    private companion object {
        val ELSEWHERE =
            setOf(EventKinds.CALL_DIALING, EventKinds.CALL_ENDED, EventKinds.RECORDER_ON, EventKinds.RECORDER_OFF)
    }
}

internal fun Op.beats(): List<String> =
    when (this) {
        is Op.Scene -> beats
        is Op.Narrate -> beats
        else -> emptyList()
    }

/** What the phone shows of a message. */
internal fun Body.printed(): String =
    when (this) {
        is Body.Text -> text
        is Body.Doc -> name
        is Body.Forward -> what
        is Body.Media -> caption
    }

private fun EpisodePack.asked(pc: Int): InteractionDef? = (ops[pc] as? Op.Ask)?.let { interactions[it.interaction] }
