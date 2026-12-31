package studio.engine.session

import java.util.Collections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.Op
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
internal data class StreamReveal<T : Any>(val item: Int, val visibleBeats: Int, val at: T, val inScene: Boolean = false)
internal data class StreamPrefix<T : Any>(
    val items: List<StreamReveal<T>>,
    val implicitEnd: T? = null,
    val awayItem: Int? = null
)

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
internal class StreamSelector(
    val stream: StreamDef,
    private val boundOps: List<Op>?,
    private val source: (Int) -> StreamSource,
) {
    constructor(stream: StreamDef, source: (Int) -> StreamSource) : this(stream, null, source)

    fun boundTo(ops: List<Op>): Boolean = boundOps === ops

    private val cues = stream.cues.groupBy { it.item }

    fun <T : Any> states(prefixes: Flow<StreamPrefix<T>>): Flow<StreamProjection<T>> =
        prefixes.map { project(it) }.distinctUntilChanged()

    fun <T : Any> project(prefix: StreamPrefix<T>): StreamProjection<T> {
        var live: StreamProjection.Live<T>? = null
        for (step in prefix.items) {
            // A path without a reachable end closes before the away scene, even on a grouped tick.
            if (step.item == prefix.awayItem) {
                return if (live == null) StreamProjection.None else StreamProjection.Ended(stream.id, step.at)
            }
            val bound = cues[step.item] ?: continue
            if (live == null && bound.first().kind != Open) continue
            val item = source(step.item)
            val shown = step.visibleBeats
            if (shown !in 0..item.beats.size) return StreamProjection.None
            if (shown == 0 && item.beats.isNotEmpty()) continue
            // Scene-hosted narration keeps its stage effects and end, never duplicate words or their evidence.
            val sceneCaption = step.inScene && bound.any { it.kind == Caption }
            if (sceneCaption) live = live?.copy(caption = emptyList(), reactions = null)
            for (cue in bound) {
                if (sceneCaption && cue.kind != Effect && cue.kind != End) continue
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
                    Count -> {
                        val count = item.count ?: return StreamProjection.None
                        if (count.index !in item.beats.indices || count.value < 0) return StreamProjection.None
                        if (count.index < shown) live?.copy(viewers = count.value) else live
                    }
                    Reaction -> {
                        val reaction = item.reaction ?: return StreamProjection.None
                        if (reaction.index !in item.beats.indices || reaction.value.isBlank()) return StreamProjection.None
                        if (reaction.index < shown) live?.copy(reactions = reaction.value) else live
                    }
                    Effect -> live?.copy(effect = cue.effect)
                    End -> if (shown == item.beats.size) return StreamProjection.Ended(stream.id, step.at) else live
                }
            }
        }
        if (live != null && prefix.implicitEnd != null) return StreamProjection.Ended(stream.id, prefix.implicitEnd)
        return live ?: StreamProjection.None
    }
}
