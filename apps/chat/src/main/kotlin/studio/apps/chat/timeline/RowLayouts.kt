package studio.apps.chat.timeline

private const val EMPTY = 0
private const val INITIAL_CAPACITY = 16
private const val LOAD_FACTOR = 0.75f

internal data class LayoutWindow(
    val width: Int,
    val density: Float,
    val fontScale: Float,
    val styleRevision: Long,
)

internal data class BubbleInput(
    val key: Long,
    val body: String,
    val name: String?,
    val meta: String,
    val style: Int = EMPTY,
)

internal enum class TextRole { BODY, NAME, META }

internal data class TextKey(
    val text: String,
    val role: TextRole,
    val style: Int,
)

internal data class MeasuredText<T>(
    val glyphs: T,
    val bounds: TextBounds,
)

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
    private val rows = BoundedCache<Long, PreparedBubble<T>>(rowCapacity)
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
        for (input in inputs) prepare(input)
    }

    /** The draw/composition path is lookup only, including after a content edit under the same key. */
    fun cached(input: BubbleInput): PreparedBubble<T>? = rows[input.key]?.takeIf { it.input == input }

    fun prepare(input: BubbleInput): PreparedBubble<T> {
        cached(input)?.let { return it }
        val width = BubbleSpec.maxWidth(window.width, window.density)
        val inner = BubbleSpec.contentWidth(width, window.density)
        val body = glyphs(TextKey(input.body, TextRole.BODY, input.style), inner)
        val name = input.name?.let { glyphs(TextKey(it, TextRole.NAME, input.style), inner) }
        val meta = glyphs(TextKey(input.meta, TextRole.META, input.style), inner)
        val layout =
            BubbleSpec.measure(
                body.bounds,
                name?.bounds?.size ?: absent,
                meta.bounds.size,
                width,
                window.density,
            )
        val result = PreparedBubble(input, layout, body.glyphs, name?.glyphs, meta.glyphs)
        rows[input.key] = result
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
