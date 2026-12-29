package studio.surfaces.leak

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.query.Ledgers
import studio.script.model.story.SharedWords
import studio.script.model.story.sharedWords

/**
 * The sentence that came back, as a strip of paper, and the message of his own that it lies on. He may lay it on every one
 * of them as often as he likes: nothing here counts, compares or remembers which of them fits.
 */
@Stable
internal class LeakState(
    val leak: Ledgers.Leak,
    laid: Int? = null,
) {
    /** The message under the strip. */
    var under: Ledgers.Version? by mutableStateOf(leak.mine.find { it.seq == laid })
        private set

    /** Where both say the same. Empty while the strip lies on nothing, and when they have not a word in common. */
    val same: List<SharedWords> by derivedStateOf {
        under?.let { sharedWords(leak.came.words, it.words) }.orEmpty().sortedBy { it.there.first }
    }

    /** What a screen reader says after the message: the same words, as he wrote them. */
    val both: String get() = same.joinToString(", ") { under?.words.orEmpty().substring(it.there) }

    /** A second touch takes it off again. */
    fun touch(message: Ledgers.Version) {
        if (message == under) lift() else lay(message)
    }

    fun lay(message: Ledgers.Version) {
        if (message in leak.mine) under = message
    }

    fun lift() {
        under = null
    }
}

/** What the strip lay on, for as long as the question waits: he may go and read his chats and find it as he left it. */
internal class LeakDesk {
    private var kept: LeakState? = null

    /** [laid] is what an app that was closed in between remembers. */
    fun open(
        leak: Ledgers.Leak,
        laid: Int?,
    ): LeakState = kept?.takeIf { it.leak == leak } ?: LeakState(leak, laid).also { kept = it }
}
