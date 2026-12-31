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
import studio.engine.session.TitleSession
import studio.kernel.TitleId
import java.lang.ref.WeakReference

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
    private var seen: Pair<WeakReference<TitleSession>, Long>? = null

    /** Once, where the activity draws its whole content. Under a name of its own: the place of a composition changes. */
    @Composable
    public fun SavedWithTheActivity() {
        val activity = LocalSaveableStateRegistry.current
        remember(this, activity) {
            // An older build of the app may have written it, and it is read at every start. What has another shape is laid aside.
            val order = (activity?.consumeRestored(ORDER) as? List<*>).orEmpty()
            val tables = (activity?.consumeRestored(NAME) as? Map<*, *>).orEmpty()
            for (name in tables.keys.filterIsInstance<String>().sortedBy { order.indexOf(it) }) {
                written(tables[name])?.let { left[name] = it }
            }
        }
        DisposableEffect(this, activity) {
            val entries =
                listOfNotNull(
                    activity?.registerProvider(NAME, ::all),
                    // A map comes back from the phone in no order, and of too many pages the oldest goes.
                    activity?.registerProvider(ORDER) { ArrayList(all().keys) },
                )
            onDispose { for (entry in entries) entry.unregister() }
        }
    }

    /** What lay on one table, thing by thing. Null when it is no table at all. */
    private fun written(table: Any?): Map<String, List<Any?>>? =
        (table as? Map<*, *>)
            ?.mapNotNull { (name, things) -> (things as? List<*>)?.let { (name as? String)?.to(it) } }
            ?.toMap()

    /** A page on which nothing lies is not written down. */
    private fun all() = (left + shown.mapValues { it.value.performSave().toMap() }).filterValues { it.isNotEmpty() }

    /** He begins this story again, or throws it away. A tool that is still on the screen then has nothing to leave behind. */
    public fun forget(title: TitleId) {
        for (names in listOf(left.keys, shown.keys)) names.removeAll { it.startsWith("${title.value}/") }
    }

    /**
     * A page under a [name] that only it has in this playback, such as "film:thread:12". Never a bare number: those are the
     * questions. It stays for the whole evening. Of too many pages the one goes that he has not opened for the longest time.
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

    /**
     * Follows the story of one [sitting]. If it begins again there, nothing lies on its tables. The count of its beginnings is
     * worth nothing in another sitting, for each counts from nought.
     */
    internal fun follow(
        sitting: TitleSession,
        frame: SessionState,
    ) {
        val again = seen?.let { (last, playback) -> last.get() === sitting && playback != frame.playback }
        if (again == true) forget(frame.episode.title)
        seen = WeakReference(sitting) to frame.playback
        val title = "${frame.episode.title.value}/"
        val evening = frame.nameOf("")
        left.keys.removeAll { it.startsWith(title) && (!it.startsWith(evening) || frame.isOver(it)) }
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
                if (!shown.remove(name, table)) return@onDispose
                left.remove(name)
                if (waits()) left[name] = table.performSave().toMap()
                val pages = left.keys.filterNot(::isQuestion)
                if (pages.size > MOST) left.remove(pages.first())
            }
        }
    }

    private companion object {
        const val NAME = "studio.tools"
        const val ORDER = "studio.tools.order"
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

/**
 * One thing of one evening, under the same name in every sitting. The name of a question is its number. An old evening that is
 * played beside the first save (`Loader.Slot.Replay`, which no app opens today) needs a name of its own here, or it clears that table.
 */
internal fun SessionState.nameOf(thing: Any): String =
    "${episode.title.value}/${episode.season.value}/${episode.episode}/$thing"

private fun isQuestion(name: String): Boolean = name.substringAfterLast('/').toIntOrNull() != null

/**
 * Whether the story will never ask this again: it asks something else, or it has ended. While it asks nothing, he may be hearing
 * that he was wrong and may try again.
 */
internal fun SessionState.isOver(name: String): Boolean {
    if (!isQuestion(name)) return false
    val asked = listOfNotNull(interaction, window).any { nameOf(it.index) == name }
    return !asked && (interaction != null || status == SessionStatus.EPISODE_ENDED)
}
