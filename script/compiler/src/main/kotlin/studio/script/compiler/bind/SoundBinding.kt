package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.script.compiler.check.MadeTables
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.TableMaker
import studio.script.compiler.emit.BenchFiles
import studio.script.compiler.emit.BenchSidecar
import studio.script.model.ir.Moment
import studio.script.model.ir.Target
import studio.script.model.story.BenchRow
import studio.script.model.story.BenchRows
import studio.script.model.story.MarkRow
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import kotlin.math.roundToLong

internal fun BenchRow.bench(measured: BenchSidecar): SoundBench =
    measured.bench(
        note,
        mark.mapNotNull {
            it.mark(measured)
        },
    )

/** Null when the recording has no such layer, or when the layer has sides and the row names none, or the reverse. */
internal fun MarkRow.mark(measured: BenchSidecar): SoundMark? {
    val fromMs = (from * SECOND).roundToLong()
    val toMs = (to * SECOND).roundToLong()
    if (layer == null) return SoundMark(id, fromMs, toMs, text).takeIf { side == SoundSide.MIDDLE }
    val own = measured.layers.firstOrNull { it.kind == layer } ?: return null
    if ((own.left == own.right) != (side == SoundSide.MIDDLE)) return null
    return SoundMark(id, fromMs, toMs, text, if (side == SoundSide.RIGHT) own.right else own.left)
}

private const val SECOND = 1000

/** Puts what was written and what was measured into the table the phone reads. `SoundRules` says what is wrong with either. */
internal object SoundMaker : TableMaker {
    override fun make(
        input: SeasonInput,
        into: MadeTables,
    ) {
        val files = BenchFiles(input.source.titleDir)
        for (episode in input.episodes) {
            val rows = episode.tables.of(BenchRows.TABLE)?.value ?: continue
            val benches = rows.bench.mapNotNull { row -> files.sidecar(row.note)?.let { row.bench(it) } }
            into.put(episode.pack.header.episode, SoundTable.TABLE, SoundTable(benches, rows.hour))
        }
    }
}

/** The answers of a bench. Each names the voice note, never the file behind it. */
internal object SoundTargets {
    /** `heard(attic, 8.2)`: a place in it, in seconds. A third number says how far beside it a finger may land. */
    fun heard(call: TargetCall): Target? {
        if (call.parts.size !in PAIR..PAIR.inc()) return null
        val (note, at, room) = call.parts + HALF_A_SECOND
        if (!call.knows(note)) return null
        return Moment(AssetId(note), at.frame() ?: return null, room.frame() ?: return null)
    }

    /** `side(attic, left)`: the voice that comes from there. */
    fun side(call: TargetCall): Target? {
        val (note, side) = call.parts.takeIf { it.size == PAIR } ?: return null
        return if (call.knows(note) && side in SIDES) Target.Hotspot(AssetId(note), side) else null
    }

    /** `recording(attic)`: another recording, for a question about one of them. */
    fun recording(call: TargetCall): Target? = if (call.knows(call.arg)) Target.File(AssetId(call.arg)) else null

    private fun TargetCall.knows(note: String) = scope.file.blocks("bench").any { it["note"] == note }

    /** Seconds, as `soundprint.py` prints them. */
    private fun String.frame(): Int? =
        takeIf(SECONDS::matches)?.let { SoundBench.frameAt((it.toDouble() * SECOND).roundToLong()) }

    private val SECONDS = Regex("""\d{1,3}(\.\d+)?""")
    private const val HALF_A_SECOND = "0.5"
    private const val PAIR = 2
    const val LEFT = "left"
    const val RIGHT = "right"
    private val SIDES = setOf(LEFT, RIGHT)
}
