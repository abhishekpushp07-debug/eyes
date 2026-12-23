package studio.apps.chat.timeline

import studio.kernel.EmojiTable
import studio.kernel.Graphemes
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

internal data class EmojiStyle(
    val sizeSp: Float,
    val lineHeightSp: Float,
    val drawBackground: Boolean,
)

/** Start the injected downloadable-font loader once, on the first message that could use it. */
internal class Emoji(
    private val worker: Executor,
    private val load: () -> Unit,
) {
    private val started = AtomicBoolean()

    fun style(
        text: String,
        normal: EmojiStyle,
    ): EmojiStyle = enlarged(text) ?: normal

    fun enlarged(text: String): EmojiStyle? {
        if (!started.get() && containsCandidate(text) && started.compareAndSet(false, true)) {
            try {
                worker.execute(::loadIfSupported)
            } catch (_: RejectedExecutionException) {
                // A closed worker means this host has already gone away.
                started.set(false)
            }
        }
        return if (Graphemes.isEmojiOnly(text)) large else null
    }

    private fun loadIfSupported() {
        try {
            load()
        } catch (_: SecurityException) {
            // No permission to query a font provider. The platform renderer remains usable.
            return
        }
    }

    private fun containsCandidate(text: String): Boolean {
        var index = START
        while (index < text.length) {
            val point = text.codePointAt(index)
            if (point == KEY_CAP || (point > ASCII && EmojiTable.unicodeVersion(point) != null)) return true
            index += Character.charCount(point)
        }
        return false
    }

    private companion object {
        const val START = 0
        const val KEY_CAP = 0x20E3
        const val ASCII = 0x7F
        const val LARGE_SP = 34f
        val large = EmojiStyle(LARGE_SP, LARGE_SP, false)
    }
}
