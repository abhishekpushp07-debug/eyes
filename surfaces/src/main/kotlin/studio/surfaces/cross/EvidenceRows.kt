package studio.surfaces.cross

import androidx.compose.runtime.Immutable
import studio.kernel.ThreadId
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target

@Immutable
internal data class EvidenceRow(
    val key: String,
    val target: Target,
    val label: String,
)

/** Reveals append to each thread independently. Never put a message body in a saved list key. */
internal fun List<Pair<Target, String>>.identified(): List<EvidenceRow> {
    val counts = mutableMapOf<ThreadId, Int>()
    return mapNotNull { (source, label) ->
        val id =
            when (source) {
                is Target.Thread -> {
                    "thread:${source.id.value}"
                }

                is Target.Message -> {
                    val n = counts.getOrDefault(source.thread, NONE).inc()
                    counts[source.thread] = n
                    "message:${source.thread.value}:$n"
                }

                is Target.Pin -> {
                    "pin:${source.id.value}"
                }

                is Target.File -> {
                    "file:${source.id.value}"
                }

                is Target.Line -> {
                    "line:${source.file.value}:${source.number}"
                }

                is LogRowTarget -> {
                    "row:${source.file.value}:${source.number}"
                }

                else -> {
                    return@mapNotNull null
                }
            }
        EvidenceRow(id, source, label)
    }.distinctBy(EvidenceRow::key)
}

private const val NONE = 0
