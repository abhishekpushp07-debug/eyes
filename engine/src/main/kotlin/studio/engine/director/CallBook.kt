package studio.engine.director

import kotlinx.serialization.json.JsonPrimitive
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ContactKind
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

/**
 * Where a call with this person is. Who was never spoken to on the phone has a line as well, so that it can ring.
 * The same person may have a line on two phones. Only the one [here] is meant.
 */
internal fun Cast.lineTo(
    contact: ContactId,
    here: (ThreadId) -> Boolean = { true },
): Ctx {
    val line = threads.firstOrNull { it.kind == ThreadKind.CALL && it.members.singleOrNull() == contact && here(it.id) }
    return OpContext.InThread(line?.id ?: ThreadId("call-${contact.value}"))
}

/** Who is at the other end of each line, on whatever phone it is. */
internal fun Cast.lines(): Map<Ctx, ContactId> =
    contacts.associate { lineTo(it.id) to it.id } +
        threads
            .filter { it.kind == ThreadKind.CALL }
            .mapNotNull { line -> line.members.singleOrNull()?.let { OpContext.InThread(line.id) to it } }

/** The length of a call that has nothing else. A note instead says why there were no words. */
internal fun SysEvent.lengthAlone(): Int? =
    takeIf { kind == CallScript.ENDED && "note" !in fields }?.let(CallScript::seconds)

/** What the pack knows about its calls before anybody rings. Read once, asked at every item. */
internal class CallBook(
    private val cast: Cast,
    private val pack: EpisodePack,
    val speech: SpeechProfile,
    /** Whether a conversation lies on the phone in hand. */
    private val here: (ThreadId) -> Boolean = { true },
) {
    private class Road(
        val speechMs: Long,
        val seconds: Int,
    )

    val me: ContactId = cast.contacts.first { it.kind == ContactKind.ME }.id
    private val ops = pack.ops
    private val scripts = CallScript.of(cast, pack)
    private val lines: Map<Ctx, ContactId> = cast.lines()
    private val hands: Map<Int, ContactId> =
        buildMap {
            for ((pc, op) in ops.withIndex()) {
                val event = (op as? Op.Sys)?.event?.takeIf { it.kind == CALL_DIALING } ?: continue
                val hand = pack.direction["stage.$pc"]?.get("hand") as? JsonPrimitive
                if (hand?.content == "call") cast.eventContact(event)?.let { put(pc, it) }
            }
        }
    private val oldChats =
        cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .mapTo(mutableSetOf<Ctx>()) { OpContext.InThread(it.id) }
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
    val speaks: Boolean =
        scripts.isNotEmpty() || hands.isNotEmpty() ||
            ops.withIndex().any { (pc, op) -> pc !in history && (op as? Op.Sys)?.event?.kind == CALL_INCOMING }

    init {
        if (scripts.isNotEmpty()) for (pc in ops.indices.reversed()) ahead[pc] = road(pc)
    }

    /** A call in an old chat is over. Nothing rings because somebody reads about it. */
    fun isOld(context: Ctx?): Boolean = context in oldChats

    fun onTheLine(context: Ctx?): ContactId? = lines[context]

    fun lineTo(contact: ContactId): Ctx = cast.lineTo(contact, here)

    /** The line that this instruction dials only when he presses the button himself. */
    fun byHand(pc: Int?): Ctx? = hands[pc]?.let(::lineTo)

    fun speechMs(pc: Int): Long = (ops[pc] as? Op.Say)?.let { speechMs(it.body) } ?: ZERO_MS

    fun speechMs(body: Body): Long = (body as? Body.Text)?.let { speech.durationMs(it.text) } ?: ZERO_MS

    /** The words that this ring leads to. Null when nobody picks up, or when only the length is told. */
    fun after(
        ring: Int,
        with: ContactId?,
    ): CallScript? = first(ring) { pc -> scripts.firstOrNull { it.opensAt == pc && it.call.with == with } }

    /** Whether this ring is a call of which only the length is told. */
    fun lasts(
        ring: Int,
        with: ContactId,
    ): Boolean {
        val next = first(ring) { pc -> (ops[pc] as? Op.Sys)?.event?.takeIf { it.kind in CALL_EVENTS } }
        return next?.lengthAlone() != null && cast.eventContact(next) == with
    }

    /** The first find on any road behind [pc]. The next event of a call is the end of the search. */
    private fun <T : Any> first(
        pc: Int,
        find: (Int) -> T?,
    ): T? {
        val seen = mutableSetOf<Int>()
        val open = ArrayDeque(roads(pc))
        while (open.isNotEmpty()) {
            val next = open.removeFirst()
            if (next !in ops.indices || !seen.add(next)) continue
            find(next)?.let { return it }
            if ((ops[next] as? Op.Sys)?.event?.kind !in CALL_EVENTS) open += roads(next)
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
