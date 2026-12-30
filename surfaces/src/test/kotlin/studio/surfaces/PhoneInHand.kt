package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import studio.ui.phone.shell.LocalToolMemory
import studio.ui.phone.shell.ToolMemory

/** What the app holds above a phone, and what Android has [kept] of the process before this one. */
internal class PhoneInHand(
    kept: Map<String, List<Any?>>? = null,
    private val tools: ToolMemory = ToolMemory(),
) {
    private val saved = SaveableStateRegistry(kept) { true }

    /** The settings take the phone and leave the [tools]. Of an app that was [ended] there is only what was saved. */
    fun next(ended: Boolean) = if (ended) PhoneInHand(saved.performSave()) else PhoneInHand(tools = tools)

    /** Its key is another one each time, as the count of the playbacks is above the real one. */
    @Composable
    fun Around(phone: @Composable () -> Unit) =
        key(this) {
            CompositionLocalProvider(LocalSaveableStateRegistry provides saved, LocalToolMemory provides tools) {
                tools.SavedWithTheActivity()
                phone()
            }
        }
}
