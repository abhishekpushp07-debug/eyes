package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.bind.bench
import studio.script.compiler.bind.invalid
import studio.script.compiler.bind.mark
import studio.script.compiler.emit.BenchFiles
import studio.script.compiler.emit.BenchSidecar
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Written
import studio.script.model.story.BenchRow
import studio.script.model.story.BenchRows
import studio.script.model.story.LayerKind
import studio.script.model.story.MarkRow
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundHour
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import kotlin.math.abs

/**
 * What would be unfair about a recording that can be taken apart, to the player who listens and to the one who only reads.
 * Both must be able to find every answer, and neither may be handed it.
 */
internal object SoundRules : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        val files = BenchFiles(input.source.titleDir)
        return input.episodes.flatMap { EpisodeSound(input, it, files).check() }
    }
}

/** One recording: row [index] of the binding, what the tool measured, and the two together. */
internal class Recording(
    val index: Int,
    val row: BenchRow,
    val measured: BenchSidecar,
) {
    val bench: SoundBench = row.bench(measured)
    val note: AssetId = row.note

    fun marks(kind: LayerKind): List<SoundMark> = bench.marks.filter { bench.layer(it)?.kind == kind }
}

/** The recordings of one episode, each for itself. [SoundQuestions] goes on from there. */
internal class EpisodeSound(
    private val input: SeasonInput,
    val episode: LoweredEpisode,
    private val files: BenchFiles,
) {
    private val rows: Written<BenchRows>? = episode.tables.of(BenchRows.TABLE)
    private val problems = mutableListOf<Problem>()
    val bindings get() =
        input.tree.episodes
            .first { it.number == episode.pack.header.episode }
            .bindings.overrides
    val shown = Shown(input, episode)
    val hours: List<SoundHour> = rows?.value?.hour.orEmpty()

    fun check(): List<Problem> {
        val benches = rows?.value?.bench.orEmpty()
        val recordings = benches.mapIndexedNotNull(::whole)
        recordings.forEach(::recording)
        val lost = hours.withIndex().filterNot { (_, hour) -> Shown.looksFor(hour.source) }
        for ((index, hour) in lost) {
            val how = "Name a message, a picture, a pin, a file, a line or a row in which he reads it"
            refuse(at("hour[$index].source"), "The hour '${hour.id}' never appears on the phone. $how")
        }
        // A recording or an hour with a fault of its own is not the fault of a question.
        if (recordings.size == benches.size && lost.isEmpty()) SoundQuestions(this, recordings).check()
        return problems
    }

    private fun whole(
        index: Int,
        row: BenchRow,
    ): Recording? {
        val faults = files.check(row.note)
        problems.addAll(faults)
        return if (faults.isEmpty()) files.sidecar(row.note)?.let { Recording(index, row, it) } else null
    }

    fun at(path: String): SourceRef = checkNotNull(rows).at(path)

    fun refuse(
        ref: SourceRef,
        message: String,
    ) {
        problems.add(invalid(ref, message, ProblemCode.BIND_BENCH_INVALID))
    }

    /** He can still open it from its note, so it is no fault, but the writer may have meant to ask. */
    fun hint(sound: Recording) {
        val said = "No question is about '${sound.note}'. The player opens it only if he pulls the handle of its note"
        val here = at("bench[${sound.index}].note")
        problems.add(Problem(ProblemCode.BIND_BENCH_INVALID, Severity.WARNING, said, here))
    }

    private fun recording(sound: Recording) {
        val note = sound.note
        val here = at("bench[${sound.index}].note")
        if (!shown.comes(note)) {
            refuse(here, "No message of this episode carries '$note'. Give a voice note this name in its [[art]]")
        }
        sound.row.mark.forEachIndexed { index, mark ->
            misplaced(sound, mark)?.let { refuse(at("bench[${sound.index}].mark[$index].id"), it) }
        }
        words(sound, here)
        for (gap in sound.measured.breaks) {
            if (sound.bench.marks.any { abs(it.fromMs - gap) <= NEAR_MS }) continue
            refuse(here, "The hum of '$note' breaks at ${seconds(gap)} s and no mark begins there to say so")
        }
    }

    private fun misplaced(
        sound: Recording,
        mark: MarkRow,
    ): String? {
        val made = mark.mark(sound.measured)
        val end = sound.measured.lengthMs
        return when {
            made == null -> {
                val side = if (mark.side == SoundSide.MIDDLE) "without a side" else "on the ${mark.side} side"
                "'${sound.note}' has no layer ${mark.layer ?: "for a sound"} $side"
            }

            made.toMs > end -> {
                "'${mark.id}' ends at ${mark.to} s, and '${sound.note}' at ${seconds(end)} s"
            }

            swapped(sound, made) -> {
                "'${mark.id}' is written on the ${mark.side} side of '${sound.note}', and there the other one is louder"
            }

            else -> {
                null
            }
        }
    }

    /** He who reads would get one side and he who listens the other, and one of the two could never be right. */
    private fun swapped(
        sound: Recording,
        mark: SoundMark,
    ): Boolean {
        val written = sound.bench.side(mark)
        val other =
            when (written) {
                SoundSide.LEFT -> SoundSide.RIGHT
                SoundSide.RIGHT -> SoundSide.LEFT
                SoundSide.MIDDLE -> return false
            }
        val layer = sound.measured.layers.first { it.kind == sound.bench.layer(mark)?.kind }
        return layer.louder(other, mark) > layer.louder(written, mark)
    }

    /** Somebody who hears nothing must meet every layer in words, but not before he looks for them. */
    private fun words(
        sound: Recording,
        here: SourceRef,
    ) {
        for (kind in sound.measured.layers.map { it.kind }) {
            // The line under which the words stand up moves by 20 ms, so it steps over anything shorter.
            if (sound.marks(kind).any { it.toMs - it.fromMs >= SoundBench.FRAME_MS }) continue
            refuse(
                here,
                if (kind == LayerKind.VOICE) {
                    "No mark says when somebody speaks in '${sound.note}', so all that lies behind the voice is read at once"
                } else {
                    "The layer $kind of '${sound.note}' has no words that could ever become clear. Mark what is heard in it"
                },
            )
        }
    }

    private companion object {
        /** As far as the tool may be off when it measures a break. */
        const val NEAR_MS = 100L
    }
}

private const val SECOND = 1000.0

internal fun seconds(ms: Long): Double = ms / SECOND
