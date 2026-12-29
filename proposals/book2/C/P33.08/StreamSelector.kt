package studio.engine.session

import java.util.Collections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect

/** Engine-only access to verified source items. Evidence indices are zero-based within the item's beats. */
internal data class StreamSource(
    val beats: List<String>,
    val title: String? = null,
    val account: String? = null,
    val count: IndexedValue<Long>? = null,
    val reaction: IndexedValue<String>? = null
)

/** One entry per revealed op, in reveal order. Times come from the session, including after a restore. */
internal data class StreamReveal<T : Any>(val item: Int, val visibleBeats: Int, val at: T)
internal data class StreamPrefix<T : Any>(val items: List<StreamReveal<T>>, val implicitEnd: T? = null)

internal sealed interface StreamProjection<out T> {
    data object None : StreamProjection<Nothing>
    data class Live<T>(
        val id: String,
        val app: AppId,
        val title: String,
        val account: String,
        val since: T,
        val viewers: Long? = null,
        val caption: List<String> = emptyList(),
        val reactions: String? = null,
        val effect: StreamEffect? = null
    ) : StreamProjection<T>
    data class Ended<T>(val id: String, val at: T) : StreamProjection<T>
}

/** A projection of one stream's active prefix. No retained reveal cursor, timer or presentation state. */
internal class StreamSelector(private val stream: StreamDef, private val source: (Int) -> StreamSource) {
    private val cues = stream.cues.groupBy { it.item }

    fun <T : Any> states(prefixes: Flow<StreamPrefix<T>>): Flow<StreamProjection<T>> =
        prefixes.map { project(it) }.distinctUntilChanged()

    fun <T : Any> project(prefix: StreamPrefix<T>): StreamProjection<T> {
        var live: StreamProjection.Live<T>? = null
        for (step in prefix.items) {
            val bound = cues[step.item] ?: continue
            if (live == null && bound.first().kind != Open) continue
            val item = source(step.item)
            val shown = step.visibleBeats
            if (shown !in 0..item.beats.size) return StreamProjection.None
            if (shown == 0 && item.beats.isNotEmpty()) continue
            for (cue in bound) {
                live = when (cue.kind) {
                    Open -> StreamProjection.Live(
                        stream.id, stream.app,
                        item.title ?: return StreamProjection.None,
                        item.account ?: return StreamProjection.None,
                        step.at
                    )
                    Caption -> live?.copy(
                        caption = Collections.unmodifiableList(item.beats.take(shown)),
                        reactions = null
                    )
                    Count -> item.count?.takeIf { it.index in 0 until shown }?.let {
                        live?.copy(viewers = it.value)
                    } ?: live
                    Reaction -> item.reaction?.takeIf { it.index in 0 until shown }?.let {
                        live?.copy(reactions = it.value)
                    } ?: live
                    Effect -> live?.copy(effect = cue.effect)
                    End -> if (shown == item.beats.size) return StreamProjection.Ended(stream.id, step.at) else live
                }
            }
        }
        if (live != null && prefix.implicitEnd != null) return StreamProjection.Ended(stream.id, prefix.implicitEnd)
        return live ?: StreamProjection.None
    }
}
