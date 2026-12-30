package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import studio.engine.session.SessionState
import studio.kernel.AppId
import studio.kernel.PhoneId
import studio.ui.phone.examine.LocalExamGate

/**
 * What lies open in an [app], for whoever is taken away from it. The settings, the library and an ended app bring him back to
 * what he held. [stands] tells, when the page goes, whether he is still in that app: who leaves it himself finds it closed.
 *
 * The name holds the evening, the [phone] in his hand and, where he examines it, the visit. So nothing of a phone that was
 * given back lies on another one or on a later visit. When he begins again, [ToolMemory] forgets the first time: the count
 * of the beginnings is no part of the name, for it starts anew in every process.
 */
@Composable
internal fun keptPage(
    frame: SessionState,
    app: AppId,
    phone: PhoneId?,
    stands: () -> Boolean,
    page: @Composable () -> Unit,
) {
    val tools = LocalToolMemory.current ?: return page()
    val name = listOfNotNull("app", app.value, LocalExamGate.current?.visit ?: phone?.value).joinToString(":")
    key(name) { tools.Keep(frame.nameOf(name), stands, page) }
}
