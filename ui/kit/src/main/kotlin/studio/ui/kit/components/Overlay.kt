package studio.ui.kit.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

@Immutable
public sealed interface Overlay

@Immutable
public class BottomSheet(
    public val label: String,
    public val required: Boolean,
    public val content: @Composable () -> Unit,
) : Overlay {
    public constructor(label: String, content: @Composable () -> Unit) : this(label, false, content)
}

@Immutable
public class DialogAction(
    public val label: String,
    public val onClick: () -> Unit,
)

@Immutable
public class SystemDialog(
    public val title: String,
    public val body: String,
    public val confirm: DialogAction,
    public val secondary: DialogAction? = null,
    public val required: Boolean = false,
) : Overlay

internal fun Overlay.canDismiss(): Boolean =
    when (this) {
        is BottomSheet -> !required
        is SystemDialog -> !required
    }

internal fun Overlay.heading(): String =
    when (this) {
        is BottomSheet -> label
        is SystemDialog -> title
    }
