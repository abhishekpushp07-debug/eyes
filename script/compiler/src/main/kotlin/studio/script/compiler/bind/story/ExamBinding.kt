package studio.script.compiler.bind.story

import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import studio.script.model.story.StoryTable
import studio.script.model.story.thing

/** `[[exam]]` and `[[lock]]`, as the writer types them. */
internal val examRows: StoryTable<ExamTable> = StoryTable(ExamTable.TABLE.name, ExamTable.serializer())
internal val lockRows: StoryTable<LockTable> = StoryTable(LockTable.TABLE.name, LockTable.serializer())

/** One episode as the rules of an examination read it: its questions, and whose phone the player holds at each line. */
internal class PhoneStory(
    val episode: LoweredEpisode,
) {
    val ops: List<Op> = episode.pack.ops
    val exams: List<Exam> =
        episode.tables
            .of(examRows)
            ?.value
            ?.exams
            .orEmpty()
    val locks: List<LockDef> =
        episode.tables
            .of(lockRows)
            ?.value
            ?.locks
            .orEmpty()
    val questions: List<Question> =
        ops.withIndex().mapNotNull { (pc, op) ->
            (op as? Op.Ask)?.let { Question(pc, episode.pack.interactions[it.interaction]) }
        }

    /** From line [since] on [phone] lies in the player's hand, and there he is [holder]. */
    class Hand(
        val phone: PhoneId,
        val holder: ContactId?,
        val since: Int,
    )

    class Question(
        val pc: Int,
        val def: InteractionDef,
    ) {
        /** What each right answer makes the player open. */
        val needs: List<Set<Target>> =
            def.options
                .filter { it.result == ChoiceResult.RIGHT }
                .map { option -> option.targets.flatMap { it.things() }.toSet() }
    }

    // All roads into a line carry the same phone, or the compiler refuses the hand-over. So one walk is enough.
    private val hands: List<Hand?> =
        ops.withIndex().runningFold(first()) { hand, (pc, op) -> (op as? Op.Sys)?.event?.hand(pc) ?: hand }

    private val played: Map<SourceRef, Int> =
        ops.indices
            .filter { ops[it] !is Op.Enter }
            .asReversed()
            .associateBy(::ref)

    fun hand(pc: Int): Hand? = hands[pc]

    fun held(phone: PhoneId): List<Hand> = hands.filterNotNull().filter { it.phone == phone }.distinct()

    /** Null: the phone in the player's hand is nobody's business. */
    fun exam(pc: Int): Exam? = hand(pc)?.let { hand -> exams.firstOrNull { it.phone == hand.phone } }

    fun asked(pc: Int): Question? = questions.firstOrNull { it.pc == pc }

    fun ref(pc: Int): SourceRef = episode.sources.refs[pc]

    /** The first instruction that plays this line of the script. */
    fun pc(ref: SourceRef): Int? = played[ref]

    /** Whether every road that reaches [to] has passed [from]. */
    fun always(
        from: Int,
        to: Int,
    ): Boolean =
        from < to &&
            ops.withIndex().none { (pc, op) ->
                op is Op.JumpUnless && from in pc.inc() until op.to && to !in pc.inc() until op.to
            }

    private fun first(): Hand? =
        episode.tables
            .of(PhoneTurns.TABLE)
            ?.value
            ?.let { Hand(it.phone, it.holder, BEFORE) }

    private fun SysEvent.hand(pc: Int): Hand? {
        if (kind != StoryEvents.HANDOVER) return null
        val phone = fields["phone"]?.let { PhoneId.of(it).getOrNull() } ?: return null
        return Hand(phone, fields["holder"]?.let { ContactId.of(it).getOrNull() }, pc)
    }

    companion object {
        /** What was there when the episode began stands before its first line. */
        const val BEFORE = -1
    }
}

internal fun Target.things(): List<Target> = listOfNotNull(thing()).ifEmpty { parts().flatMap { it.things() } }
