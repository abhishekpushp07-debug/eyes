package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.shell.ToolMemory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Android gives what the app has saved to a newer app too. What an older build wrote there may have another shape. What makes no
 * sense is laid aside and the phone opens (law 8), or he would come back into the same crash at every start.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Strange things that mean nothing.
internal class WrittenToolMemoryTest {
    private val whole: Map<String, List<Any?>> = left(null).second

    @Test
    fun whatHeLaidOutIsFoundAgain() = assertEquals(MARKS, left(whole).first)

    @Test
    fun whateverAnOlderBuildWroteThePhoneOpens() {
        val crashes =
            whole.keys.flatMap { name ->
                broken(whole.getValue(name).single()).mapNotNull { strange ->
                    runCatching {
                        left(
                            whole + (name to listOf(strange)),
                        )
                    }.exceptionOrNull()?.let { "$name=$strange: $it" }
                }
            }
        assertTrue(whole.size == PLACES, "${whole.keys}")
        assertEquals("", crashes.joinToString("\n"))
    }

    /** One table that cannot be read takes no other with it. */
    @Test
    fun whatCanStillBeReadIsKept() {
        val tables = whole.getValue(TOOLS).single() as Map<*, *>
        val beside = tables + ("title/s1/1/8" to "x") + ("title/s1/1/9" to mapOf("a" to 7)) + (null to 1)
        assertEquals(MARKS, left(whole + (TOOLS to listOf(beside))).first)
        assertEquals(MARKS, left(whole - ORDER).first)
    }

    /** A phone that begins with [before] draws the tool, he marks something, and the phone is saved: what he found, and what is saved. */
    private fun left(before: Map<String, List<Any?>>?): Pair<Int, Map<String, List<Any?>>> {
        val activity = SaveableStateRegistry(before) { true }
        val memory = ToolMemory()
        var found = NONE
        var saved = emptyMap<String, List<Any?>>()
        withShell({
            CompositionLocalProvider(LocalSaveableStateRegistry provides activity) {
                memory.SavedWithTheActivity()
                memory.Keep("title/s1/1/7", { true }) {
                    var marks by rememberSaveable { mutableIntStateOf(NONE) }
                    if (found == NONE) found = marks
                    marks = MARKS
                }
            }
        }) { view ->
            view.settleShell()
            saved = activity.performSave()
        }
        return found to saved
    }

    /** This value with a strange thing in its place, and in the place of everything inside it. */
    private fun broken(value: Any?): List<Any?> =
        STRANGE +
            when (value) {
                is List<*> -> {
                    value.indices.flatMap { at -> STRANGE.map { value.take(at) + it + value.drop(at.inc()) } }
                }

                is Map<*, *> -> {
                    value.keys.flatMap { key -> STRANGE.map { value + (key to it) } } +
                        STRANGE.map { mapOf(it to it) }
                }

                else -> {
                    emptyList()
                }
            }

    private companion object {
        const val TOOLS = "studio.tools"
        const val ORDER = "studio.tools.order"
        const val PLACES = 2
        const val NONE = 0
        const val MARKS = 3
        val STRANGE: List<Any?> =
            listOf(
                null,
                "x",
                -1,
                true,
                emptyList<Any>(),
                listOf(7),
                emptyMap<Any, Any>(),
                mapOf("x" to 1),
            )
    }
}
