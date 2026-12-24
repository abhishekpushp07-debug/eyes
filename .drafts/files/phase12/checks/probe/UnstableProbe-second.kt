package studio.ui.kit.audit

import androidx.compose.runtime.Composable
import studio.ui.kit.components.Text

@Composable
public fun UnstableProbe(brokenItems: List<String>) {
    Text(brokenItems.joinToString())
}
