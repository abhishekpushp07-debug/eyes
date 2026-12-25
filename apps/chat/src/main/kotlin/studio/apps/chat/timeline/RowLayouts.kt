package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import kotlin.math.roundToInt

private const val EMPTY = 0
private const val INITIAL_CAPACITY = 16
private const val LOAD_FACTOR = 0.75f
internal const val META_CLOCK_DP = 12
private const val META_CLOCK_GAP_DP = 2
private const val CENTER_DIVISOR = 2

internal object TickBounds {
    const val WIDTH_DP = 18
    const val HEIGHT_DP = 12
    private const val GAP_DP = 3

    fun reserve(density: Float): PixelSize =
        PixelSize(
            (WIDTH_DP * density).roundToInt() + (GAP_DP * density).roundToInt(),
            (HEIGHT_DP * density).roundToInt(),
        )
}

internal data class LayoutWindow(
    val width: Int,
    val density: Float,
    val fontScale: Float,
    val styleRevision: Long,
)

@Immutable
@Suppress("LongParameterList") // Preserve distinct message text, style and delivery metadata.
internal data class BubbleInput(
    val key: Long,
    val body: String,
    val name: String?,
    val meta: String,
    val style: Int = EMPTY,
    val delayed: Boolean = false,
)

internal enum class TextRole { BODY, NAME, META }

internal data class TextKey(
    val text: String,
    val role: TextRole,
    val style: Int,
    val ticks: Boolean = false,
    val clock: Boolean = false,
)

internal data class MeasuredText<T>(
    val glyphs: T,
    val bounds: TextBounds,
)

/** The measured text is a fixed result for this layout window, replaced on density or font changes. */
@Stable
internal data class PreparedBubble<T>(
    val input: BubbleInput,
    val layout: BubbleLayout,
    val body: T,
    val name: T?,
    val meta: T,
)

internal class BoundedCache<K, V>(
    private val limit: Int,
) : LinkedHashMap<K, V>(INITIAL_CAPACITY, LOAD_FACTOR, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>): Boolean = size > limit
}

/** Single-owner cache scoped to one open conversation. Glyphs never migrate across a window revision. */
internal class RowLayouts<T : Any>(
    initial: LayoutWindow,
    rowCapacity: Int,
    textCapacity: Int,
    private val measure: (TextKey, Int, LayoutWindow) -> MeasuredText<T>,
) {
    private data class Entry<T>(
        val row: PreparedBubble<T>,
        val ticks: Boolean,
    )

    private val rows = BoundedCache<Long, Entry<T>>(rowCapacity)
    private val text = BoundedCache<TextKey, MeasuredText<T>>(textCapacity)
    private var window = initial
    private val absent = PixelSize(EMPTY, EMPTY)
    var textMisses: Int = EMPTY
        private set
    var textHits: Int = EMPTY
        private set
    val retainedRows: Int get() = rows.size
    val retainedTexts: Int get() = text.size

    fun resize(next: LayoutWindow) {
        if (next == window) return
        window = next
        text.clear()
        rows.clear()
    }

    /** Open transition and lazy prefetch pass in only the rows of their bounded window. */
    fun prefetch(inputs: Iterable<BubbleInput>) {
        for (input in inputs) {
            // A generic window warmup must not evict a matching row already prepared with tick space.
            if (rows[input.key]?.row?.input != input) prepare(input)
        }
    }

    /** Select tick space independently for each outgoing row in a mixed window. */
    fun prefetch(
        inputs: Iterable<BubbleInput>,
        ticks: (BubbleInput) -> Boolean,
    ) {
        for (input in inputs) prepare(input, ticks(input))
    }

    /** The draw/composition path is lookup only, including after a content edit under the same key. */
    fun cached(input: BubbleInput): PreparedBubble<T>? = cached(input, ticks = false)

    fun cached(
        input: BubbleInput,
        ticks: Boolean,
    ): PreparedBubble<T>? = rows[input.key]?.takeIf { it.ticks == ticks && it.row.input == input }?.row

    fun prepare(input: BubbleInput): PreparedBubble<T> = prepare(input, ticks = false)

    /** Tick space changes the stamp width but never the author's text style or the row key. */
    fun prepare(
        input: BubbleInput,
        ticks: Boolean,
    ): PreparedBubble<T> {
        cached(input, ticks)?.let { return it }
        val width = BubbleSpec.maxWidth(window.width, window.density)
        val inner = BubbleSpec.contentWidth(width, window.density)
        val body = glyphs(TextKey(input.body, TextRole.BODY, input.style), inner)
        val name = input.name?.let { glyphs(TextKey(it, TextRole.NAME, input.style), inner) }
        val tick = if (ticks) TickBounds.reserve(window.density) else absent
        val available = (inner - tick.width).coerceAtLeast(EMPTY)
        val iconWidth =
            if (input.delayed) ((META_CLOCK_DP + META_CLOCK_GAP_DP) * window.density).roundToInt() else EMPTY
        val clock = iconWidth > EMPTY && iconWidth < available
        val leading = if (clock) iconWidth else EMPTY
        val icon = if (clock) (META_CLOCK_DP * window.density).roundToInt() else EMPTY
        val meta = glyphs(TextKey(input.meta, TextRole.META, input.style, ticks, clock), available - leading)
        val stamp = meta.bounds.size
        val height = maxOf(stamp.height, tick.height, icon)
        val measured =
            BubbleSpec.measure(
                body.bounds,
                name?.bounds?.size ?: absent,
                PixelSize(leading + stamp.width + tick.width, height),
                width,
                window.density,
            )
        val layout =
            if (clock) {
                val origin = measured.meta
                measured.copy(
                    meta = origin.copy(x = origin.x + leading),
                    clock = origin.copy(y = origin.y + (height - icon) / CENTER_DIVISOR),
                )
            } else {
                measured
            }
        val result = PreparedBubble(input, layout, body.glyphs, name?.glyphs, meta.glyphs)
        rows[input.key] = Entry(result, ticks)
        return result
    }

    private fun glyphs(
        key: TextKey,
        innerWidth: Int,
    ): MeasuredText<T> {
        val ready = text[key]
        if (ready != null) {
            textHits++
            return ready
        }
        textMisses++
        return measure(key, innerWidth, window).also { text[key] = it }
    }
}
