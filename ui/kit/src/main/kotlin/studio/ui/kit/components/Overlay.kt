package studio.ui.kit.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

@Immutable
public sealed interface Overlay

@Immutable
public class BottomSheet(
    public val label: String,
    public val content: @Composable () -> Unit,
) : Overlay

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

internal fun Overlay.canDismiss(): Boolean = this !is SystemDialog || !required
