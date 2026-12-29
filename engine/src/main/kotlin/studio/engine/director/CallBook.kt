package studio.engine.director

import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Cast
import studio.script.model.SpeechProfile
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.SysEvent
import studio.script.model.story.CallScript

internal const val CALL_INCOMING = "call.incoming"
internal const val CALL_DIALING = "call.dialing"
internal const val CALL_MISSED = "call.missed"
internal val CALL_EVENTS = setOf(CALL_INCOMING, CALL_DIALING, CALL_MISSED, CallScript.ENDED)

/** What the pack knows about its calls before anybody rings. Read once, asked at every item. */
internal class CallBook(
    cast: Cast,
    private val pack: EpisodePack,
    private val speech: SpeechProfile,
) {
    private class Road(
        val speechMs: Long,
        val seconds: Int,
    )

    private val ops = pack.ops
    private val scripts = CallScript.of(cast, pack)
    private val lines: Map<Ctx, ContactId> =
        buildMap {
            for (thread in cast.threads) {
                if (thread.kind != ThreadKind.CALL) continue
                thread.members.singleOrNull()?.let { put(OpContext.InThread(thread.id), it) }
            }
        }
    private val oldChats =
        cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .map {
                OpContext.InThread(
                    it.id,
                )
            }.toSet()
    private val history =
        buildSet {
            var inOldChat = false
            for ((pc, op) in ops.withIndex()) {
                if (op is Op.Enter) inOldChat = isOld(op.context)
                if (inOldChat) add(pc)
            }
        }
    private val bodyEnds = ops.mapNotNullTo(mutableSetOf()) { (it as? Op.JumpUnless)?.to }

    // From each instruction to the end of its call.
    private val ahead = arrayOfNulls<Road>(ops.size)

    /** Whether this episode writes calls at all. The compiler asks the same before it speaks of a lost end. */
    val speaks: Boolean = scripts.isNotEmpty() || ops.any { (it as? Op.Sys)?.event?.kind == CALL_INCOMING }

    init {
        if (scripts.isNotEmpty()) for (pc in ops.indices.reversed()) ahead[pc] = road(pc)
    }

    /** A call in an old chat is over. Nothing rings because somebody reads about it. */
    fun isOld(context: Ctx): Boolean = context in oldChats

    fun onTheLine(context: Ctx): ContactId? = lines[context]

    fun speechMs(body: Body): Long = (body as? Body.Text)?.let { speech.durationMs(it.text) } ?: ZERO_MS

    /** The words that this ring leads to. Null when nobody picks up, or when only the length is told. */
    fun after(
        ring: Int,
        with: ContactId?,
    ): CallScript? {
        val seen = mutableSetOf<Int>()
        val open = ArrayDeque(roads(ring))
        while (open.isNotEmpty()) {
            val pc = open.removeFirst()
            if (pc !in ops.indices || !seen.add(pc)) continue
            scripts.firstOrNull { it.opensAt == pc && it.call.with == with }?.let { return it }
            if ((ops[pc] as? Op.Sys)?.event?.kind !in CALL_EVENTS) open += roads(pc)
        }
        return null
    }

    fun at(
        pc: Int,
        with: ContactId,
    ): CallScript? = scripts.firstOrNull { it.call.with == with && pc <= it.endsAt }

    fun hasWords(call: CallScript): Boolean =
        ops.subList(call.opensAt, call.endsAt.inc()).any { it is Op.Say || it is Op.Ask }

    /** The written time when the line at [pc] has been said: the share of its road, never more than its length. */
    fun reaches(
        pc: Int,
        saidMs: Long,
    ): Long {
        val rest = next(pc) ?: return ZERO_MS
        val length = rest.seconds * SECOND_MS
        val all = saidMs + rest.speechMs
        return if (all == ZERO_MS) length else length * saidMs / all
    }

    private fun roads(pc: Int): List<Int> =
        when (val op = ops[pc]) {
            is Op.Jump -> listOf(op.to)
            is Op.JumpUnless -> listOf(pc.inc(), op.to)
            else -> listOf(pc.inc())
        }

    private fun road(pc: Int): Road? =
        when (val op = ops[pc]) {
            is Op.Say -> next(pc)?.let { Road(it.speechMs + speechMs(op.body), it.seconds) }
            is Op.Sys -> op.event.takeUnless { pc in history }?.hangsUp() ?: next(pc)
            is Op.Ask -> longer(next(pc), op.hangsUp())
            is Op.Jump, is Op.JumpUnless -> roads(pc).map(ahead::getOrNull).reduce(::longer)
            is Op.Lock -> next(pc).takeUnless { op.endsEpisode }
            else -> next(pc)
        }

    /** Alternatives stand side by side. Who has taken one of them does not walk through the next. */
    private fun next(pc: Int): Road? {
        val to = pc.inc()
        if (to !in bodyEnds || ops[pc] is Op.JumpUnless) return ahead.getOrNull(to)
        val beside = generateSequence(to) { at -> (ops.getOrNull(at) as? Op.JumpUnless)?.to?.takeIf { it > at } }
        return ahead.getOrNull(beside.last())
    }

    /** The clock must not run past an end that may still come. */
    private fun longer(
        one: Road?,
        other: Road?,
    ): Road? =
        if (one == null || other == null) {
            one ?: other
        } else {
            Road(maxOf(one.speechMs, other.speechMs), minOf(one.seconds, other.seconds))
        }

    private fun Op.Ask.hangsUp(): Road? =
        options().flatMap { it.outcome }.firstNotNullOfOrNull { (it as? Op.Sys)?.event?.hangsUp() }

    private fun SysEvent.hangsUp(): Road? =
        takeIf { kind == CallScript.ENDED }?.let(CallScript::seconds)?.let { Road(ZERO_MS, it) }

    private fun Op.Ask.options(): List<OptionDef> =
        pack.interactions
            .getOrNull(interaction)
            ?.options
            .orEmpty()

    /** A saved item has lost its place. It is the last instruction before this step that says the same. */
    inner class Places(
        step: Step,
    ) {
        private val now = step.emits.filterIsInstance<Emit.ItemAdded>().associateBy { it.item.seq }
        private val here = now.values.firstNotNullOfOrNull { it.pc } ?: step.world.cursor.pc

        /** Null for what an answer brought. */
        fun of(item: Item): Int? {
            now[item.seq]?.let { return it.pc }
            val before = ops.subList(NOTHING, here.coerceIn(NOTHING, ops.size))
            return before.indexOfLast { it.brings(item) }.takeIf { it >= NOTHING && ops[it] !is Op.Ask }
        }

        private fun Op.brings(item: Item): Boolean =
            when (this) {
                is Op.Say -> item is Item.Bubble && item.from == from && item.body == body
                is Op.Sys -> item is Item.Pill && item.event == event
                is Op.Ask -> options().any { it.brings(item) }
                else -> false
            }

        private fun OptionDef.brings(item: Item): Boolean {
            val said = (item as? Item.Bubble)?.body as? Body.Text
            return (say != null && said?.text == say) || outcome.any { it.brings(item) }
        }
    }

    private companion object {
        const val NOTHING = 0
        const val SECOND_MS = 1_000L
    }
}
