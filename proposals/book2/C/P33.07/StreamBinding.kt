package studio.script.compiler.bind

import studio.script.model.AppId
import studio.script.model.STREAM_APP_KIND
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.script.model.ir.StreamEffect

/** Projection of resolved ops. The app on a notice comes from its event, independently of the binding. */
sealed interface StreamItem {
    val beats: List<String>
    data class Notice(val app: AppId, val text: String) : StreamItem {
        override val beats = listOf(text)
    }
    data class Narration(override val beats: List<String>) : StreamItem
    data class Other(override val beats: List<String>) : StreamItem
}

data class Stated<T>(val beat: Int, val value: T)

/** Evidence for the compiler report. No viewer or reaction values are stored in the pack. */
class StreamWords(viewers: String, chat: String) {
    init {
        require(viewers.isNotBlank() && chat.isNotBlank())
    }

    private val number = Regex(
        // Start at a field boundary. Never reinterpret an unsupported number's tail as a smaller count.
        """(?:^|(?<=[\p{Ps}"])|(?<![\h\p{N}\p{Sm}\p{Pd}/,.])\h++)""" +
            """([0-9]{1,3}(?:,[0-9]{3})++|[0-9]++)\h+""" +
            Regex.escape(viewers) + """(?![\p{L}\p{M}\p{N}_])"""
    )
    private val quoted = Regex(
        """(?<![\p{L}\p{M}\p{N}_])""" + Regex.escape(chat) + """\h*:?\h*"([^"]+)""" + '"'
    )
    private val symbols = Regex("""\p{S}[\p{S}\uFE0E\uFE0F]*(?:(?:\h++|\u200D)\p{S}[\p{S}\uFE0E\uFE0F]*+)*+""")

    fun count(item: StreamItem): Stated<Long>? = item.findOne(number) {
        requireNotNull(it.replace(",", "").toLongOrNull()) { "Viewer count exceeds the supported range" }
    }

    fun reaction(item: StreamItem): Stated<String>? = item.findOne(quoted) { it.takeIf(symbols::matches) }

    private fun <T : Any> StreamItem.findOne(pattern: Regex, read: (String) -> T?): Stated<T>? {
        var found: Stated<T>? = null
        for ((index, beat) in beats.withIndex()) {
            for (match in pattern.findAll(beat)) {
                val value = read(match.groupValues[1]) ?: continue
                require(found == null) { "More than one statement for one stream cue" }
                found = Stated(index, value)
            }
        }
        return found
    }
}

/** Anchors have already resolved uniquely to episode op indices. Effects retain binding order. */
fun bindStream(
    id: String,
    app: AppId,
    appKind: String,
    items: List<StreamItem>,
    words: StreamWords,
    open: Int,
    captions: Set<Int>,
    effects: Map<Int, List<StreamEffect>>,
    end: Int? = null
): Result<StreamDef> = try {
    require(appKind == STREAM_APP_KIND && (items.getOrNull(open) as? StreamItem.Notice)?.app == app) {
        "Opening anchor must name a notice on the carrying stream app"
    }
    val anchors = (captions + effects.keys + open + listOfNotNull(end)).sorted()
    require(anchors.all { it in items.indices }) { "VERIFY_STREAM_ITEM" }
    for (index in captions) require(items[index] is StreamItem.Narration) { "BIND_STREAM_CAPTION_KIND" }
    require(anchors.first() == open) { "The first cue must open the stream" }
    val cues = buildList {
        for (index in anchors) {
            val item = items[index]
            if (index == open) add(StreamCue(index, Open))
            if (index in captions) add(StreamCue(index, Caption))
            if (words.count(item) != null) add(StreamCue(index, Count))
            if (words.reaction(item) != null) add(StreamCue(index, Reaction))
            for (effect in effects[index].orEmpty()) add(StreamCue(index, Effect, effect))
            if (index == end) add(StreamCue(index, End))
        }
    }
    Result.success(StreamDef(id, app, cues))
} catch (invalid: IllegalArgumentException) {
    Result.failure(invalid)
}

data class StreamStep<T>(val item: Int, val at: T?, val inScene: Boolean = false, val away: Boolean = false)
data class WindowEntry<T>(val step: StreamStep<T>, val cues: List<StreamCue>)
enum class StreamClose { Explicit, Away, Episode }
data class StreamReport<T>(val window: List<WindowEntry<T>>, val close: StreamClose, val at: StreamStep<T>?)

/** Trace a complete path in reveal order. Preserve its timestamps and leave untimed positions untimed. */
fun <T> StreamDef.report(path: List<StreamStep<T>>): StreamReport<T>? {
    val byItem = cues.groupBy { it.item }
    val start = path.indexOfFirst { it.item == cues.first().item }
    if (start < 0) return null
    val end = cues.firstOrNull { it.kind == End }?.item
    val explicit = end != null && (start..path.lastIndex).any { path[it].item == end }
    val window = mutableListOf<WindowEntry<T>>()
    for (index in start..path.lastIndex) {
        val step = path[index]
        if (!explicit && index > start && step.away) return StreamReport(window, StreamClose.Away, step)
        val bound = byItem[step.item].orEmpty()
        val visible = if (step.inScene && bound.any { it.kind == Caption }) {
            bound.filter { it.kind == Effect || it.kind == End }
        } else bound
        if (visible.isNotEmpty()) window.add(WindowEntry(step, visible))
        if (step.item == end) return StreamReport(window, StreamClose.Explicit, step)
    }
    return StreamReport(window, StreamClose.Episode, null)
}
