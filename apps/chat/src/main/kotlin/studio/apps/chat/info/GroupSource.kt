package studio.apps.chat.info

import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import studio.script.model.Cast
import studio.script.model.ir.VisibleInfo
import studio.ui.kit.Studio

private val LocalSourceRow = staticCompositionLocalOf<String?> { null }

/** The same displayed rows, without Messenger's mark-read, save or answer callbacks. */
public fun groupInfoSource(cast: Cast): @Composable (VisibleInfo, String?) -> Unit {
    val artifact = groupInfoArtifact(cast)
    return { page, row ->
        CompositionLocalProvider(LocalSourceRow provides row, LocalInfoSave provides null) {
            artifact(page)
        }
    }
}

@Composable
internal fun Modifier.focusSource(target: InfoTarget?): Modifier {
    val row = LocalSourceRow.current ?: return this
    if (row != target?.key) return this
    val bring = remember(row) { BringIntoViewRequester() }
    LaunchedEffect(bring) { bring.bringIntoView() }
    return bringIntoViewRequester(bring).background(Studio.colors.surface2, Studio.shapes.card)
}
