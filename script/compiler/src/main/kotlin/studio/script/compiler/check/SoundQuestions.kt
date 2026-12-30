package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.script.compiler.bind.OptionBinding
import studio.script.compiler.bind.SoundTargets
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundHour
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import kotlin.math.abs
import kotlin.reflect.KClass

private class Question(
    val pc: Int,
    val about: Recording,
    val asked: InteractionDef,
    val form: Form,
    val ref: SourceRef,
) {
    val rooms get() = form.kind == Target.File::class
}

/** The [kind] of answer a form takes, what one looks [like] beside a note, and the [rule] for a right one. */
private class Form(
    val kind: KClass<out Target>,
    val like: (AssetId) -> String,
    val rule: (Question, Target) -> Unit,
)

/** Every question of an episode that is asked at a bench. */
internal class SoundQuestions(
    private val sound: EpisodeSound,
    private val recordings: List<Recording>,
) {
    private val pack = sound.episode.pack
    private val shown = sound.shown

    fun check() {
        for ((pc, op) in pack.ops.withIndex()) {
            val asked = (op as? Op.Ask)?.let { pack.interactions[it.interaction] }
            if (asked?.tool == TOOL) check(pc, asked)
        }
        for (recording in recordings.filterNot { it.note.value in used }) sound.hint(recording)
    }

    /** What a question is about, and what it offers as another recording. */
    private val used: Set<String> by lazy {
        val offered =
            pack.interactions
                .filter { it.tool == TOOL }
                .flatMap { it.options }
                .flatMap { it.targets }
        val about =
            sound.bindings.choices.values
                .mapNotNull { it.block["reference"] }
        (about + offered.filterIsInstance<Target.File>().map { it.id.value }).toSet()
    }

    private fun check(
        pc: Int,
        asked: InteractionDef,
    ) {
        // Without a binding it stays a question of words, and those need no recording.
        val binding = sound.bindings.choices[sound.episode.sources.refs[pc]] ?: return
        val block = binding.block
        val about = recordings.firstOrNull { it.note.value == block["reference"] }
        if (about == null) {
            val how = "reference = \"...\", the note of a [[bench]]"
            return refuse(block.ref, "Name the recording this question is about: $how")
        }
        val form =
            forms[block["form"]] ?: return refuse(block.ref, "A bench asks for a form: moment, side, clock or rooms")
        val question = Question(pc, about, asked, form, block.ref)
        got(question, about)
        if (asked.options.any { option -> option.targets.all { it is Target.Pick } }) {
            refuse(block.ref, "One option without a target lays the whole list open. Give each option its own")
        }
        val right = asked.options.filter { it.result == ChoiceResult.RIGHT }
        for (answer in right.flatMap { it.targets }) form.rule(question, answer)
        strange(question, binding.options)
        told(question)
    }

    private val forms: Map<String?, Form> =
        mapOf(
            "moment" to Form(Moment::class, { "heard($it, 8.2, 0.5)" }, ::moment),
            "side" to Form(Target.Hotspot::class, { "side($it, left) or side($it, right)" }, ::side),
            "clock" to Form(Target.Time::class, { "time(16.09, 16.09), the minute in which $it begins" }, ::clock),
            "rooms" to Form(Target.File::class, { "recording(...), another note that has a [[bench]]" }, ::rooms),
        )

    /** The phone takes its keys from the first option, right or wrong. One of another kind would give him keys that answer nothing. */
    private fun strange(
        question: Question,
        lines: Map<Int, OptionBinding>,
    ) {
        for ((index, option) in question.asked.options.withIndex()) {
            val named = option.targets.filterNot { it is Target.Pick }
            if (option.result == ChoiceResult.RIGHT || named.isEmpty()) continue
            val ref = lines[index]?.ref ?: question.ref
            if (!named.all(question.form.kind::isInstance)) {
                val how = "In this form it is answered by ${question.form.like(question.about.note)}"
                refuse(ref, "'${option.label}' answers in another way. $how")
            } else if (question.rooms && named.all { shown.late((it as Target.File).id, question.pc) }) {
                refuse(ref, "'${option.label}' has not come by then, so nobody can give this answer")
            }
        }
    }

    /** At a question about rooms a key stands for each of these, and for nothing else. Another form has none. */
    private fun beside(question: Question) =
        recordings.filter { question.rooms && it != question.about && shown.comes(it.note, question.pc) }

    private fun refuse(
        ref: SourceRef,
        message: String,
    ) = sound.refuse(ref, message)

    private fun got(
        question: Question,
        needed: Recording,
    ) {
        if (shown.carried(needed.note, question.pc)) return
        refuse(question.ref, "The player has not surely got '${needed.note}' at this question")
    }

    /** All that he reads at this question: his recording, and beside it the room of each one that he can lay against it. */
    private fun told(question: Question) {
        val about = question.about
        val read =
            about.bench.marks.map { about to it } +
                beside(question).flatMap { one -> one.marks(LayerKind.ROOM).map { one to it } }
        for (label in question.asked.options.map { it.label }) {
            for ((recording, mark) in read.filter { (_, mark) -> mark.text.holds(label) }) {
                val where = if (recording == about) "" else " of '${recording.note}' is read beside this recording and"
                val how = "Write what it sounds like, never what it proves"
                refuse(line(recording, mark), "'${mark.id}'$where says the answer '$label'. $how")
            }
        }
    }

    private fun line(
        recording: Recording,
        mark: SoundMark,
    ) = sound.at("bench[${recording.index}].mark[${recording.row.mark.indexOfFirst { it.id == mark.id }}].id")

    /** The marks that lead a reader to the right option. Words of the whole recording stand there from the start and give it away. */
    private fun leads(
        question: Question,
        marks: List<SoundMark>,
        missing: String,
    ) {
        if (marks.isEmpty()) refuse(question.ref, "$missing, so who hears nothing cannot find this answer")
        for (mark in marks.filter { it.channel == null }) {
            refuse(
                line(question.about, mark),
                "'${mark.id}' answers a question. Give it the layer it is in, or it is read at once",
            )
        }
    }

    private fun wrongForm(question: Question) {
        val example = question.form.like(question.about.note)
        refuse(question.ref, "This form is answered by $example. Give the right option that as its target")
    }

    private fun moment(
        question: Question,
        answer: Target,
    ) {
        val note = question.about.note
        if (answer !is Moment || answer.clip != note) return wrongForm(question)
        if (answer.within < SoundBench.frameAt(ROOM_MS)) {
            refuse(question.ref, "A finger needs half a second on each side of a moment: heard($note, 8.2, 0.5)")
        }
        places(question, answer)
        val window = answer.frame - answer.within..answer.frame + answer.within
        val marks =
            question.about.bench.marks
                .filter { SoundBench.frameAt(it.fromMs) in window }
        leads(question, marks, "No mark begins at ${seconds(answer.frame.toLong() * SoundBench.FRAME_MS)} s")
    }

    /** The phone takes the first option that holds the player's place, so no place may belong to two. */
    private fun places(
        question: Question,
        right: Moment,
    ) {
        val about = question.about
        for (option in question.asked.options) {
            for (place in option.targets.filterIsInstance<Moment>()) {
                if (place.clip != about.note || place.frame * SoundBench.FRAME_MS >= about.bench.lengthMs) {
                    refuse(question.ref, "'${option.label}' names a place outside '${about.note}'")
                } else if (option.result != ChoiceResult.RIGHT &&
                    abs(place.frame - right.frame) <= place.within + right.within
                ) {
                    refuse(question.ref, "'${option.label}' reaches into the place of the right option")
                }
            }
        }
    }

    private fun side(
        question: Question,
        answer: Target,
    ) {
        val note = question.about.note
        val side =
            when ((answer as? Target.Hotspot)?.takeIf { it.asset == note }?.region) {
                SoundTargets.LEFT -> SoundSide.LEFT
                SoundTargets.RIGHT -> SoundSide.RIGHT
                else -> return wrongForm(question)
            }
        val bench = question.about.bench
        leads(question, bench.marks.filter { bench.side(it) == side }, "No mark is on the $side side")
    }

    private fun rooms(
        question: Question,
        answer: Target,
    ) {
        val about = question.about
        val other = recordings.firstOrNull { it != about && it.note == (answer as? Target.File)?.id }
        if (other == null) return wrongForm(question)
        got(question, other)
        val others = (recordings - about - other).map { it.note }
        if (others.none { shown.carried(it, question.pc) || !shown.comes(it) }) {
            refuse(question.ref, "Only the right recording has surely come, so its key is the answer. Send one more")
        }
        for (one in listOf(about, other)) {
            leads(question, one.marks(LayerKind.ROOM), "No mark tells how the room of '${one.note}' sounds")
        }
    }

    /** He lays an hour on a sound by eye or by ear. A hand's breadth beside it the minute must still be the same. */
    private fun clock(
        question: Question,
        answer: Target,
    ) {
        val note = question.about.note
        val time = (answer as? Target.Time)?.takeIf { it.from == it.to }
        if (time == null) return wrongForm(question)
        val begins = time.from.format()
        val marks =
            question.about.bench.marks
                .associateBy { it.id }
        val pairs = sound.hours.mapNotNull { hour -> marks[hour.id]?.let { hour to it } }
        val exact = pairs.filter { (hour, mark) -> hour.at(mark.fromMs) == time }
        if (exact.isEmpty()) {
            return refuse(
                question.ref,
                "No [[hour]] laid on the mark with its id makes '$note' begin at $begins",
            )
        }
        val steady =
            exact.filter { (hour, mark) ->
                hour.at(mark.fromMs - ROOM_MS) == time &&
                    hour.at(mark.toMs + ROOM_MS) == time
            }
        if (steady.isEmpty()) {
            return refuse(
                question.ref,
                "With the hour half a second beside the sound '$note' no longer begins at $begins",
            )
        }
        val known = steady.filter { (hour, _) -> shown.seen(hour.source, words(hour), question.pc) }
        if (known.isEmpty()) {
            val ref = sound.at("hour[${sound.hours.indexOf(steady.first().first)}].source")
            return refuse(ref, "The player has not surely seen the source of this hour in time")
        }
        leads(question, known.map { (_, mark) -> mark }, "")
    }

    private fun words(hour: SoundHour): String {
        val typed =
            sound.bindings.file
                ?.blocks("hour")
                .orEmpty()
        return typed.getOrNull(sound.hours.indexOf(hour))?.get("source").orEmpty()
    }

    private fun SoundHour.at(ms: Long) = SoundClock(this, ms).answer

    private companion object {
        const val TOOL = "bench"

        /** As far as a finger may land beside a sound that it means. */
        const val ROOM_MS = 500L
    }
}
