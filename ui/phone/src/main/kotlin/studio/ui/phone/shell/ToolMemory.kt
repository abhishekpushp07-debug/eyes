package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.staticCompositionLocalOf
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.TitleId

/**
 * What the player has laid out: for the question that waits, and on every page he opened himself. Back, the settings, the
 * library and another phone in his hand all take the tool off the screen. This stands above them, so he finds everything as
 * he left it, and the activity saves it. A tool or a page does nothing for it but `rememberSaveable`.
 *
 * Compose names what is remembered after every key above it. A key that is an object, above a tool, is therefore a [Steady] one.
 * Whoever forgets that takes the work off every table, and ToolRoadsTest finds it.
 */
@Stable
public class ToolMemory {
    private val left = mutableMapOf<String, Map<String, List<Any?>>>()
    private val shown = mutableMapOf<String, SaveableStateRegistry>()

    /** Once, where the activity draws its whole content. Under a name of its own: the place of a composition changes. */
    @Suppress("UNCHECKED_CAST") // The activity gives back what this very function handed to it.
    @Composable
    public fun SavedWithTheActivity() {
        val activity = LocalSaveableStateRegistry.current
        remember(this, activity) {
            (activity?.consumeRestored(NAME) as? Map<String, Map<String, List<Any?>>>)?.let(left::putAll)
        }
        DisposableEffect(this, activity) {
            val entry = activity?.registerProvider(NAME) { left + shown.mapValues { it.value.performSave().toMap() } }
            onDispose { entry?.unregister() }
        }
    }

    /** He begins this story again, or throws it away. */
    public fun forget(title: TitleId) {
        left.keys.removeAll { it.startsWith("${title.value}/") }
    }

    /**
     * A page under a [name] that only it has in this playback, such as "film:thread:12". Never a bare number: those are the
     * questions. It stays for the whole playback. Of too many the one goes that he has not opened for the longest time.
     */
    @Composable
    public fun Page(
        frame: SessionState,
        name: String,
        page: @Composable () -> Unit,
    ) {
        require(name.toIntOrNull() == null) { "$name is the name of a question" }
        Keep(frame.nameOf(name), { true }, page)
    }

    /** What was laid out for a question that is over goes, as soon as the story asks something else or ends. */
    internal fun keepOpen(frame: SessionState) {
        val title = "${frame.episode.title.value}/"
        val playback = frame.nameOf("")
        // For a moment the story may ask nothing, while a message he keeps is being written down.
        val settled = frame.interaction != null || frame.status == SessionStatus.EPISODE_ENDED
        left.keys.removeAll {
            val over = settled && it.removePrefix(playback).toIntOrNull() != null && !frame.asks(it)
            it.startsWith(title) && (!it.startsWith(playback) || over)
        }
    }

    /** [asked] tells, when the tool goes away, whether what lies there is still worth keeping. */
    @Composable
    internal fun Keep(
        name: String,
        asked: () -> Boolean,
        tool: @Composable () -> Unit,
    ) {
        val phone = LocalSaveableStateRegistry.current
        val table =
            remember(this, name) {
                SaveableStateRegistry(shown[name]?.performSave() ?: left[name]) { phone?.canBeSaved(it) ?: true }
            }
        val waits by rememberUpdatedState(asked)
        CompositionLocalProvider(LocalSaveableStateRegistry provides table, tool)
        // Below the tool, so that this ends first, while everything in the tool can still say how it lies.
        DisposableEffect(table) {
            shown[name] = table
            onDispose {
                if (shown[name] === table) shown.remove(name)
                left.remove(name)
                if (waits()) left[name] = table.performSave().toMap()
                if (left.size > MOST) left.remove(left.keys.first())
            }
        }
    }

    private companion object {
        const val NAME = "studio.tools"
        const val MOST = 32
    }
}

/** The key of one [thing]: another one for each, but with the same name in every process and on every phone. */
@Immutable
public class Steady<T : Any>(
    private val thing: T,
) {
    // Kotlin requires Any? on this inherited method.
    @Suppress("PublicAny")
    override fun equals(other: Any?): Boolean = other is Steady<*> && other.thing === thing

    override fun hashCode(): Int = 0
}

/** The app puts it above everything that takes the phone off the screen. Null: the phone remembers for itself. */
public val LocalToolMemory: ProvidableCompositionLocal<ToolMemory?> = staticCompositionLocalOf { null }

/** One thing of one playback. The name of a question is its number. */
internal fun SessionState.nameOf(thing: Any): String =
    "${episode.title.value}/${episode.season.value}/${episode.episode}/$playback/$thing"

internal fun SessionState.asks(name: String): Boolean =
    listOfNotNull(interaction, window).any { nameOf(it.index) == name }
