package studio.surfaces.grounds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.SaveableStateRegistry
import kotlinx.collections.immutable.PersistentList
import studio.surfaces.cross.EvidenceRow

/** The overlay is built anew after a restart, so its place in the composition says nothing. The question does. */
internal fun SaveableStateRegistry.table(
    name: String,
    rows: List<EvidenceRow>,
): Laid? {
    val saved = consumeRestored(name) as? List<*> ?: return null
    return CaseTableState.restored(saved.filterIsInstance<String>(), rows)
}

@Composable
internal fun SaveableStateRegistry.Keep(
    name: String,
    table: CaseTableState,
    rows: PersistentList<EvidenceRow>,
) {
    DisposableEffect(this, name, table, rows) {
        val entry = registerProvider(name) { table.save(rows) }
        onDispose(entry::unregister)
    }
}
