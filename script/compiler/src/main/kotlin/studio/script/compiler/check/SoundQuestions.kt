package studio.script.compiler.check

import studio.kernel.Fold
import studio.kernel.SourceRef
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

private class Question(
    val pc: Int,
    val about: Recording,
    val asked: InteractionDef,
    val ref: SourceRef,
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
        val block = sound.bindings.choices[sound.episode.sources.refs[pc]]?.block ?: return
        val about = recordings.firstOrNull { it.note.value == block["reference"] }
        if (about == null) {
            val how = "reference = \"...\", the note of a [[bench]]"
            return refuse(block.ref, "Name the recording this question is about: $how")
        }
        val question = Question(pc, about, asked, block.ref)
        val rule =
            rules[block["form"]] ?: return refuse(block.ref, "A bench asks for a form: moment, side, clock or rooms")
        got(question, about)
        if (asked.options.any { option -> option.targets.all { it is Target.Pick } }) {
            refuse(block.ref, "One option without a target lays the whole list open. Give each option its own")
        }
        val right = asked.options.filter { it.result == ChoiceResult.RIGHT }
        for (answer in right.flatMap { it.targets }) rule(question, answer)
        told(question)
    }

    private val rules: Map<String?, (Question, Target) -> Unit> =
        mapOf("moment" to ::moment, "side" to ::side, "clock" to ::clock, "rooms" to ::rooms)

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

    private fun told(question: Question) {
        for (label in question.asked.options.map { it.label }) {
            val telling =
                question.about.bench.marks
                    .filter { it.text.holds(label) }
            for (mark in telling) {
                val how = "Write what it sounds like, never what it proves"
                refuse(line(question.about, mark), "'${mark.id}' says the answer '$label'. $how")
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

    private fun wrongForm(
        question: Question,
        example: String,
    ) = refuse(question.ref, "This form is answered by $example. Give the right option that as its target")

    private fun moment(
        question: Question,
        answer: Target,
    ) {
        val note = question.about.note
        if (answer !is Moment || answer.clip != note) return wrongForm(question, "heard($note, 8.2, 0.5)")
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
                else -> return wrongForm(question, "side($note, left) or side($note, right)")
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
        if (other == null) return wrongForm(question, "recording(...), another note that has a [[bench]]")
        got(question, other)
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
        if (time == null) return wrongForm(question, "time(16.09, 16.09), the minute in which $note begins")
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

    private fun String.holds(label: String): Boolean {
        val answer = Fold.normalize(label)
        return answer.isNotEmpty() && " $answer " in " ${Fold.normalize(this)} "
    }

    private companion object {
        const val TOOL = "bench"

        /** As far as a finger may land beside a sound that it means. */
        const val ROOM_MS = 500L
    }
}
