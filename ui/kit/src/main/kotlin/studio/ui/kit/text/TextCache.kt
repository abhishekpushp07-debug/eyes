package studio.ui.kit.text

import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints

private const val CAPACITY = 600
private const val ZERO = 0
private const val LOAD = 0.75f

/** A single screen owns both this cache and its density-specific measurer. */
public class TextCache(
    private val measurer: TextMeasurer,
    private val capacity: Int = CAPACITY,
) {
    init {
        require(capacity > ZERO)
    }

    private val recent = LinkedHashMap<Key, TextLayoutResult>(capacity, LOAD, true)
    public var hits: Int = ZERO
        private set
    public var misses: Int = ZERO
        private set

    public fun layout(
        text: String,
        style: TextStyle,
        maxWidthPx: Int,
    ): TextLayoutResult {
        check(Looper.myLooper() === Looper.getMainLooper()) { "Measure text on the UI thread" }
        require(maxWidthPx >= ZERO)
        val key = Key(text, style, maxWidthPx)
        val cached = recent[key]
        if (cached != null) {
            hits++
            return cached
        }
        val result = measurer.measure(text, style, constraints = Constraints(maxWidth = maxWidthPx), skipCache = true)
        misses++
        if (recent.size == capacity) recent.remove(recent.keys.first())
        recent[key] = result
        return result
    }

    // Equal content in two independently allocated messages should also share a layout.
    // String caches its content hash. Test identity before comparing any characters.
    private data class Key(
        val text: String,
        val style: TextStyle,
        val width: Int,
    ) {
        override fun equals(other: Any?): Boolean =
            other is Key && width == other.width && text.length == other.text.length &&
                (text === other.text || text == other.text) && style == other.style

        override fun hashCode(): Int = text.hashCode() xor style.hashCode() xor width
    }
}

@Composable
public fun rememberTextCache(capacity: Int = CAPACITY): TextCache {
    val measurer = rememberTextMeasurer(cacheSize = ZERO)
    return remember(measurer, LocalDensity.current, LocalLayoutDirection.current, capacity) {
        TextCache(measurer, capacity)
    }
}
